package com.ultikits.ultitools.kotlin.junit

import com.ultikits.ultitools.abstracts.UltiToolsPlugin
import com.ultikits.ultitools.abstracts.data.BaseDataEntity
import com.ultikits.ultitools.annotations.Column
import com.ultikits.ultitools.annotations.Table
import com.ultikits.ultitools.kotlin.checks.ObjectUsageChecksTest
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatCode
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.extension.ExtendWith
import org.junit.jupiter.api.extension.ExtensionContext
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

/** The JUnit 5 bridge for the shape checks. */
class KotlinShapeExtensionTest {

    /** A valid entity. */
    @Table("kt_junit_valid")
    class ValidEntity : BaseDataEntity<String>() {
        /** A mutable column. */
        @Column("label")
        var label: String = ""
    }

    /** An entity whose final column would lose updates. */
    @Table("kt_junit_invalid")
    class InvalidEntity : BaseDataEntity<String>() {
        /** A final column. */
        @Column("label")
        val label: String = ""
    }

    /** A test class declaring valid shapes. */
    @CheckKotlinShapes(ValidEntity::class)
    class ValidFixture

    /** A test class declaring an invalid shape. */
    @CheckKotlinShapes(InvalidEntity::class)
    class InvalidFixture

    /** A test class without the annotation. */
    class UnannotatedFixture

    /** A module class with no unsupported shape. */
    class ValidModule : UltiToolsPlugin()

    /** A test class declaring a valid module and its entities. */
    @CheckKotlinModule(ValidModule::class, ValidEntity::class)
    class ValidModuleFixture

    /** A test class whose module names an object @ContextEntry target. */
    @CheckKotlinModule(ObjectUsageChecksTest.ModuleWithObjectContextEntry::class)
    class InvalidModuleFixture

    private fun context(type: Class<*>): ExtensionContext {
        val context = mock(ExtensionContext::class.java)
        `when`(context.requiredTestClass).thenReturn(type)
        return context
    }

    /** The annotation registers the extension by itself. */
    @Test
    fun annotationRegistersExtension() {
        val extendWith = CheckKotlinShapes::class.java.getAnnotation(ExtendWith::class.java)

        assertThat(extendWith).isNotNull()
        assertThat(extendWith!!.value.map { it.java }).contains(KotlinShapeExtension::class.java)
    }

    /** Valid shapes pass silently. */
    @Test
    fun passesForValidShapes() {
        assertThatCode { KotlinShapeExtension().beforeAll(context(ValidFixture::class.java)) }
            .doesNotThrowAnyException()
    }

    /** A finding fails before the test class runs, naming the offender. */
    @Test
    fun failsForInvalidShapes() {
        assertThatThrownBy { KotlinShapeExtension().beforeAll(context(InvalidFixture::class.java)) }
            .isInstanceOf(AssertionError::class.java)
            .hasMessageContaining(InvalidEntity::class.java.name)
    }

    /** No annotation is a no-op. */
    @Test
    fun ignoresUnannotatedClass() {
        assertThatCode { KotlinShapeExtension().beforeAll(context(UnannotatedFixture::class.java)) }
            .doesNotThrowAnyException()
    }

    /** The module annotation registers the module extension by itself. */
    @Test
    fun moduleAnnotationRegistersExtension() {
        val extendWith = CheckKotlinModule::class.java.getAnnotation(ExtendWith::class.java)

        assertThat(extendWith).isNotNull()
        assertThat(extendWith!!.value.map { it.java }).contains(KotlinModuleShapeExtension::class.java)
    }

    /** A valid module and its classes pass silently. */
    @Test
    fun passesForValidModule() {
        assertThatCode { KotlinModuleShapeExtension().beforeAll(context(ValidModuleFixture::class.java)) }
            .doesNotThrowAnyException()
    }

    /** A module's object @ContextEntry target fails before the test class runs. */
    @Test
    fun failsForObjectContextEntry() {
        assertThatThrownBy { KotlinModuleShapeExtension().beforeAll(context(InvalidModuleFixture::class.java)) }
            .isInstanceOf(AssertionError::class.java)
            .hasMessageContaining("@ContextEntry")
    }

    /** No module annotation is a no-op. */
    @Test
    fun ignoresUnannotatedModuleClass() {
        assertThatCode { KotlinModuleShapeExtension().beforeAll(context(UnannotatedFixture::class.java)) }
            .doesNotThrowAnyException()
    }
}
