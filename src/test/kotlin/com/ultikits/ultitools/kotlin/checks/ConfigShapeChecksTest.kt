package com.ultikits.ultitools.kotlin.checks

import com.ultikits.ultitools.abstracts.AbstractConfigEntity
import com.ultikits.ultitools.annotations.ConfigEntity
import com.ultikits.ultitools.annotations.ConfigEntry
import kotlin.properties.Delegates
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test

/** Config-shape checks for Kotlin configuration classes. */
class ConfigShapeChecksTest {

    /** A plain `var` is the supported setting shape. */
    @ConfigEntity("kt_check_valid.yml")
    class ValidConfig : AbstractConfigEntity("kt_check_valid.yml") {
        /** A mutable setting the configuration layer can bind. */
        @ConfigEntry
        var greeting: String = "hi"
    }

    /** A `val` setting compiles to a final field. */
    @ConfigEntity("kt_check_value.yml")
    class ValConfig : AbstractConfigEntity("kt_check_value.yml") {
        /** A final setting that cannot be written by the configuration layer. */
        @ConfigEntry
        val greeting: String = "hi"
    }

    /** A delegated property stores its value outside the annotated field. */
    @ConfigEntity("kt_check_delegated.yml")
    class DelegatedConfig : AbstractConfigEntity("kt_check_delegated.yml") {
        /** A valid setting placed beside a delegated helper property. */
        @ConfigEntry
        var greeting: String = "hi"

        /** Delegated state, reported because it cannot be a configuration setting. */
        var other: String by Delegates.observable("x") { _, _, _ -> }
    }

    /** A service is not a configuration class, so its delegate is not a failed setting. */
    class ServiceWithDelegate {
        /** Ordinary delegated state, common in a service. */
        var state: String by Delegates.observable("") { _, _, _ -> }
    }

    /** A mutable setting has no findings. */
    @Test
    fun acceptsMutableSetting() {
        assertThat(ConfigShapeChecks.check(ValidConfig::class.java)).isEmpty()
    }

    /** A final setting is reported as an immutable column. */
    @Test
    fun reportsFinalSetting() {
        val findings = ConfigShapeChecks.check(ValConfig::class)

        assertThat(findings).hasSize(1)
        assertThat(findings.single().kind).isEqualTo(KotlinCheckFinding.Kind.IMMUTABLE_COLUMN)
        assertThat(findings.single().render()).contains("greeting", "var")
    }

    /** A delegated property is reported with the property it backs. */
    @Test
    fun reportsDelegatedProperty() {
        val findings = ConfigShapeChecks.check(DelegatedConfig::class.java)

        assertThat(findings).hasSize(1)
        assertThat(findings.single().kind).isEqualTo(KotlinCheckFinding.Kind.DELEGATED_PROPERTY)
        assertThat(findings.single().render()).contains("other", "plain")
    }

    /** A non-configuration Kotlin class is not treated as a config entity. */
    @Test
    fun ignoresNonConfigurationClasses() {
        assertThat(ConfigShapeChecks.check(ServiceWithDelegate::class.java)).isEmpty()
    }

    /** `requireValid` aggregates every config's findings into one exception. */
    @Test
    fun requireValidAggregatesFindings() {
        assertThatThrownBy {
            ConfigShapeChecks.requireValid(ValConfig::class, DelegatedConfig::class)
        }
            .isInstanceOf(IllegalStateException::class.java)
            .hasMessageContaining(ValConfig::class.java.name)
            .hasMessageContaining(DelegatedConfig::class.java.name)
    }
}
