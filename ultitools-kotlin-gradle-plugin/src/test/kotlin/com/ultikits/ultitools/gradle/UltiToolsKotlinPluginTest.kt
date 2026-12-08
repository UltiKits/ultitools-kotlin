package com.ultikits.ultitools.gradle

import org.assertj.core.api.Assertions.assertThat
import org.gradle.testfixtures.ProjectBuilder
import org.junit.jupiter.api.Test

/** Configuration defaults of the plugin, without running a nested build. */
class UltiToolsKotlinPluginTest {

    /** Applying the plugin brings Kotlin and all-open with the expected defaults. */
    @Test
    fun appliesKotlinAndAllOpen() {
        val project = ProjectBuilder.builder().build()
        project.pluginManager.apply("com.ultikits.kotlin")

        assertThat(project.plugins.hasPlugin("org.jetbrains.kotlin.jvm")).isTrue()
        assertThat(project.plugins.hasPlugin("org.jetbrains.kotlin.plugin.allopen")).isTrue()

        val extension = project.extensions.getByType(UltiToolsKotlinExtension::class.java)
        assertThat(extension.frameworkVersion.get()).isEqualTo("7.5.0")
        assertThat(extension.libraryVersion.get()).isEqualTo("0.2.0-SNAPSHOT")
        assertThat(extension.jvmTarget.get()).isEqualTo("25")
        assertThat(extension.allOpen.get()).isTrue()
        assertThat(extension.shapeChecks.get()).isTrue()
        assertThat(extension.addLibrary.get()).isTrue()
    }
}
