package com.ultikits.ultitools.kotlin.junit

import com.ultikits.ultitools.abstracts.UltiToolsPlugin
import com.ultikits.ultitools.kotlin.checks.KotlinShapeAssertions
import kotlin.reflect.KClass
import org.junit.jupiter.api.extension.BeforeAllCallback
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ExtensionContext

/**
 * Declares the classes whose Kotlin shapes a test class wants verified before any test runs.
 *
 * ```kotlin
 * @CheckKotlinShapes(MyEntity::class, MyConfig::class, MyService::class)
 * class ModuleShapeTest
 * ```
 *
 * The annotation registers [KotlinShapeExtension] itself, so a test class needs no separate
 * `@ExtendWith`. A module main class passed here is checked together with its `@ContextEntry`
 * target, exactly like [KotlinShapeAssertions.assertValid].
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@ExtendWith(KotlinShapeExtension::class)
annotation class CheckKotlinShapes(vararg val value: KClass<*>)

/**
 * Declares a module main class and, optionally, the classes it owns whose Kotlin shapes a test
 * class wants verified.
 *
 * ```kotlin
 * @CheckKotlinModule(MyModule::class, MyEntity::class, MyConfig::class, MyService::class)
 * class ModuleShapeTest
 * ```
 *
 * The module main class is checked with [KotlinShapeAssertions.assertModuleValid], which also
 * inspects the `@ContextEntry` target it names; every type in [value] is checked with
 * [KotlinShapeAssertions.assertValid].
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@ExtendWith(KotlinModuleShapeExtension::class)
annotation class CheckKotlinModule(
    val module: KClass<out UltiToolsPlugin>,
    vararg val value: KClass<*>,
)

/**
 * Runs [KotlinShapeAssertions.assertValid] for a test class annotated with [CheckKotlinShapes].
 *
 * A missing annotation is a no-op, so adding the extension to a base test class is harmless.
 * A finding fails the test class with one [AssertionError] naming every problem.
 */
class KotlinShapeExtension : BeforeAllCallback {

    override fun beforeAll(context: ExtensionContext) {
        val annotation = context.requiredTestClass.getAnnotation(CheckKotlinShapes::class.java)
            ?: return
        KotlinShapeAssertions.assertValid(*annotation.value)
    }
}

/**
 * Runs the module and class checks declared by [CheckKotlinModule].
 *
 * The module assertion runs after the listed classes, so a broken entity is reported by its own
 * finding first; either failure fails the test class before any test method runs.
 */
class KotlinModuleShapeExtension : BeforeAllCallback {

    override fun beforeAll(context: ExtensionContext) {
        val annotation = context.requiredTestClass.getAnnotation(CheckKotlinModule::class.java)
            ?: return
        if (annotation.value.isNotEmpty()) {
            KotlinShapeAssertions.assertValid(*annotation.value)
        }
        KotlinShapeAssertions.assertModuleValid(annotation.module)
    }
}
