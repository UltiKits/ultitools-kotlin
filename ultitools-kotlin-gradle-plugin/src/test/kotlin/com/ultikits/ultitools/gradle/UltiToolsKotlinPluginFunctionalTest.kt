package com.ultikits.ultitools.gradle

import java.lang.reflect.Modifier
import java.net.URLClassLoader
import java.nio.file.Files
import java.nio.file.Path
import org.assertj.core.api.Assertions.assertThat
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir

/** End-to-end: a module applies only this plugin and gets an open advised class. */
class UltiToolsKotlinPluginFunctionalTest {

    @TempDir
    lateinit var projectDir: Path

    /** The AOP annotations are opened without an `open` keyword in the module source. */
    @Test
    fun opensAdvisedClass() {
        writeSettings()
        writeBuildScript()
        writeSource()

        GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withArguments("compileKotlin", "--stacktrace")
            .build()

        val classes = projectDir.resolve("build/classes/kotlin/main")
        URLClassLoader(arrayOf(classes.toUri().toURL()), javaClass.classLoader).use { loader ->
            val advised = loader.loadClass("fixture.Advised")
            assertThat(Modifier.isFinal(advised.modifiers)).isFalse()
            val work = advised.getDeclaredMethod("work")
            assertThat(Modifier.isFinal(work.modifiers)).isFalse()
        }
    }

    /** The plugin refuses a framework version that predates BeanInstantiationExtension. */
    @Test
    fun rejectsOldFramework() {
        writeSettings()
        Files.writeString(
            projectDir.resolve("build.gradle.kts"),
            """
            plugins {
                id("com.ultikits.kotlin")
            }

            ultitoolsKotlin {
                addLibrary = false
                shapeChecks = false
                frameworkVersion = "7.4.0"
            }
            """.trimIndent(),
        )

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withArguments("help")
            .buildAndFail()

        assertThat(result.output).contains("requires UltiTools-API 7.5.0+")
    }

    /** Shape checks wire KSP tasks without resolving the processor. */
    @Test
    fun appliesKspWhenShapeChecksEnabled() {
        writeSettings()
        writeKspBuildScript()

        val result = GradleRunner.create()
            .withProjectDir(projectDir.toFile())
            .withPluginClasspath()
            .withArguments("dependencies", "--configuration", "kspKotlinProcessorClasspath")
            .build()

        assertThat(result.output).contains("ultitools-kotlin-ksp")
    }

    private fun writeKspBuildScript() {
        Files.writeString(
            projectDir.resolve("build.gradle.kts"),
            """
            plugins {
                id("com.ultikits.kotlin")
            }

            ultitoolsKotlin {
                addLibrary = false
                shapeChecks = true
                manageRepositories = false
            }
            """.trimIndent(),
        )
    }

    private fun writeSettings() {
        Files.writeString(
            projectDir.resolve("settings.gradle.kts"),
            """
            pluginManagement {
                repositories {
                    gradlePluginPortal()
                    mavenCentral()
                }
            }
            rootProject.name = "fixture"
            """.trimIndent(),
        )
    }

    private fun writeBuildScript() {
        Files.writeString(
            projectDir.resolve("build.gradle.kts"),
            """
            plugins {
                id("com.ultikits.kotlin")
            }

            ultitoolsKotlin {
                addLibrary = false
                shapeChecks = false
                manageRepositories = true
                frameworkVersion = "7.5.0-SNAPSHOT"
            }
            """.trimIndent(),
        )
    }

    private fun writeSource() {
        val source = projectDir.resolve("src/main/kotlin/fixture/Advised.kt")
        Files.createDirectories(source.parent)
        Files.writeString(
            source,
            """
            package fixture

            import com.ultikits.ultitools.annotations.Service
            import com.ultikits.ultitools.annotations.Transactional

            @Service
            class Advised {
                @Transactional
                fun work(): String = "ok"
            }
            """.trimIndent(),
        )
    }
}
