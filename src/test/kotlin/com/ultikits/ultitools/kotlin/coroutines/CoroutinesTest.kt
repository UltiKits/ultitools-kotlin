package com.ultikits.ultitools.kotlin.coroutines

import com.ultikits.ultitools.abstracts.data.BaseDataEntity
import com.ultikits.ultitools.interfaces.DataOperator
import com.ultikits.ultitools.scheduling.TaskContext
import java.lang.reflect.Proxy
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

/** Coroutine bridges for task contexts and transactions. */
class CoroutinesTest {

    /** A task-context proxy backed by one named executor, with only `execute` used. */
    private fun taskContext(executorName: String): Pair<TaskContext, java.util.concurrent.ExecutorService> {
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

    /** An entity type for the operator proxy. */
    class TestEntity : BaseDataEntity<String>()

    /** A data-operator proxy whose transaction runs the supplied callable. */
    @Suppress("UNCHECKED_CAST")
    private fun dataOperator(onTransaction: (Callable<*>) -> Any?): DataOperator<TestEntity> =
        Proxy.newProxyInstance(
            DataOperator::class.java.classLoader,
            arrayOf(DataOperator::class.java),
        ) { _, method, args ->
            when (method.name) {
                "transaction" -> onTransaction(args!![0] as Callable<*>)
                "toString" -> "DataOperatorProxy"
                else -> throw UnsupportedOperationException(method.name)
            }
        } as DataOperator<TestEntity>

    /** A coroutine dispatched on a task context runs on that context's executor thread. */
    @Test
    fun dispatchesOnTaskContextThread() {
        runBlocking {
            val (context, executor) = taskContext("ulti-task-context")
            try {
                val dispatcher = context.asCoroutineDispatcher()
                val threadName = withContext(dispatcher) { Thread.currentThread().name }

                assertThat(threadName).startsWith("ulti-task-context")
            } finally {
                executor.shutdownNow()
            }
        }
    }

    /** A scope built from the task context keeps the same thread affinity. */
    @Test
    fun scopeKeepsTaskContextAffinity() {
        runBlocking {
            val (context, executor) = taskContext("ulti-scope-thread")
            try {
                var threadName: String? = null
                val scope = context.asCoroutineScope()
                scope.launch { threadName = Thread.currentThread().name }.join()

                assertThat(threadName).startsWith("ulti-scope-thread")
                scope.cancel()
            } finally {
                executor.shutdownNow()
            }
        }
    }

    /** A transaction body runs off the caller thread and its result is returned. */
    @Test
    fun runsTransactionOnIoAndReturnsResult() {
        runBlocking {
            val caller = Thread.currentThread()
            var worker: Thread? = null
            val operator = dataOperator { callable ->
                worker = Thread.currentThread()
                callable.call()
            }

            val result = operator.transactionAsync {
                "persisted"
            }

            assertThat(result).isEqualTo("persisted")
            assertThat(worker).isNotSameAs(caller)
        }
    }

    /** A transaction body's exception reaches the caller. */
    @Test
    fun propagatesTransactionFailure() {
        val operator = dataOperator { callable -> callable.call() }

        assertThatThrownBy {
            runBlocking { operator.transactionAsync<Unit> { throw IllegalStateException("body failed") } }
        }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessage("body failed")
    }
}
