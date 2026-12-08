package com.ultikits.ultitools.kotlin.checks

import com.ultikits.ultitools.abstracts.UltiToolsPlugin
import com.ultikits.ultitools.annotations.ConfigEntity
import com.ultikits.ultitools.annotations.Configuration
import com.ultikits.ultitools.kotlin.KotlinMetadata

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
