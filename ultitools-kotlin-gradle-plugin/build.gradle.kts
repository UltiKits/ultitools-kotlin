import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `java-gradle-plugin`
    alias(libs.plugins.kotlin.jvm)
    `maven-publish`
}

group = rootProject.group
version = rootProject.version

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_25)
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(25)
}

dependencies {
    implementation(libs.kotlin.gradle.plugin)
    implementation(libs.kotlin.allopen)
    implementation(libs.ksp.gradle.plugin)

    testImplementation(gradleTestKit())
    testImplementation(libs.junit.jupiter.engine)
    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.processResources {
    filesMatching("com/ultikits/ultitools/gradle/plugin.properties") {
        expand("version" to project.version)
    }
}

gradlePlugin {
    plugins {
        create("ultitoolsKotlin") {
            id = "com.ultikits.kotlin"
            implementationClass = "com.ultikits.ultitools.gradle.UltiToolsKotlinPlugin"
            displayName = "UltiTools Kotlin"
            description = "Applies Kotlin, all-open, framework dependencies and optional KSP shape checks to an UltiTools module."
        }
    }
}

tasks.test {
    useJUnitPlatform()
}
