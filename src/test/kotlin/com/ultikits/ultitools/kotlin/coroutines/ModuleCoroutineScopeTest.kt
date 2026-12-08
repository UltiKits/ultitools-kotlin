package com.ultikits.ultitools.kotlin.coroutines

import com.ultikits.ultitools.scheduling.TaskContext
import java.lang.reflect.Proxy
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Job
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** The lifetime-bound module scope. */
class ModuleCoroutineScopeTest {

    /** A task-context proxy whose dispatcher runs on one named executor. */
    private fun taskContext(executorName: String): Pair<TaskContext, ExecutorService> {
        val executor = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, executorName) }
        val context = Proxy.newProxyInstance(
            TaskContext::class.java.classLoader,
            arrayOf(TaskContext::class.java),
        ) { proxy, method, args ->
            when (method.name) {
                "execute" -> {
                    executor.execute(args!![0] as Runnable)
                    null
                }
                "toString" -> "TaskContextProxy"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args!![0]
                else -> throw UnsupportedOperationException(method.name)
            }
        } as TaskContext
        return context to executor
    }

    /** Coroutines run on the task context's thread. */
    @Test
    fun runsOnTaskContextThread() {
        val (context, executor) = taskContext("module-scope")
        val scope = ModuleCoroutineScope(context)
        try {
            var threadName: String? = null
            runBlocking {
                scope.launch { threadName = Thread.currentThread().name }.join()
            }

            assertThat(threadName).startsWith("module-scope")
        } finally {
            scope.close()
            executor.shutdownNow()
        }
    }

    /** `close` cancels coroutines still running in the scope. */
    @Test
    fun closeCancelsRunningCoroutines() {
        val (context, executor) = taskContext("module-close")
        val scope = ModuleCoroutineScope(context)
        try {
            val started = CompletableDeferred<Unit>()
            val job = scope.launch {
                started.complete(Unit)
                awaitCancellation()
            }
            runBlocking { started.await() }

            scope.close()

            runBlocking { withTimeout(2_000) { job.join() } }
            assertThat(job.isCancelled).isTrue()
        } finally {
            scope.close()
            executor.shutdownNow()
        }
    }

    /** A parent job cancels the scope when it is cancelled. */
    @Test
    fun parentJobCancelsScope() {
        val (context, executor) = taskContext("module-parent")
        val parent = Job()
        val scope = ModuleCoroutineScope(context, parent = parent)
        try {
            val started = CompletableDeferred<Unit>()
            val job = scope.launch {
                started.complete(Unit)
                awaitCancellation()
            }

            runBlocking {
                started.await()
                parent.cancel()
                withTimeout(2_000) { job.join() }
            }

            assertThat(job.isCancelled).isTrue()
        } finally {
            scope.close()
            executor.shutdownNow()
        }
    }

    /** The exception handler receives a supervisor-isolated failure. */
    @Test
    fun reportsUncaughtFailure() {
        val (context, executor) = taskContext("module-errors")
        val errors = CompletableFuture<Throwable>()
        val scope = ModuleCoroutineScope(
            context,
            exceptionHandler = CoroutineExceptionHandler { _, throwable -> errors.complete(throwable) },
        )
        try {
            scope.launch { throw IllegalStateException("boom") }

            val error = errors.get(2, TimeUnit.SECONDS)
            assertThat(error).hasMessage("boom")
        } finally {
            scope.close()
            executor.shutdownNow()
        }
    }

    /** Closing the scope leaves the borrowed executor usable; the framework owns it. */
    @Test
    fun closeKeepsBorrowedExecutorOpen() {
        val (context, executor) = taskContext("module-borrowed")
        val scope = ModuleCoroutineScope(context)
        try {
            scope.close()

            val ran = CompletableDeferred<Unit>()
            executor.execute { ran.complete(Unit) }
            runBlocking { withTimeout(2_000) { ran.await() } }
        } finally {
            executor.shutdownNow()
        }
    }
}
