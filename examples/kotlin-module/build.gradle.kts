import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.allopen)
    alias(libs.plugins.ksp)
}

group = "com.ultikits.example"
version = providers.gradleProperty("version").get()

val ultitoolsVersion = providers.gradleProperty("ultitoolsVersion").get()

java {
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

allOpen {
    annotation("com.ultikits.ultitools.annotations.Service")
    annotation("com.ultikits.ultitools.annotations.Component")
    annotation("com.ultikits.ultitools.annotations.Configuration")
    annotation("com.ultikits.ultitools.annotations.Transactional")
    annotation("com.ultikits.ultitools.annotations.ExceptionCatch")
}

ksp {
    arg("ultitools.allOpen", "true")
}

dependencies {
    implementation(project(":"))
    ksp(project(":ultitools-kotlin-ksp"))
    compileOnly("com.ultikits:UltiTools-API:$ultitoolsVersion")
    compileOnly(libs.paper.api)

    testImplementation("com.ultikits:UltiTools-API:$ultitoolsVersion")
    testImplementation(libs.paper.api)
    testImplementation(libs.junit.jupiter.engine)
    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}
