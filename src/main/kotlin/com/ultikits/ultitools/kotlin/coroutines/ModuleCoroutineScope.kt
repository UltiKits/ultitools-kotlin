package com.ultikits.ultitools.kotlin.coroutines

import com.ultikits.ultitools.scheduling.TaskContext
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel

/**
 * A [CoroutineScope] bound to one framework task context and to its owner's lifetime.
 *
 * The scope runs every coroutine on [taskContext]'s thread affinity, so a module's work and its
 * scheduled tasks share one ownership rule. The supervisor job keeps one failed coroutine from
 * cancelling its siblings; an [exceptionHandler] reports the failures a supervisor would otherwise
 * leave to the default handler.
 *
 * ```kotlin
 * val scope = ModuleCoroutineScope(scheduler.global())
 * scope.launch { ... }
 * // at unload:
 * scope.close()
 * ```
 *
 * [close] cancels the scope's job and every coroutine in it. It does **not** close the dispatcher
 * borrowed from the framework, because that dispatcher wraps the framework-owned executor; the
 * framework retires the executor with the module.
 *
 * A module that extends `KotlinModule` gets one of these for free, closed on `onUnregister`.
 *
 * @param taskContext the framework context whose threads the scope uses
 * @param parent optional parent job; cancelling it cancels the whole scope
 * @param exceptionHandler optional handler for uncaught coroutine failures in this scope
 */
class ModuleCoroutineScope(
    taskContext: TaskContext,
    parent: Job? = null,
    exceptionHandler: CoroutineExceptionHandler? = null,
) : CoroutineScope, AutoCloseable {

    private val scopeJob: Job = SupervisorJob(parent)
    private val dispatcher = taskContext.asCoroutineDispatcher()

    /**
     * The scope's job plus the task context's dispatcher and the optional exception handler.
     */
    override val coroutineContext: CoroutineContext =
        scopeJob + dispatcher + (exceptionHandler ?: EmptyCoroutineContext)

    /**
     * Cancels this scope and every coroutine running in it.
     *
     * The borrowed dispatcher stays usable by other owners of the same task context.
     */
    override fun close() {
        scopeJob.cancel()
    }
}
