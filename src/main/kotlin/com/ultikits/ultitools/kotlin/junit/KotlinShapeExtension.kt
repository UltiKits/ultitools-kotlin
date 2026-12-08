package com.ultikits.ultitools.kotlin.junit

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
 * `@ExtendWith`.
 */
@Target(AnnotationTarget.CLASS)
@Retention(AnnotationRetention.RUNTIME)
@ExtendWith(KotlinShapeExtension::class)
annotation class CheckKotlinShapes(vararg val value: KClass<*>)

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
        val types = annotation.value.map { it.java }.toTypedArray()
        KotlinShapeAssertions.assertValid(*types)
    }
}
