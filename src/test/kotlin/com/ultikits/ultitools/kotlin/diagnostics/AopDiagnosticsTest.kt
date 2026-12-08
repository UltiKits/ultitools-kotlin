package com.ultikits.ultitools.kotlin.diagnostics

import com.ultikits.ultitools.annotations.Transactional
import com.ultikits.ultitools.kotlin.checks.KotlinCheckFinding
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

/** Kotlin-aware AOP diagnostics. */
class AopDiagnosticsTest {

    /** A final Kotlin class cannot be subclassed by the proxy. */
    @Transactional
    class FinalClassService {
        /** The method that would have been advised. */
        fun work(): String = "work"
    }

    /** An open class whose annotated method is still final by Kotlin's default. */
    open class FinalMethodService {
        /** A final annotated method. */
        @Transactional
        fun work(): String = "work"
    }

    /** A suspend function cannot be advised by an inheritance proxy. */
    open class SuspendService {
        /** A suspend annotated method. */
        @Transactional
        suspend fun work(): String = "work"
    }

    /** The supported shape: an open class with an open annotated method. */
    open class OpenService {
        /** An overridable annotated method. */
        @Transactional
        open fun work(): String = "work"
    }

    /** A final class is reported with the open-class / all-open remedy. */
    @Test
    fun reportsFinalClass() {
        val finding = AopDiagnostics.check(FinalClassService::class.java)
            .single { it.kind == KotlinCheckFinding.Kind.FINAL_CLASS }

        assertThat(finding.render()).contains("open class", "all-open")
    }

    /** A final method in an open class is reported with the open-fun remedy. */
    @Test
    fun reportsFinalMethod() {
        val finding = AopDiagnostics.check(FinalMethodService::class.java)
            .single { it.kind == KotlinCheckFinding.Kind.FINAL_METHOD }

        assertThat(finding.render()).contains("open fun")
    }

    /** A suspend annotated method is reported with its own kind. */
    @Test
    fun reportsSuspendMethod() {
        val finding = AopDiagnostics.check(SuspendService::class.java)
            .single { it.kind == KotlinCheckFinding.Kind.SUSPEND_METHOD }

        assertThat(finding.render()).contains("suspend", "non-suspend")
    }

    /** An open class with an open method has no findings. */
    @Test
    fun acceptsOpenShape() {
        assertThat(AopDiagnostics.check(OpenService::class.java)).isEmpty()
    }
}
