package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.abstracts.UltiToolsPlugin
import com.ultikits.ultitools.entities.Subscription
import com.ultikits.ultitools.events.EventBus
import com.ultikits.ultitools.events.EventPriority
import com.ultikits.ultitools.events.ModuleEvent

/**
 * Subscribes to [T] with a lambda, so a handler does not need a `Consumer` wrapper:
 *
 * ```kotlin
 * plugin.eventBus.subscribe<KotlinGreetingEvent> { event ->
 *     // runs on the thread that published the event
 * }
 * ```
 *
 * Ownership follows the framework's own rules: a handler registered while the module is being
 * loaded belongs to that module; otherwise the handler is filed under [ownerModule], [ownerInstance]
 * or by name only, exactly like
 * [EventBus.subscribe].
 *
 * @param priority the dispatch priority
 * @param ignoreCancelled whether a cancelled event skips this handler
 * @param ownerModule the owning module's name, used by `unregisterAll`
 * @param ownerInstance the owning module instance, when it is at hand
 * @param consumer the handler; it runs on the publishing thread, so a suspend function cannot be
 *                 the handler directly and a long body should be launched explicitly
 */
inline fun <reified T : ModuleEvent> EventBus.subscribe(
    priority: EventPriority = EventPriority.NORMAL,
    ignoreCancelled: Boolean = false,
    ownerModule: String? = null,
    ownerInstance: UltiToolsPlugin? = null,
    noinline consumer: (T) -> Unit,
): Subscription = subscribe(T::class.java, priority, ignoreCancelled, ownerModule, ownerInstance) { event ->
    consumer(event)
}
