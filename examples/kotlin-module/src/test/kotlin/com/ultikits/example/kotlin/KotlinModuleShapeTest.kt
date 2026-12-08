package com.ultikits.example.kotlin

import com.ultikits.ultitools.kotlin.checks.KotlinShapeAssertions
import com.ultikits.ultitools.kotlin.diagnostics.AopDiagnostics
import com.ultikits.ultitools.kotlin.junit.CheckKotlinModule
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/**
 * The example module's own shape test.
 *
 * [CheckKotlinModule] runs the checks before any test method and inspects the module's
 * `@ContextEntry` target as well; [KotlinShapeAssertions.assertModuleValid] shows the explicit call
 * with a KClass.
 */
@CheckKotlinModule(
    KotlinExampleModule::class,
    KotlinExampleConfig::class,
    KotlinGreeting::class,
    KotlinGreetingService::class,
)
class KotlinModuleShapeTest {

    /** The module main class has no unsupported Kotlin shape, including its @ContextEntry. */
    @Test
    fun moduleMainClassIsValid() {
        KotlinShapeAssertions.assertModuleValid(KotlinExampleModule::class)
    }

    /** The transactional service is open in AOP terms through the all-open compiler plugin. */
    @Test
    fun transactionalServiceIsOpen() {
        assertThat(AopDiagnostics.check(KotlinGreetingService::class)).isEmpty()
    }
}
