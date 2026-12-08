package com.ultikits.ultitools.kotlin.checks

import com.ultikits.ultitools.kotlin.diagnostics.AopDiagnostics

/**
 * One call that runs every Kotlin-shape check for a set of classes.
 *
 * Use it from a module's own test suite or a build step:
 *
 * ```kotlin
 * KotlinShapeAssertions.assertValid(
 *     MyEntity::class.java,
 *     MyConfig::class.java,
 *     MyService::class.java,
 * )
 * ```
 *
 * [assertValid] throws [AssertionError] naming every finding; [findings] returns them without
 * throwing when a caller wants its own reporting.
 */
object KotlinShapeAssertions {

    /**
     * Runs the entity, configuration, object-usage and AOP checks over [types].
     */
    @JvmStatic
    fun findings(vararg types: Class<*>): List<KotlinCheckFinding> = types.flatMap { type ->
        EntityShapeChecks.check(type) +
            ConfigShapeChecks.check(type) +
            ObjectUsageChecks.check(type) +
            AopDiagnostics.check(type)
    }

    /**
     * Fails with one [AssertionError] naming every finding, or returns normally when there are none.
     */
    @JvmStatic
    fun assertValid(vararg types: Class<*>) {
        val findings = findings(*types)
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
