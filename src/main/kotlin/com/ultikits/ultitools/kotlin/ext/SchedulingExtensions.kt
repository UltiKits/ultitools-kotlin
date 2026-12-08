package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.scheduling.TaskContext
import com.ultikits.ultitools.scheduling.TaskHandle
import com.ultikits.ultitools.scheduling.Ticks
import java.time.Duration
import kotlin.coroutines.resume
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.future.await
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Kotlin coroutine bridges for the framework's scheduler.
 *
 * The thread-affinity rules are the framework's: a tick context runs on the server's tick threads
 * and rounds a duration up to whole ticks, while the async context runs on wall-clock time and
 * owns no tick thread. These helpers only make the existing `TaskContext` callable from
 * `suspend` code; they do not add a dispatcher or move work between contexts.
 */

/**
 * `5.ticks` is five ticks as a [Duration], the same conversion as [Ticks.of].
 *
 * @throws IllegalArgumentException when negative
 */
val Int.ticks: Duration
    get() = Ticks.of(toLong())

/**
 * `5L.ticks` is five ticks as a [Duration], the same conversion as [Ticks.of].
 *
 * @throws IllegalArgumentException when negative
 */
val Long.ticks: Duration
    get() = Ticks.of(this)

/**
 * Runs [task] once on this context and suspends until it completes, returning its result.
 *
 * Shorthand for `supply(task).await()`. A failure of the task is rethrown here, and cancelling
 * the caller during the wait cancels the supplied future, so the task does not run if it has not
 * started yet.
 */
suspend fun <T> TaskContext.supplyAwait(task: () -> T): T = supply(task).await()

/**
 * Runs [task] once on this context and suspends until it completes.
 *
 * Shorthand for `supply { task() }.await()`.
 */
suspend fun TaskContext.runAwait(task: () -> Unit) {
    supply { task() }.await()
}

/**
 * Suspends until this handle completes: normally, exceptionally, or because it was cancelled or
 * retired.
 *
 * A retired handle fails with the framework's `TaskRetiredException`, exactly as
 * [TaskHandle.completion] does.
 */
suspend fun TaskHandle.await() {
    completion().await()
}

/**
 * Suspends for [ticks] ticks on this context.
 *
 * On a tick context the framework rounds nothing here (the count is already whole), and the
 * continuation resumes when the scheduled task runs. Cancelling the caller cancels the scheduled
 * task. Submitting after the owner unloaded throws `RejectedExecutionException`, because the
 * framework refuses the delay, just as it refuses any other submission.
 *
 * @param ticks the tick delay; zero or negative returns immediately
 */
suspend fun TaskContext.delayTicks(ticks: Long) {
    if (ticks <= 0) {
        return
    }
    suspendCancellableCoroutine { continuation ->
        val handle = runLater(ticks) { continuation.resume(Unit) }
        continuation.invokeOnCancellation { handle.cancel() }
    }
}

/**
 * A flow that emits once per period while collected, scheduled on this context.
 *
 * Shorthand for a `runRepeating` task whose body offers [Unit] to the collector. The flow's
 * cancellation cancels the repeating task; the framework's unload also cancels it, and the flow
 * then stays suspended until the collector is cancelled. Emission uses `trySend`, so a collector
 * slower than the period drops ticks instead of filling an unbounded buffer.
 *
 * @param period the period between emissions
 * @param initialDelay the delay before the first emission; defaults to none
 */
fun TaskContext.ticker(period: Duration, initialDelay: Duration = Duration.ZERO): Flow<Unit> = callbackFlow {
    val handle = runRepeating(initialDelay, period) { trySend(Unit) }
    awaitClose { handle.cancel() }
}
