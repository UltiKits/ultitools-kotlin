package com.ultikits.ultitools.kotlin.checks

import com.ultikits.ultitools.abstracts.AbstractConfigEntity
import com.ultikits.ultitools.abstracts.UltiToolsPlugin
import com.ultikits.ultitools.annotations.Component
import com.ultikits.ultitools.annotations.ConfigEntity
import com.ultikits.ultitools.annotations.Configuration
import com.ultikits.ultitools.annotations.ContextEntry
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

/** Object declarations outside the bean container are reported. */
class ObjectUsageChecksTest {

    /** A container bean written as an object is supported by the extension point. */
    @Component
    object SupportedComponentObject

    /** A configuration class written as an object is constructed outside the container. */
    @Configuration
    object UnsupportedConfigurationObject

    /** A configuration entity written as an object is constructed outside the container. */
    @ConfigEntity("config/object.yml")
    object UnsupportedConfigObject : AbstractConfigEntity("config/object.yml")

    /** A module main class written as an object is constructed outside the container. */
    object UnsupportedModuleObject : UltiToolsPlugin()

    /** A context-entry target constructed by the framework outside the bean container. */
    object ObjectContextEntry

    /** A normal module class whose @ContextEntry target is an object. */
    @ContextEntry(ObjectContextEntry::class)
    class ModuleWithObjectContextEntry : UltiToolsPlugin()

    /** A component object is not reported. */
    @Test
    fun acceptsComponentObject() {
        assertThat(ObjectUsageChecks.check(SupportedComponentObject::class.java)).isEmpty()
    }

    /** A configuration object is reported with the type and remedy. */
    @Test
    fun reportsConfigurationObject() {
        val finding = ObjectUsageChecks.check(UnsupportedConfigurationObject::class.java).single()

        assertThat(finding.kind).isEqualTo(KotlinCheckFinding.Kind.UNSUPPORTED_OBJECT)
        assertThat(finding.render()).contains("@Configuration", "class", "no-arg constructor")
    }

    /** A configuration entity object is reported. */
    @Test
    fun reportsConfigEntityObject() {
        val finding = ObjectUsageChecks.check(UnsupportedConfigObject::class.java).single()

        assertThat(finding.render()).contains("@ConfigEntity")
    }

    /** A module main class object is reported without initializing the object. */
    @Test
    fun reportsModuleMainObject() {
        val finding = ObjectUsageChecks.check(UnsupportedModuleObject::class.java).single()

        assertThat(finding.render()).contains("module main class")
    }

    /** An object named by @ContextEntry is reported through checkModule. */
    @Test
    fun reportsObjectContextEntryTarget() {
        val finding = ObjectUsageChecks.checkModule(ModuleWithObjectContextEntry::class.java).single()

        assertThat(finding.kind).isEqualTo(KotlinCheckFinding.Kind.UNSUPPORTED_OBJECT)
        assertThat(finding.render()).contains("@ContextEntry", "object declaration")
    }
}
