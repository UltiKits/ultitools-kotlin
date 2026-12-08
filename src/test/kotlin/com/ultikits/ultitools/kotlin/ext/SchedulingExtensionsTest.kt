package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.scheduling.TaskContext
import com.ultikits.ultitools.scheduling.TaskHandle
import com.ultikits.ultitools.scheduling.TaskState
import java.lang.reflect.Proxy
import java.time.Duration
import java.util.concurrent.CompletableFuture
import java.util.concurrent.CompletionStage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.function.Consumer
import java.util.function.Supplier
import kotlinx.coroutines.flow.take
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** Coroutine bridges over the framework's task context. */
class SchedulingExtensionsTest {

    /** A one-shot handle whose completion is completed when the task runs. */
    private class OneShotHandle : TaskHandle {
        private val future = CompletableFuture<Void>()

        /** Whether the task was cancelled before it ran. */
        @Volatile
        var cancelled = false

        override fun state(): TaskState = if (cancelled) TaskState.CANCELLED else TaskState.SCHEDULED

        override fun isRepeating(): Boolean = false

        override fun cancel(): Boolean {
            if (cancelled) {
                return false
            }
            cancelled = true
            future.cancel(false)
            return true
        }

        override fun completion(): CompletionStage<Void> = future

        /** Marks the one-shot task complete. */
        fun complete() {
            future.complete(null)
        }
    }

    /** A repeating handle whose cancel stops the test producer. */
    private class RepeatingHandle : TaskHandle {
        private val future = CompletableFuture<Void>()

        /** Whether the producer should stop. */
        @Volatile
        var cancelled = false

        override fun state(): TaskState = if (cancelled) TaskState.CANCELLED else TaskState.RUNNING

        override fun isRepeating(): Boolean = true

        override fun cancel(): Boolean {
            cancelled = true
            future.cancel(false)
            return true
        }

        override fun completion(): CompletionStage<Void> = future
    }

    /** A task-context proxy backed by a named executor. */
    @Suppress("UNCHECKED_CAST")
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
                "supply" -> {
                    val supplier = args!![0] as Supplier<*>
                    val future = CompletableFuture<Any?>()
                    executor.execute {
                        try {
                            future.complete(supplier.get())
                        } catch (failure: Throwable) {
                            future.completeExceptionally(failure)
                        }
                    }
                    future
                }
                "runLater" -> {
                    val task = args!![1] as Runnable
                    val handle = OneShotHandle()
                    executor.execute {
                        if (!handle.cancelled) {
                            task.run()
                            handle.complete()
                        }
                    }
                    handle
                }
                "runRepeating" -> {
                    val consumer = args!![args.size - 1] as Consumer<TaskHandle>
                    val handle = RepeatingHandle()
                    val thread = Thread({
                        try {
                            while (!handle.cancelled) {
                                consumer.accept(handle)
                                Thread.sleep(1)
                            }
                        } catch (_: InterruptedException) {
                            // The test cancels the executor.
                        }
                    }, "$executorName-repeating")
                    thread.isDaemon = true
                    thread.start()
                    handle
                }
                "isCurrentThread" -> Thread.currentThread().name.startsWith(executorName)
                "toString" -> "TaskContextProxy"
                "hashCode" -> System.identityHashCode(proxy)
                "equals" -> proxy === args!![0]
                else -> throw UnsupportedOperationException(method.name)
            }
        } as TaskContext
        return context to executor
    }

    /** Five ticks is 250 ms at the framework's nominal rate. */
    @Test
    fun convertsTickCounts() {
        assertThat(5.ticks).isEqualTo(Duration.ofMillis(250))
        assertThat(5L.ticks).isEqualTo(Duration.ofMillis(250))
    }

    /** `supplyAwait` runs the supplier on the context and returns its value. */
    @Test
    fun supplyAwaitRunsOnContext() {
        val (context, executor) = taskContext("supply-thread")
        try {
            val (threadName, value) = runBlocking {
                withTimeout(2_000) {
                    val name = context.supplyAwait { Thread.currentThread().name }
                    name to context.supplyAwait { 42 }
                }
            }

            assertThat(threadName).startsWith("supply-thread")
            assertThat(value).isEqualTo(42)
        } finally {
            executor.shutdownNow()
        }
    }

    /** `supplyAwait` rethrows a failure of the supplied task. */
    @Test
    fun supplyAwaitPropagatesFailure() {
        val (context, executor) = taskContext("supply-failure")
        try {
            val failure = runBlocking {
                runCatching {
                    withTimeout(2_000) {
                        context.supplyAwait<Unit> { throw IllegalStateException("task failed") }
                    }
                }.exceptionOrNull()
            }

            assertThat(failure).isNotNull()
            assertThat(failure).isInstanceOf(IllegalStateException::class.java)
            assertThat(failure!!.message).isEqualTo("task failed")
        } finally {
            executor.shutdownNow()
        }
    }

    /** `runAwait` runs the task on the context. */
    @Test
    fun runAwaitRunsOnContext() {
        val (context, executor) = taskContext("run-thread")
        try {
            val threadName = runBlocking {
                withTimeout(2_000) {
                    var observed: String? = null
                    context.runAwait { observed = Thread.currentThread().name }
                    observed
                }
            }

            assertThat(threadName).startsWith("run-thread")
        } finally {
            executor.shutdownNow()
        }
    }

    /** `delayTicks` resumes after the context runs the scheduled task. */
    @Test
    fun delayTicksResumes() {
        val (context, executor) = taskContext("delay-thread")
        try {
            runBlocking {
                withTimeout(2_000) {
                    context.delayTicks(1)
                }
            }
        } finally {
            executor.shutdownNow()
        }
    }

    /** `await` suspends until the handle completes. */
    @Test
    fun awaitSuspendsUntilCompletion() {
        val handle = OneShotHandle()
        val executor = Executors.newSingleThreadExecutor()
        try {
            executor.execute {
                Thread.sleep(10)
                handle.complete()
            }
            runBlocking {
                withTimeout(2_000) {
                    handle.await()
                }
            }
        } finally {
            executor.shutdownNow()
            executor.awaitTermination(1, TimeUnit.SECONDS)
        }
    }

    /** The ticker emits while collected; cancelling the flow cancels the repeating task. */
    @Test
    fun tickerEmitsAndStops() {
        val (context, executor) = taskContext("ticker-thread")
        try {
            val emissions = runBlocking {
                withTimeout(2_000) {
                    context.ticker(Duration.ofMillis(1)).take(2).toList()
                }
            }

            assertThat(emissions).hasSize(2)
        } finally {
            executor.shutdownNow()
        }
    }
}
