# Changelog

## Unreleased — 0.2.0

### Added

- `ext/DataExtensions.kt`: typed columns from Kotlin property references (`MyEntity::message`),
  `eq`/`gt`/`lt`/`contains`/`startsWith`/`endsWith` conditions, typed `Query.where`/`and`/`orderBy`/
  `orderByDesc`, `firstOrNull`, `operator[id]`, a `query {}` block and `withIo`.
- `ext/PluginExtensions.kt`: reified `config<T>()` and `dataOperator<T>()`, plus `scheduler`,
  `messages` and `eventBus` accessors for a module.
- `ext/EventExtensions.kt`: reified `EventBus.subscribe<MyEvent> { ... }`.
- `ext/SchedulingExtensions.kt`: `supplyAwait`, `runAwait`, `TaskHandle.await`, `delayTicks`, a
  ticker flow and `n.ticks`.
- `ext/TextExtensions.kt`: `messages.text("key", "name" to value)` argument pairs.
- `coroutines/ModuleCoroutineScope.kt` and `KotlinModule`: a module-lifetime coroutine scope,
  cancelled on unload, with a logger-backed exception handler and an async dispatcher.
- `runtime/UltiToolsKotlinExtension`: the `BeanInstantiationExtension` provider for Kotlin `object`
  beans and default-argument constructors, registered through `META-INF/services` and discovered by
  the framework's module-scoped `ServiceLoader`.
- `SuspendCallbackChecks`: reports `suspend` methods the framework invokes reflectively
  (`@CmdMapping`, `@Scheduled`, `@PostConstruct`, `@PreDestroy`, `@Autowired`), with the
  `SUSPEND_CALLBACK` finding kind.
- Kotlin-first `KClass` overloads for every check entry point and for `KotlinShapeAssertions`.
- `@CheckKotlinModule` and `KotlinModuleShapeExtension`: one annotation that checks a module main
  class, its `@ContextEntry` target and the listed classes.
- `ext/GuiExtensions.kt`, `ext/ItemExtensions.kt` and `ext/CommandExtensions.kt`: typed widget and
  `ItemSpec` builders, `action { }` for the overloaded click handler, typed command parameters,
  sender replies and a `brigadierCommand` factory.
- `ultitools-kotlin-gradle-plugin`: the `com.ultikits.kotlin` plugin applies Kotlin JVM, all-open,
  framework/Paper dependencies, the library and optional KSP in one application.
- `ultitools-kotlin-ksp`: a KSP processor that runs the shape rules at compile time, with
  `ultitools.allOpen` and per-check options.
- The Gradle build: wrapper 9.8.1, version catalog, three published modules, Dokka Javadoc JAR,
  `buildAll` and `publishAllToMavenLocal`; the Maven build files are removed.
- The all-open recipe for both Gradle and Maven in `docs/USAGE.md`; the example module builds with
  all-open and needs no `open` keyword for its AOP service.

### Changed

- `KotlinShapeAssertions.assertValid(...)` inspects a module's `@ContextEntry` target when a passed
  class is an `UltiToolsPlugin`.
- `ConfigShapeChecks` now inspects only configuration classes (a `@ConfigEntity` or an
  `AbstractConfigEntity` subclass); a service that uses a delegated property is no longer reported.
- `AopDiagnostics` points its remedy at the all-open build recipe.
- `paper-api` is a `compileOnly` dependency because the GUI/item/command DSL names Paper,
  Adventure and Brigadier types; it remains a test dependency and is still not shaded.
- The project builds with Gradle; the Maven `pom.xml`, wrapper and release profile are gone.
- The minimum UltiTools-API version is now 7.5.0, because the runtime adapter names
  `BeanInstantiationExtension` (`@since 7.5.0`). 0.1.x remains the 7.4.0 line without the adapter.
- Development version is `0.2.0-SNAPSHOT` after the `0.1.0` JitPack tag.

### Fixed

- Two coroutine tests returned AssertJ values from expression-bodied `@Test` methods and were
  silently skipped by JUnit 6; they now run under Gradle as well.

### Pending

- `@Autowired` constructor/method injection remains a framework issue; it is not part of the
  `BeanInstantiationExtension` adapter.

## 0.1.0 — 2026-12-08

### Added

- `KotlinMetadata`: `object` detection and `INSTANCE`, default-argument bridge constructors,
  `suspend` methods, final fields and delegated backing fields.
- `EntityShapeChecks`: a Kotlin `@Table` entity must use mutable columns and have a usable no-arg
  constructor; unsupported shapes are reported instead of losing writes silently.
- `ConfigShapeChecks`: a `@ConfigEntry` must be a plain `var`; final fields and delegated backing
  fields are reported.
- `AopDiagnostics`: Kotlin remedies (`open class`, `open fun`, `all-open`) and `suspend` refusal.
- `ObjectUsageChecks`: `object` module main classes, `@ConfigEntity`, `@Configuration` and
  `@ContextEntry` targets are reported; a `@Component`/`@Service` object is accepted.
- `KotlinShapeAssertions`: one aggregate check for a module's test suite or build step.
- `coroutines/Coroutines.kt`: `TaskContext` as dispatcher/scope and `DataOperator.transactionAsync`.

### Distribution

- JitPack: `com.github.UltiKits:ultitools-kotlin:0.1.0` (a git tag is a version).
- Maven Central under `com.ultikits:ultitools-kotlin` follows once the runtime interface is final.

### Pending

- `@Autowired` constructor/method injection remains a framework issue; it is not part of the
  `BeanInstantiationExtension` adapter.
- Publishing coordinates and the first release.
