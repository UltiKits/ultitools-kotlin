package com.ultikits.ultitools.kotlin.ext

import com.ultikits.ultitools.abstracts.AbstractConfigEntity
import com.ultikits.ultitools.abstracts.UltiToolsPlugin
import com.ultikits.ultitools.abstracts.data.BaseDataEntity
import com.ultikits.ultitools.api.UltiToolsAPI
import com.ultikits.ultitools.events.EventBus
import com.ultikits.ultitools.interfaces.DataOperator
import com.ultikits.ultitools.scheduling.Scheduler
import com.ultikits.ultitools.text.Messages
import kotlin.reflect.KClass

/**
 * Kotlin-first accessors for the services a module already gets from the framework.
 *
 * The [Class] member on [UltiToolsPlugin] stays the Java-facing surface; these overloads only
 * remove the `::class.java` noise and turn a missing service into one exception with a readable
 * message.
 */

/**
 * The configuration of [T] registered for this module.
 *
 * @param T the configuration type declared with `@ConfigEntity`
 * @throws IllegalStateException when no configuration of that type is registered for this module
 */
inline fun <reified T : AbstractConfigEntity> UltiToolsPlugin.config(): T = config(T::class)

/**
 * The configuration of [type] registered for this module.
 *
 * @throws IllegalStateException when no configuration of that type is registered for this module
 */
fun <T : AbstractConfigEntity> UltiToolsPlugin.config(type: KClass<T>): T =
    checkNotNull(getConfig(type.java)) {
        "Module '$pluginName' has no configuration of type ${type.java.name} registered; " +
            "declare it with @ConfigEntity and let the module's component scan find it"
    }

/**
 * The data operator of [T] owned by this module.
 *
 * @param T the entity type declared with `@Table`
 */
inline fun <reified T : BaseDataEntity<String>> UltiToolsPlugin.dataOperator(): DataOperator<T> =
    dataOperator(T::class)

/**
 * The data operator of [type] owned by this module.
 */
fun <T : BaseDataEntity<String>> UltiToolsPlugin.dataOperator(type: KClass<T>): DataOperator<T> =
    getDataOperator(type.java)

/**
 * The scheduler bound to this module's container.
 *
 * Access it after the framework has attached the module's container (inside `registerSelf` or a
 * bean's `@PostConstruct`), not from the module constructor.
 *
 * @throws IllegalStateException when the container is not attached yet, or holds no scheduler
 */
val UltiToolsPlugin.scheduler: Scheduler
    get() = checkNotNull(context?.getBean(Scheduler::class.java)) {
        "Module '$pluginName' has no Scheduler available; access it after the module container is attached"
    }

/**
 * The messages view bound to this module's namespace.
 *
 * Access it after the framework has attached the module's container.
 *
 * @throws IllegalStateException when the container is not attached yet, or holds no messages view
 */
val UltiToolsPlugin.messages: Messages
    get() = checkNotNull(context?.getBean(Messages::class.java)) {
        "Module '$pluginName' has no Messages view available; access it after the module container is attached"
    }

/**
 * The framework event bus.
 *
 * The bus belongs to the running framework instance, not to this module; a subscription is still
 * owned by the module that registers it (see the reified `subscribe` overload in
 * `EventExtensions.kt`).
 *
 * @throws NullPointerException when no framework instance is running
 */
val UltiToolsPlugin.eventBus: EventBus
    get() = UltiToolsAPI.getEventBus()
