package com.ultikits.ultitools.gradle

import java.util.Properties
import javax.inject.Inject
import org.gradle.api.provider.Property
import org.gradle.api.provider.ProviderFactory

/**
 * Configuration for the `com.ultikits.kotlin` Gradle plugin.
 *
 * Every property has a working default; a module only overrides the version it pins.
 */
abstract class UltiToolsKotlinExtension @Inject constructor(
    providers: ProviderFactory,
) {

    /** UltiTools-API version added as `compileOnly`. */
    abstract val frameworkVersion: Property<String>

    /** Paper API version added as `compileOnly`. */
    abstract val paperVersion: Property<String>

    /** Version of the library, Gradle plugin and KSP processor; defaults to this plugin's version. */
    abstract val libraryVersion: Property<String>

    /** Maven/Gradle coordinate of the library, without a version. */
    abstract val libraryNotation: Property<String>

    /** Maven/Gradle coordinate of the KSP processor, without a version. */
    abstract val kspNotation: Property<String>

    /** Whether to add the library as an `implementation` dependency. */
    abstract val addLibrary: Property<Boolean>

    /** Whether to open the framework's AOP annotations through the all-open compiler plugin. */
    abstract val allOpen: Property<Boolean>

    /** Whether to apply KSP and add the compile-time shape checks. */
    abstract val shapeChecks: Property<Boolean>

    /** Whether to add the repositories the framework and Paper need. */
    abstract val manageRepositories: Property<Boolean>

    /** JVM bytecode target for Kotlin and Java. */
    abstract val jvmTarget: Property<String>

    init {
        frameworkVersion.convention(providers.gradleProperty("ultitoolsVersion").orElse("7.5.0"))
        paperVersion.convention(providers.gradleProperty("paperVersion").orElse("26.3.build.258-stable"))
        libraryVersion.convention(
            providers.gradleProperty("ultitoolsKotlinVersion").orElse(PluginVersion.value),
        )
        libraryNotation.convention("com.github.UltiKits.ultitools-kotlin:ultitools-kotlin")
        kspNotation.convention("com.github.UltiKits.ultitools-kotlin:ultitools-kotlin-ksp")
        addLibrary.convention(true)
        allOpen.convention(true)
        shapeChecks.convention(true)
        manageRepositories.convention(false)
        jvmTarget.convention("25")
    }
}

/** The version written into this plugin's jar by the build. */
internal object PluginVersion {
    val value: String by lazy {
        val stream = PluginVersion::class.java.getResourceAsStream("plugin.properties")
            ?: return@lazy "unspecified"
        stream.use { input ->
            Properties().apply { load(input) }.getProperty("version") ?: "unspecified"
        }
    }
}
