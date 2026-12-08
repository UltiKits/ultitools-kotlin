package com.ultikits.ultitools.gradle

import com.google.devtools.ksp.gradle.KspExtension
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.compile.JavaCompile
import org.jetbrains.kotlin.allopen.gradle.AllOpenExtension
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

/**
 * Configures an UltiTools module in one plugin application.
 *
 * The plugin:
 * - applies Kotlin JVM and the all-open compiler plugin;
 * - opens the framework's AOP annotations (`@Service`, `@Component`, `@Configuration`,
 *   `@Transactional`, `@ExceptionCatch`);
 * - adds UltiTools-API and Paper as `compileOnly`, and this library as `implementation`;
 * - optionally applies KSP with the compile-time shape checks.
 *
 * The plugin pins Kotlin 2.5.0 through its own classpath; a project that needs another Kotlin
 * version should apply Kotlin itself and use the manual all-open recipe instead of this plugin.
 */
class UltiToolsKotlinPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        val extension = project.extensions.create(
            "ultitoolsKotlin",
            UltiToolsKotlinExtension::class.java,
        )

        project.pluginManager.apply("org.jetbrains.kotlin.jvm")
        project.pluginManager.apply("org.jetbrains.kotlin.plugin.allopen")
        project.pluginManager.apply("com.google.devtools.ksp")

        project.extensions.configure(KspExtension::class.java) { ksp ->
            ksp.arg("ultitools.allOpen", extension.allOpen.map { it.toString() })
        }

        project.extensions.configure(KotlinJvmProjectExtension::class.java) { kotlin ->
            kotlin.compilerOptions.jvmTarget.set(extension.jvmTarget.map(JvmTarget::fromTarget))
        }
        project.tasks.withType(JavaCompile::class.java).configureEach { task ->
            task.options.release.set(extension.jvmTarget.map { it.toInt() })
        }

        project.dependencies.addProvider(
            "compileOnly",
            extension.frameworkVersion.map { "com.ultikits:UltiTools-API:$it" },
        )
        project.dependencies.addProvider(
            "compileOnly",
            extension.paperVersion.map { "io.papermc.paper:paper-api:$it" },
        )

        project.afterEvaluate {
            requireSupportedFramework(extension.frameworkVersion.get())
            if (extension.addLibrary.get()) {
                project.dependencies.add(
                    "implementation",
                    "${extension.libraryNotation.get()}:${extension.libraryVersion.get()}",
                )
            }
            if (extension.manageRepositories.get()) {
                project.repositories.mavenCentral()
                project.repositories.maven {
                    it.url = project.uri("https://repo.papermc.io/repository/maven-public/")
                }
                project.repositories.maven {
                    it.url = project.uri("https://central.sonatype.com/repository/maven-snapshots/")
                }
            }
            if (extension.allOpen.get()) {
                project.extensions.getByType(AllOpenExtension::class.java)
                    .annotations(AOP_ANNOTATIONS)
            }
            if (extension.shapeChecks.get()) {
                addShapeChecks(project, extension)
            }
        }
    }

    private fun addShapeChecks(project: Project, extension: UltiToolsKotlinExtension) {
        val notation = "${extension.kspNotation.get()}:${extension.libraryVersion.get()}"
        // KSP copies the `ksp` configuration into per-compilation processor classpaths when it is
        // applied, so a dependency added after evaluation is not seen by `kspKotlin`. Add the
        // processor to the concrete classpaths as well as to `ksp` for IDE/tooling visibility.
        project.dependencies.add("ksp", notation)
        project.configurations
            .filter { it.name.endsWith("ProcessorClasspath") }
            .forEach { configuration ->
                project.dependencies.add(configuration.name, notation)
            }
    }

    private fun requireSupportedFramework(version: String) {
        val parts = version.substringBefore('-').split('.')
        val major = parts.getOrNull(0)?.toIntOrNull() ?: return
        val minor = parts.getOrNull(1)?.toIntOrNull() ?: return
        if (major < 7 || (major == 7 && minor < 5)) {
            throw GradleException(
                "The com.ultikits.kotlin plugin requires UltiTools-API 7.5.0+, but frameworkVersion is " +
                    "'$version'. Use the 0.1.x library for the 7.4.0 line.",
            )
        }
    }

    private companion object {
        /** The framework annotations whose declarations the inheritance-based AOP must override. */
        val AOP_ANNOTATIONS = listOf(
            "com.ultikits.ultitools.annotations.Service",
            "com.ultikits.ultitools.annotations.Component",
            "com.ultikits.ultitools.annotations.Configuration",
            "com.ultikits.ultitools.annotations.Transactional",
            "com.ultikits.ultitools.annotations.ExceptionCatch",
        )
    }
}
