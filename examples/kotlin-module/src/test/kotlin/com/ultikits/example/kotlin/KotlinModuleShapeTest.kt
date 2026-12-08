package com.ultikits.example.kotlin

import com.ultikits.ultitools.kotlin.checks.KotlinShapeAssertions
import com.ultikits.ultitools.kotlin.diagnostics.AopDiagnostics
import com.ultikits.ultitools.kotlin.junit.CheckKotlinShapes
import com.ultikits.ultitools.kotlin.junit.KotlinShapeExtension
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith

/**
 * The example module's own shape test: the annotations run the checks before any test method, and
 * [KotlinShapeAssertions.assertModuleValid] also inspects the module main class.
 */
@ExtendWith(KotlinShapeExtension::class)
@CheckKotlinShapes(KotlinExampleConfig::class, KotlinGreeting::class, KotlinGreetingService::class)
class KotlinModuleShapeTest {

    /** The module main class has no unsupported Kotlin shape. */
    @Test
    fun moduleMainClassIsValid() {
        KotlinShapeAssertions.assertModuleValid(KotlinExampleModule::class.java)
    }

    /** The transactional service is open in both Kotlin and AOP terms. */
    @Test
    fun transactionalServiceIsOpen() {
        assertThat(AopDiagnostics.check(KotlinGreetingService::class.java)).isEmpty()
    }
}
