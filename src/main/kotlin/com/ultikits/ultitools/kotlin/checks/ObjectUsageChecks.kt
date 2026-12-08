package com.ultikits.ultitools.kotlin.checks

import com.ultikits.ultitools.abstracts.UltiToolsPlugin
import com.ultikits.ultitools.annotations.ConfigEntity
import com.ultikits.ultitools.annotations.Configuration
import com.ultikits.ultitools.annotations.ContextEntry
import com.ultikits.ultitools.kotlin.KotlinMetadata
import kotlin.reflect.KClass

/**
 * Reports `object` declarations the framework cannot use.
 *
 * The planned `BeanInstantiationExtension` covers container beans only. A module main class,
 * `@ConfigEntity` or `@Configuration` written as an `object` is instantiated outside the bean
 * container, so it stays unsupported and must be documented as a limitation. This check turns that
 * limitation into a build- or test-time finding instead of a runtime surprise.
 *
 * A `@Component`/`@Service` object is supported through the extension point and is not reported.
 */
object ObjectUsageChecks {

    /**
     * Checks one class; a class that is not a Kotlin object has nothing to prove.
     */
    @JvmStatic
    fun check(type: Class<*>): List<KotlinCheckFinding> {
        if (!KotlinMetadata.isKotlin(type) || !KotlinMetadata.isObject(type)) {
            return emptyList()
        }
        val findings = mutableListOf<KotlinCheckFinding>()
        if (UltiToolsPlugin::class.java.isAssignableFrom(type)) {
            findings += unsupported(type, "module main class")
        }
        if (type.isAnnotationPresent(ConfigEntity::class.java)) {
            findings += unsupported(type, "@ConfigEntity configuration entity")
        }
        if (type.isAnnotationPresent(Configuration::class.java)) {
            findings += unsupported(type, "@Configuration class")
        }
        return findings
    }

    /**
     * Checks a module main class: the class itself and the `@ContextEntry` type it names.
     *
     * A `@ContextEntry` target is constructed by the framework outside the bean container, so an
     * `object` there is unsupported even when the module class itself is a normal class.
     */
    @JvmStatic
    fun checkModule(moduleClass: Class<*>): List<KotlinCheckFinding> {
        val findings = check(moduleClass).toMutableList()
        val entry = moduleClass.getAnnotation(ContextEntry::class.java)?.value?.java
        if (entry != null && KotlinMetadata.isKotlin(entry) && KotlinMetadata.isObject(entry)) {
            findings += unsupported(entry, "@ContextEntry target")
        }
        return findings
    }

    /**
     * Kotlin-first overload of [check].
     */
    fun check(type: KClass<*>): List<KotlinCheckFinding> = check(type.java)

    /**
     * Checks every class in [types], preserving input order.
     */
    fun check(vararg types: KClass<*>): List<KotlinCheckFinding> = types.flatMap { check(it) }

    /**
     * Kotlin-first overload of [checkModule].
     */
    fun checkModule(moduleClass: KClass<out UltiToolsPlugin>): List<KotlinCheckFinding> =
        checkModule(moduleClass.java)

    /**
     * Checks every class in [types], preserving input order.
     */
    @JvmStatic
    fun check(types: Iterable<Class<*>>): List<KotlinCheckFinding> = types.flatMap(::check)

    private fun unsupported(type: Class<*>, role: String): KotlinCheckFinding = KotlinCheckFinding(
        KotlinCheckFinding.Kind.UNSUPPORTED_OBJECT,
        type.name,
        "the $role is written as an object declaration",
        "declare it as a class with a no-arg constructor; only container beans are served through " +
            "the BeanInstantiationExtension, and this type is constructed outside the bean container",
    )
}
