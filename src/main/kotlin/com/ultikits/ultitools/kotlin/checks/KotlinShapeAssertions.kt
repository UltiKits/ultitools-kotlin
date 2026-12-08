package com.ultikits.ultitools.kotlin.checks

import com.ultikits.ultitools.abstracts.UltiToolsPlugin
import com.ultikits.ultitools.kotlin.diagnostics.AopDiagnostics
import com.ultikits.ultitools.kotlin.diagnostics.SuspendCallbackChecks
import kotlin.reflect.KClass

/**
 * One call that runs every Kotlin-shape check for a set of classes.
 *
 * Use it from a module's own test suite or a build step:
 *
 * ```kotlin
 * KotlinShapeAssertions.assertValid(
 *     MyEntity::class,
 *     MyConfig::class,
 *     MyService::class,
 * )
 * ```
 *
 * [assertValid] throws [AssertionError] naming every finding; [findings] returns them without
 * throwing when a caller wants its own reporting.
 *
 * A module main class is inspected together with the `@ContextEntry` target it names, so passing
 * it to [assertValid] is the same as calling [assertModuleValid] for it.
 */
object KotlinShapeAssertions {

    /**
     * Runs the entity, configuration, object-usage, AOP and suspend-callback checks over [types].
     *
     * A type that is an [UltiToolsPlugin] also has its `@ContextEntry` target checked.
     */
    @JvmStatic
    fun findings(vararg types: Class<*>): List<KotlinCheckFinding> = findings(types.toList())

    /**
     * Kotlin-first overload of [findings].
     */
    fun findings(vararg types: KClass<*>): List<KotlinCheckFinding> =
        findings(types.map { it.java })

    private fun findings(types: List<Class<*>>): List<KotlinCheckFinding> =
        types.flatMap(::checksFor).distinct()

    private fun checksFor(type: Class<*>): List<KotlinCheckFinding> {
        val findings = EntityShapeChecks.check(type) +
            ConfigShapeChecks.check(type) +
            ObjectUsageChecks.check(type) +
            AopDiagnostics.check(type) +
            SuspendCallbackChecks.check(type)
        return if (UltiToolsPlugin::class.java.isAssignableFrom(type)) {
            findings + ObjectUsageChecks.checkModule(type)
        } else {
            findings
        }
    }

    /**
     * Like [findings] for a module main class: the class itself and the `@ContextEntry` type it
     * names.
     */
    @JvmStatic
    fun moduleFindings(moduleClass: Class<*>): List<KotlinCheckFinding> =
        findings(moduleClass).distinct()

    /**
     * Kotlin-first overload of [moduleFindings].
     */
    fun moduleFindings(moduleClass: KClass<out UltiToolsPlugin>): List<KotlinCheckFinding> =
        moduleFindings(moduleClass.java)

    /**
     * Fails with one [AssertionError] naming every finding, or returns normally when there are none.
     */
    @JvmStatic
    fun assertValid(vararg types: Class<*>) {
        failOn(findings(*types))
    }

    /**
     * Kotlin-first overload of [assertValid].
     */
    fun assertValid(vararg types: KClass<*>) {
        failOn(findings(*types))
    }

    /**
     * Like [assertValid], including the `@ContextEntry` target of a module main class.
     */
    @JvmStatic
    fun assertModuleValid(moduleClass: Class<*>) {
        failOn(moduleFindings(moduleClass))
    }

    /**
     * Kotlin-first overload of [assertModuleValid].
     */
    fun assertModuleValid(moduleClass: KClass<out UltiToolsPlugin>) {
        failOn(moduleFindings(moduleClass))
    }

    private fun failOn(findings: List<KotlinCheckFinding>) {
        if (findings.isEmpty()) {
            return
        }
        throw AssertionError(
            buildString {
                append("Kotlin shapes are not supported by UltiTools:\n")
                findings.forEach { append("  - ").append(it.render()).append('\n') }
            }.trimEnd(),
        )
    }
}
