package com.ultikits.ultitools.kotlin.checks

import com.ultikits.ultitools.annotations.ConfigEntry
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import kotlin.properties.Delegates

/** Config-shape checks for Kotlin configuration classes. */
class ConfigShapeChecksTest {

    /** A plain `var` is the supported setting shape. */
    class ValidConfig {
        /** A mutable setting the configuration layer can bind. */
        @ConfigEntry
        var greeting: String = "hi"
    }

    /** A `val` setting compiles to a final field. */
    class ValConfig {
        /** A final setting that cannot be written by the configuration layer. */
        @ConfigEntry
        val greeting: String = "hi"
    }

    /** A delegated property stores its value outside the annotated field. */
    class DelegatedConfig {
        /** A valid setting placed beside a delegated helper property. */
        @ConfigEntry
        var greeting: String = "hi"

        /** Delegated state, reported because it cannot be a configuration setting. */
        var other: String by Delegates.observable("x") { _, _, _ -> }
    }

    /** A mutable setting has no findings. */
    @Test
    fun acceptsMutableSetting() {
        assertThat(ConfigShapeChecks.check(ValidConfig::class.java)).isEmpty()
    }

    /** A final setting is reported as an immutable column. */
    @Test
    fun reportsFinalSetting() {
        val findings = ConfigShapeChecks.check(ValConfig::class.java)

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
}
