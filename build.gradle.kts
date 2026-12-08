import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    `java-library`
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.dokka)
    alias(libs.plugins.dokka.javadoc)
    `maven-publish`
    signing
}

group = providers.gradleProperty("group").get()
version = providers.gradleProperty("version").get()

val ultitoolsVersion = providers.gradleProperty("ultitoolsVersion").get()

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
    compileOnly("com.ultikits:UltiTools-API:$ultitoolsVersion")
    compileOnly(libs.paper.api)
    compileOnly(libs.junit.jupiter.api)

    api(libs.kotlinx.coroutines.core)

    testImplementation("com.ultikits:UltiTools-API:$ultitoolsVersion")
    testImplementation(libs.paper.api)
    testImplementation(libs.junit.jupiter.engine)
    testImplementation(libs.mockito.core)
    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

val dokkaJavadocJar = tasks.register<Jar>("dokkaJavadocJar") {
    description = "A Javadoc JAR containing Dokka Javadoc"
    from(tasks.named("dokkaGeneratePublicationJavadoc"))
    archiveClassifier.set("javadoc")
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            from(components["java"])
            artifact(dokkaJavadocJar)
            pom {
                name.set("UltiTools Kotlin")
                description.set("Kotlin support for UltiTools-API: Kotlin-friendly helpers, checks and coroutine bridges.")
                url.set("https://github.com/UltiKits/ultitools-kotlin")
                licenses {
                    license {
                        name.set("MIT License")
                        url.set("https://raw.githubusercontent.com/UltiKits/ultitools-kotlin/main/LICENSE")
                        distribution.set("repo")
                    }
                }
                scm {
                    connection.set("scm:git:git@github.com:UltiKits/ultitools-kotlin.git")
                    developerConnection.set("scm:git:git@github.com:UltiKits/ultitools-kotlin.git")
                    url.set("https://github.com/UltiKits/ultitools-kotlin")
                }
            }
        }
    }
}

signing {
    if (providers.gradleProperty("sign").isPresent) {
        sign(publishing.publications)
    }
}

val buildAll = tasks.register("buildAll") {
    group = "build"
    description = "Builds the library and every subproject."
    dependsOn(tasks.named("build"))
}

val publishAllToMavenLocal = tasks.register("publishAllToMavenLocal") {
    group = "publishing"
    description = "Publishes the library and every publishable subproject to the local Maven repository."
    dependsOn(tasks.named("publishToMavenLocal"))
}

gradle.projectsEvaluated {
    buildAll.configure {
        dependsOn(subprojects.mapNotNull { it.tasks.findByName("build") })
    }
    publishAllToMavenLocal.configure {
        dependsOn(subprojects.mapNotNull { it.tasks.findByName("publishToMavenLocal") })
    }
}
