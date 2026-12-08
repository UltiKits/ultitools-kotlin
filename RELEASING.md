# Releasing

Status: `0.2.x` is distributed through JitPack. The library, Gradle plugin and KSP processor are
published from one Gradle build.

## JitPack (current)

A tag is the version. Tag only a commit whose `gradle.properties` `version` matches the tag, and
push both.

JitPack runs `jitpack.yml`:

```yaml
jdk:
  - openjdk25
install:
  - ./gradlew publishAllToMavenLocal -x test --no-daemon
```

The committed Gradle wrapper pins Gradle 9.8.1. `publishAllToMavenLocal` publishes the library, the
Gradle plugin (including its plugin marker) and the KSP processor.

JitPack publishes a multi-module Gradle project under
`com.github.UltiKits.ultitools-kotlin:<artifact>:<tag>`. The first tagged build is the source of
truth: look up the coordinate on JitPack, update the README/COMPATIBILITY snippets with it, and keep
the old `com.github.UltiKits:ultitools-kotlin:0.1.0` coordinate for 0.1.x consumers. If JitPack's
JDK list does not accept `openjdk25`, adjust the `jdk:` key (the build itself requires Java 25).

## Artifacts

A release publishes:

- `ultitools-kotlin-<version>.jar` — the library;
- `ultitools-kotlin-<version>-sources.jar` — Kotlin sources;
- `ultitools-kotlin-<version>-javadoc.jar` — Dokka's Javadoc output;
- `ultitools-kotlin-gradle-plugin-<version>.jar` — the `com.ultikits.kotlin` plugin;
- `ultitools-kotlin-ksp-<version>.jar` — the KSP processor.

The plugin and the processor are build-time artifacts; they are not shaded into a module.

## Rehearsal (no credentials)

```bash
./gradlew clean buildAll
./gradlew publishAllToMavenLocal
```

Check that the three library JARs exist under `build/libs/`, that the library and KSP publications
land under `~/.m2/repository/com/ultikits/`, and that the library JAR has no `kotlin/**` entries (it
depends on the standard library, it does not shade it). Also check that the JAR contains
`META-INF/services/com.ultikits.ultitools.context.BeanInstantiationExtension` naming
`com.ultikits.ultitools.kotlin.runtime.UltiToolsKotlinExtension`; without it the runtime adapter is
never discovered.

## Publishing to Maven Central (later)

The `publishing` blocks use the `com.ultikits` coordinates and attach sources and Javadoc. When the
runtime interface is final and the namespace is verified:

1. Add the Central repository to the publishing section (credentials from
   `~/.m2/settings.xml` or environment variables).
2. Make a GPG key available and run with `-Psign` (the signing block only signs when that property
   is present).
3. Run `./gradlew publishAllPublicationsToCentralRepository` (repository name configured in the
   build), then release from the Central Portal.

The Gradle plugin is then resolvable from the plain plugin marker instead of the JitPack
`eachPlugin` mapping.

## Version policy

- `0.2.x` until the runtime extension adapter ships; the public surface may still change.
- The library follows the framework line it targets, not the framework's release cadence.
- A framework release never waits for this library, and this library never blocks a framework
  release.
