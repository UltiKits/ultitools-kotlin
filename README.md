# UltiTools Kotlin

[![JitPack](https://jitpack.io/v/UltiKits/ultitools-kotlin.svg)](https://jitpack.io/#UltiKits/ultitools-kotlin)

Kotlin support for [UltiTools-API](https://github.com/UltiKits/UltiTools-Reborn), maintained outside the
framework so the core stays Kotlin-free. The direction is recorded in
[UltiTools-Reborn#1270](https://github.com/UltiKits/UltiTools-Reborn/issues/1270).

## Status

`0.2.0` provides the runtime checks, diagnostics, JUnit bridge, coroutine bridges, the Kotlin-first
helper layer, a Gradle plugin, KSP compile-time checks and the runtime
`BeanInstantiationExtension` adapter for UltiTools-API 7.5.0+. The adapter serves Kotlin `object`
beans through `INSTANCE` and removes Kotlin's default-argument bridge from the container's
constructor candidates; see [`docs/RUNTIME.md`](docs/RUNTIME.md).

The library does not change UltiTools-API's constructor-selection rules, and the adapter is scoped
to a module's own class loader through `ServiceLoader`.

## What it provides

| Area | Entry point | Notes |
|---|---|---|
| Kotlin declaration detection | `KotlinMetadata` | `object` instances, default-argument bridge constructors, `suspend` methods, delegated and final fields |
| Entity shape checks | `EntityShapeChecks` | A Kotlin `@Table` entity needs mutable `var` columns, no delegated backing field and a usable no-arg constructor |
| Config shape checks | `ConfigShapeChecks` | Flags `@ConfigEntry` properties that compile to final fields or delegate backing fields; only configuration classes are inspected |
| AOP diagnostics | `AopDiagnostics` | Explains Kotlin's final-by-default rule and refuses `suspend` advice with a readable finding |
| Suspend callback diagnostics | `SuspendCallbackChecks` | `suspend` methods the framework invokes reflectively (`@CmdMapping`, `@Scheduled`, `@PostConstruct`, `@PreDestroy`, `@Autowired`) |
| Object usage checks | `ObjectUsageChecks` | Reports `object` module main classes, `@ConfigEntity` and `@Configuration`, which the container extension cannot serve; component objects are accepted |
| Aggregate test check | `KotlinShapeAssertions` | One call runs every check over a set of classes; a module class is checked together with its `@ContextEntry` target |
| Compile-time checks | `ultitools-kotlin-ksp` | The same shape rules as a KSP processor, so a Gradle build fails on the declaration instead of a test |
| Gradle plugin | `com.ultikits.kotlin` | Applies Kotlin JVM and all-open, adds framework/Paper dependencies, and wires the optional KSP checks |
| JUnit 5 bridge | `@CheckKotlinShapes`, `@CheckKotlinModule` + extensions | Declarative shape verification for a test class, including a module's `@ContextEntry` |
| Coroutine bridges | `coroutines/Coroutines.kt` | `TaskContext` as a dispatcher or scope; `transactionAsync` runs a blocking transaction on `Dispatchers.IO` and suspends the caller |
| Module base class | `KotlinModule` | module-lifetime coroutine scope, cancelled on unload; `ModuleCoroutineScope` for the plain base class |
| Runtime bean integration | `UltiToolsKotlinExtension` | `BeanInstantiationExtension` provider: Kotlin `object` beans and default-argument constructors in the container; requires UltiTools-API 7.5.0+ |
| Typed columns and queries | `ext/DataExtensions.kt` | `MyEntity::message eq "hi"`, typed `where`/`orderBy`, `firstOrNull`, `operator[id]`, `withIo` |
| Kotlin accessors | `ext/PluginExtensions.kt` | reified `config<T>()`/`dataOperator<T>()`, plus `scheduler`, `messages` and `eventBus` |
| Event helpers | `ext/EventExtensions.kt` | reified `eventBus.subscribe<MyEvent> { ... }` |
| Scheduling and coroutines | `ext/SchedulingExtensions.kt` | `supplyAwait`, `runAwait`, `TaskHandle.await`, `delayTicks`, ticker flow and `5.ticks` |
| Message arguments | `ext/TextExtensions.kt` | `messages.text("key", "name" to value)` |
| GUI, item and command DSL | `ext/GuiExtensions.kt`, `ext/ItemExtensions.kt`, `ext/CommandExtensions.kt` | Type-safe widget/item builders, typed command parameters, sender replies and a Brigadier factory |

The helper layer is plain Kotlin over the framework's Java API: it does not use `kotlin-reflect` and
adds no new library dependency. The Gradle plugin and KSP processor are build-time tools; the runtime
JAR still contains only the library.

## Install

The recommended module setup is the Gradle plugin. In `settings.gradle.kts`:

```kotlin
pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
        maven("https://jitpack.io")
    }
    resolutionStrategy {
        eachPlugin {
            if (requested.id.id == "com.ultikits.kotlin") {
                useModule(
                    "com.github.UltiKits.ultitools-kotlin:ultitools-kotlin-gradle-plugin:${requested.version}",
                )
            }
        }
    }
}
```

The plugin needs the framework and Paper repositories, so declare them where the module resolves
dependencies:

```kotlin
repositories {
    mavenCentral()
    maven("https://repo.papermc.io/repository/maven-public/")
    maven("https://central.sonatype.com/repository/maven-snapshots/") {
        mavenContent { snapshotsOnly() }
    }
}
```

Then apply one plugin:

```kotlin
plugins {
    id("com.ultikits.kotlin") version "0.2.0"
}

ultitoolsKotlin {
    frameworkVersion = "7.5.0-SNAPSHOT"
    paperVersion = "26.3.build.258-stable"
    shapeChecks = true
}
```

The plugin applies Kotlin JVM and all-open, adds UltiTools-API and Paper as `compileOnly`, adds this
library as `implementation`, and applies KSP with the compile-time shape checks. The framework line
is still `7.5.0-SNAPSHOT`; change the version to `7.5.0` once that release is available. The plugin
rejects a `frameworkVersion` below 7.5.0. `shapeChecks = false` turns the processor off while keeping
the rest. Set `manageRepositories = true` if the plugin should
add the framework and Paper repositories; leaving it `false` (the default) keeps Gradle's
`FAIL_ON_PROJECT_REPOS` setting intact.

A project that needs a different Kotlin version applies `kotlin("jvm")` itself, enables the
[manual all-open recipe](docs/USAGE.md#build-setup-all-open) and adds the library/KSP dependencies
directly. The version catalog and `docs/USAGE.md` show the coordinates.

## Supported shapes

- Container beans written as Kotlin classes, including classes with default arguments. The
  runtime extension filters Kotlin's synthetic bridge so the container selects the real constructor.
- `object` declarations **as container beans only**: the extension returns `INSTANCE`. A module main
  class, `@ConfigEntity`, `@Configuration` or `@ContextEntry` written as an `object` is not supported
  and is documented as a limitation.
- Kotlin `@Table` entities as normal classes with `var` properties, defaults for every property and a
  no-arg constructor. A `val` column, a delegated property or a primary-constructor-only entity is
  refused with a diagnostic instead of silently losing writes.

## Compatibility

| ultitools-kotlin | Minimum UltiTools-API | Kotlin | Gradle | Runtime extension |
|---|---|---|---|---|
| 0.2.x (library, Gradle plugin, KSP) | 7.5.0+ | 2.5 | 8.14 – 9.8.1 | included (`BeanInstantiationExtension`) |
| 0.1.x (checks, coroutine bridges) | 7.4.0+ | 2.5 | n/a (Maven) | not included |

The full matrix, artifact coordinates and the framework surface used are in
[`COMPATIBILITY.md`](COMPATIBILITY.md). Usage examples are in [`docs/USAGE.md`](docs/USAGE.md);
changes are listed in [`CHANGELOG.md`](CHANGELOG.md); the release checklist is in
[`RELEASING.md`](RELEASING.md).

## Example

[`examples/kotlin-module`](examples/kotlin-module) is a minimal UltiTools module that passes the
checks and shows the supported entity, configuration, main-class and AOP shapes, the `KotlinModule`
base class, a typed query, all-open and the KSP processor. It uses the manual Gradle configuration so
it does not depend on a published plugin; the plugin's functional tests are the plugin reference.

## Development

Requires JDK 25+ and the committed Gradle wrapper (Gradle 9.8.1). Kotlin 2.5.0 is pinned in the
version catalog.

```bash
./gradlew buildAll
```

## Limitations

- The framework core does not know Kotlin. There is no core `KotlinDetector`, no Kotlin-specific error
  code and no Kotlin-specific AOP diagnostics; everything Kotlin-specific lives here.
- `@Autowired` constructor/method injection is a framework issue tracked separately, not a Kotlin feature
  of this library.
- A Kotlin `object` bean is served as-is and gets no AOP subclass, so an advised object bean should
  be a class instead.
- A `suspend` method cannot be a `@CmdMapping` command body, a `@Scheduled` task, a lifecycle callback
  or an `@Autowired` method: the framework invokes those reflectively and supplies no `Continuation`.
  `SuspendCallbackChecks` (or KSP) reports the shape with the Kotlin remedy.
- The KSP processor needs a Gradle/KSP consumer. A Maven consumer keeps using the runtime checks and
  the JUnit bridge.
- Kotlin runtime packaging is a decision for this library: it is not shaded into UltiTools-API.
  Each consumer bundles the library and `kotlin-stdlib`; service-file merging must be enabled when
  shading so the `BeanInstantiationExtension` descriptor survives. See
  [`docs/PACKAGING.md`](docs/PACKAGING.md) for the decision and the "do not relocate `kotlin.*`" rule.

## License

MIT, matching the framework. See [`LICENSE`](LICENSE).
