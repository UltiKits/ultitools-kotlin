package com.ultikits.ultitools.kotlin.coroutines

import com.ultikits.ultitools.interfaces.DataOperator
import com.ultikits.ultitools.scheduling.TaskContext
import java.util.concurrent.Callable
import java.util.concurrent.Executor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext

/**
 * Bridges between UltiTools' task/transaction APIs and Kotlin coroutines.
 *
 * The framework owns the thread affinity: a [TaskContext] submits work on the server's tick
 * threads or its async pool, and a transaction owns a thread-bound connection (JDBC) or a set of
 * table locks (JSON) for the duration of its block. These helpers keep that ownership explicit
 * instead of hiding it behind a global dispatcher.
 */

/**
 * This task context as a coroutine dispatcher.
 *
 * `TaskContext` is already an [Executor], so this is kotlinx's own executor bridge with the
 * receiver narrowed to a framework task context. The dispatcher borrows the context: close it only
 * after the module is unloaded and its tasks are cancelled, exactly like a scheduled task.
 */
fun TaskContext.asCoroutineDispatcher(): CoroutineDispatcher =
    (this as Executor).asCoroutineDispatcher()

/**
 * A scope whose coroutines run on this task context.
 *
 * The scope is not cancelled by the framework. A module must cancel it during its own unload
 * (for example `scope.cancel()`) so no coroutine outlives the module's class loader.
 *
 * @param parent optional parent job; the returned scope is cancelled when it is cancelled
 */
fun TaskContext.asCoroutineScope(parent: Job? = null): CoroutineScope =
    CoroutineScope(SupervisorJob(parent) + asCoroutineDispatcher())

/**
 * Runs a blocking transaction body on [Dispatchers.IO] and suspends the caller until it completes.
 *
 * The body is deliberately **not** suspendable. A framework transaction keeps a thread-bound
 * database connection or a set of JSON table locks open for its whole block; suspending inside it
 * would release the thread while the transaction is still open, and another coroutine could then
 * run transaction work on that thread outside the transaction. Offload the blocking work, not the
 * transaction owner: compute the values to write before the call, or run a separate
 * `transactionAsync` per unit of work.
 *
 * The transaction itself keeps the framework's guarantees for the operator's backend, including
 * the JSON table lock at the transaction's first read/write and the commit/rollback outcomes.
 *
 * @param action the blocking body; its result is returned unchanged
 * @return the body's result
 * @throws Exception whatever the transaction or the body throws
 */
suspend fun <R> DataOperator<*>.transactionAsync(action: () -> R): R =
    withContext(Dispatchers.IO) { transaction(Callable { action() }) }
