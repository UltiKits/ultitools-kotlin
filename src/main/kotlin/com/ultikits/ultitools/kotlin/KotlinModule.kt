package com.ultikits.ultitools.kotlin

import com.ultikits.ultitools.abstracts.UltiToolsPlugin
import com.ultikits.ultitools.kotlin.coroutines.ModuleCoroutineScope
import com.ultikits.ultitools.scheduling.Scheduler
import com.ultikits.ultitools.text.Messages
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch

/**
 * An [UltiToolsPlugin] base class that owns a coroutine scope for the module's lifetime.
 *
 * A module written as
 *
 * ```kotlin
 * @UltiToolsModule
 * class MyModule : KotlinModule() {
 *     override fun registerSelf(): Boolean {
 *         launch { ... }
 *         return true
 *     }
 * }
 * ```
 *
 * gets a scope that runs on the module's own global task context, logs an uncaught coroutine
 * failure through the module logger, and is cancelled on `onUnregister`. The framework's own
 * scheduler still owns the threads; the scope only borrows them, so nothing outlives the module's
 * class loader once the framework unloads it.
 *
 * The scope is created on first access, after the framework has attached the module's container.
 * `reloadSelf` does not cancel it: work started before a reload keeps running, exactly like a
 * scheduled task; override `onReload` and cancel or restart work there if a module needs a
 * stricter rule.
 *
 * Extending this class is optional. A module that prefers the plain [UltiToolsPlugin] can build
 * the same scope from its `Scheduler` bean with [ModuleCoroutineScope].
 */
abstract class KotlinModule : UltiToolsPlugin() {

    /**
     * The scheduler bound to this module's container.
     *
     * @throws IllegalStateException when the container is not attached yet, or holds no scheduler
     */
    val scheduler: Scheduler
        get() = checkNotNull(context?.getBean(Scheduler::class.java)) {
            "Module '$pluginName' has no Scheduler available; access it after the module container is attached"
        }

    /**
     * The messages view bound to this module's namespace.
     *
     * @throws IllegalStateException when the container is not attached yet, or holds no messages view
     */
    val messages: Messages
        get() = checkNotNull(context?.getBean(Messages::class.java)) {
            "Module '$pluginName' has no Messages view available; access it after the module container is attached"
        }

    /**
     * The framework's async context as a dispatcher, for the blocking or I/O part of a coroutine.
     *
     * The dispatcher wraps the module-owned async executor, so it must not be closed separately;
     * the framework retires the executor with the module.
     */
    val asyncDispatcher: CoroutineDispatcher
        get() = asyncDispatcherHolder.value

    /**
     * The module's coroutine scope, running on the global task context.
     *
     * The scope is cancelled on unload; do not use it afterwards.
     */
    val scope: ModuleCoroutineScope
        get() = scopeHolder.value

    /**
     * Launches a coroutine in the module scope; shorthand for `scope.launch(...)`.
     */
    fun launch(
        context: CoroutineContext = EmptyCoroutineContext,
        block: suspend CoroutineScope.() -> Unit,
    ): Job = scope.launch(context, block = block)

    /**
     * Starts a coroutine in the module scope and returns its result; shorthand for `scope.async(...)`.
     */
    fun <T> async(
        context: CoroutineContext = EmptyCoroutineContext,
        block: suspend CoroutineScope.() -> T,
    ): Deferred<T> = scope.async(context, block = block)

    private val scopeHolder = lazy {
        ModuleCoroutineScope(
            taskContext = scheduler.global(),
            exceptionHandler = CoroutineExceptionHandler { _, throwable ->
                logger.error(throwable)
            },
        )
    }

    private val asyncDispatcherHolder = lazy { scheduler.async().asCoroutineDispatcher() }

    /**
     * Cancels the module scope, then runs the class's own unload hook.
     */
    override fun onUnregister() {
        if (scopeHolder.isInitialized()) {
            scopeHolder.value.close()
        }
        super.onUnregister()
    }
}
