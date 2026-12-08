package com.ultikits.ultitools.kotlin.checks

import com.ultikits.ultitools.abstracts.data.BaseDataEntity
import com.ultikits.ultitools.annotations.Column
import com.ultikits.ultitools.annotations.Table
import com.ultikits.ultitools.kotlin.diagnostics.SuspendCallbackChecksTest
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

/** The aggregate check facade. */
class KotlinShapeAssertionsTest {

    /** A valid entity for the positive case. */
    @Table("kt_assert_valid")
    class ValidEntity : BaseDataEntity<String>() {
        /** A mutable column. */
        @Column("label")
        var label: String = ""
    }

    /** An entity whose `val` column would lose updates. */
    @Table("kt_assert_invalid")
    class InvalidEntity : BaseDataEntity<String>() {
        /** A final column. */
        @Column("label")
        val label: String = ""
    }

    /** Valid classes pass, including a service that uses a delegated property. */
    @Test
    fun acceptsValidClasses() {
        assertThatCode {
            KotlinShapeAssertions.assertValid(
                ValidEntity::class,
                ConfigShapeChecksTest.ServiceWithDelegate::class,
            )
        }
            .doesNotThrowAnyException()
    }

    /** A module assertion inspects the object @ContextEntry target. */
    @Test
    fun moduleAssertionIncludesContextEntry() {
        assertThatThrownBy {
            KotlinShapeAssertions.assertModuleValid(
                ObjectUsageChecksTest.ModuleWithObjectContextEntry::class,
            )
        }
            .isInstanceOf(AssertionError::class.java)
            .hasMessageContaining("@ContextEntry")
    }

    /** Passing a module class to the plain assertion also inspects its @ContextEntry target. */
    @Test
    fun plainAssertionIncludesModuleContextEntry() {
        assertThatThrownBy {
            KotlinShapeAssertions.assertValid(ObjectUsageChecksTest.ModuleWithObjectContextEntry::class)
        }
            .isInstanceOf(AssertionError::class.java)
            .hasMessageContaining("@ContextEntry")
    }

    /** The aggregate also runs the suspend-callback diagnostics. */
    @Test
    fun aggregateIncludesSuspendCallbacks() {
        assertThatThrownBy {
            KotlinShapeAssertions.assertValid(SuspendCallbackChecksTest.CallbackService::class)
        }
            .isInstanceOf(AssertionError::class.java)
            .hasMessageContaining("suspend")
    }

    /** Every finding is aggregated into one assertion error. */
    @Test
    fun aggregatesFindingsAcrossChecks() {
        assertThatThrownBy {
            KotlinShapeAssertions.assertValid(
                InvalidEntity::class,
                ObjectUsageChecksTest.UnsupportedConfigurationObject::class,
            )
        }
            .isInstanceOf(AssertionError::class.java)
            .hasMessageContaining(InvalidEntity::class.java.name)
            .hasMessageContaining(ObjectUsageChecksTest.UnsupportedConfigurationObject::class.java.name)
    }
}
