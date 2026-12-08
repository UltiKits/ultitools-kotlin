package com.ultikits.ultitools.kotlin.diagnostics

import com.ultikits.ultitools.annotations.Autowired
import com.ultikits.ultitools.annotations.PostConstruct
import com.ultikits.ultitools.annotations.PreDestroy
import com.ultikits.ultitools.annotations.Scheduled
import com.ultikits.ultitools.annotations.command.CmdMapping
import com.ultikits.ultitools.kotlin.checks.KotlinCheckFinding
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** Suspend functions the framework invokes reflectively are reported. */
class SuspendCallbackChecksTest {

    /** One suspend function per callback the framework invokes. */
    class CallbackService {
        /** A command body the framework invokes reflectively. */
        @CmdMapping(format = "test")
        suspend fun command() = Unit

        /** A scheduled task the framework invokes reflectively. */
        @Scheduled(period = 20)
        suspend fun task() = Unit

        /** A lifecycle callback the container invokes reflectively. */
        @PostConstruct
        suspend fun start() = Unit

        /** A destroy callback the container invokes reflectively. */
        @PreDestroy
        suspend fun stop() = Unit

        /** An autowire method the container invokes reflectively. */
        @Autowired
        suspend fun inject() = Unit

        /** A suspend callback with a default argument also emits a synthetic `$default` bridge. */
        @Scheduled(period = 20)
        suspend fun taskWithDefault(value: String = "default") = Unit

        /** A normal scheduled method is callable. */
        @Scheduled(period = 20)
        fun normal() = Unit

        /** A suspend method without a framework callback is not reported. */
        suspend fun plainSuspend() = Unit
    }

    /** A callback inherited from a Kotlin superclass is still invoked by the framework. */
    open class BaseCallbacks {
        /** A scheduled suspend function declared on the base class. */
        @Scheduled(period = 20)
        open suspend fun inherited() = Unit
    }

    /** A subclass that inherits the callback without overriding it. */
    class ChildCallbacks : BaseCallbacks()

    /** Every callback shape is reported with its own role. */
    @Test
    fun reportsEverySuspendCallback() {
        val findings = SuspendCallbackChecks.check(CallbackService::class)

        assertThat(findings).hasSize(6)
        assertThat(findings).allSatisfy { finding ->
            assertThat(finding.kind).isEqualTo(KotlinCheckFinding.Kind.SUSPEND_CALLBACK)
        }
        assertThat(findings.map { it.render() })
            .anySatisfy { assertThat(it).contains("@CmdMapping", "suspend") }
            .anySatisfy { assertThat(it).contains("@Scheduled", "suspend") }
            .anySatisfy { assertThat(it).contains("@PostConstruct", "suspend") }
            .anySatisfy { assertThat(it).contains("@PreDestroy", "suspend") }
            .anySatisfy { assertThat(it).contains("@Autowired", "suspend") }
    }

    /** The compiler's synthetic default-argument bridge does not double-report the method. */
    @Test
    fun reportsDefaultArgumentBridgeOnce() {
        val locations = SuspendCallbackChecks.check(CallbackService::class).map { it.location }

        assertThat(locations.count { it.endsWith("#taskWithDefault") }).isEqualTo(1)
    }

    /** A normal method and a plain suspend method have no findings. */
    @Test
    fun ignoresCallableShapes() {
        assertThat(SuspendCallbackChecks.check(CallbackService::class).map { it.location })
            .doesNotContain("${CallbackService::class.java.name}#normal")
            .doesNotContain("${CallbackService::class.java.name}#plainSuspend")
    }

    /** A Java class is not inspected. */
    @Test
    fun ignoresJavaClasses() {
        assertThat(SuspendCallbackChecks.check(String::class.java)).isEmpty()
    }

    /** A callback declared on a superclass is found when the subclass is checked. */
    @Test
    fun findsInheritedCallback() {
        val findings = SuspendCallbackChecks.check(ChildCallbacks::class.java)

        assertThat(findings).hasSize(1)
        assertThat(findings.single().location).isEqualTo("${BaseCallbacks::class.java.name}#inherited")
    }
}
