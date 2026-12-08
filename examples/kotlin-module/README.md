# Kotlin example module

A minimal UltiTools module written in Kotlin. It exists to show the supported shapes and to run the
library's checks and the KSP processor in a real module build.

- `KotlinExampleModule` — a normal class main class extending `KotlinModule`, with a
  module-lifetime coroutine scope and a typed `settings` accessor. An `object` here is rejected by
  `ObjectUsageChecks`, because the framework constructs the main class outside the bean container.
- `KotlinExampleConfig` — mutable `var` settings with `@ConfigEntry`.
- `KotlinGreeting` — a `@Table` entity with mutable columns, defaults and an implicit no-arg
  constructor.
- `KotlinGreetingService` — a `@Service` whose `@Transactional` method needs no `open`: this module
  enables Kotlin's all-open compiler plugin for the framework's AOP annotations in
  `build.gradle.kts`. `AopDiagnostics` confirms the compiled class is open. Its `find` method uses a
  typed column (`KotlinGreeting::message`) instead of a column string.
- `KotlinModuleShapeTest` — runs the checks with `@CheckKotlinModule` and
  `KotlinShapeAssertions.assertModuleValid`.

The module also applies the KSP processor directly (`ksp(project(":ultitools-kotlin-ksp"))`) with
`ultitools.allOpen=true`, so a broken shape fails this build before the tests run. The example uses
the manual Gradle configuration rather than the `com.ultikits.kotlin` plugin so the repository can
build without a published plugin; the plugin's functional tests are the plugin reference.

## Build

From the repository root:

```bash
./gradlew :examples:kotlin-module:build
```

The module JAR is not runnable on a server as-is: a real deployment must shade `ultitools-kotlin`
and `kotlin-stdlib` into it, as described in [`../../docs/PACKAGING.md`](../../docs/PACKAGING.md).
The all-open configuration is the same recipe documented in
[`../../docs/USAGE.md`](../../docs/USAGE.md#build-setup-all-open).
