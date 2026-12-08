# Design

## Why this repository exists

UltiTools-API is a Java framework and stays Kotlin-free. Kotlin support is this separate library,
the way `jackson-module-kotlin` sits beside Jackson. The dependency direction is one-way:
`ultitools-kotlin` depends on the published UltiTools-API; the framework's build, CI, release and
documentation do not reference this repository. Its release cadence is independent.

The maintainer's direction is recorded in
[UltiTools-Reborn#1270](https://github.com/UltiKits/UltiTools-Reborn/issues/1270).

## Layers

### 1. Runtime integration

The core opens one extension point, `BeanInstantiationExtension` (`@since 7.5.0`), discovered per
module/plugin class loader through `ServiceLoader`. It is consulted only where the IoC container
instantiates a bean. `runtime/KotlinInstantiation.kt` holds the two decisions and
`runtime/UltiToolsKotlinExtension.kt` is the public provider the framework loads:

- `existingInstance` returns a Kotlin `object`'s `INSTANCE` so the container uses the declaration;
- `constructorCandidates` filters the default-argument bridge constructor Kotlin emits, so the real
  constructor is selected.

The core's constructor-selection rules do not change. The provider is declared in
`META-INF/services/com.ultikits.ultitools.context.BeanInstantiationExtension`; see
[`RUNTIME.md`](RUNTIME.md) for the implementation and packaging rules.

### 2. Shape checks and diagnostics

Everything that does not need the container hook lives here as a library API:

- `KotlinMetadata` — Kotlin declarations, `object` instances, bridge constructors, `suspend`
  methods, final fields and delegate backing fields.
- `EntityShapeChecks` — a Kotlin `@Table` entity must use mutable `var` columns and have a usable
  no-arg constructor. This turns silent write loss into a finding.
- `ConfigShapeChecks` — a `@ConfigEntry` must be a plain `var`; final fields and delegated backing
  fields are reported. Only configuration classes are inspected, so a service that uses `by lazy`
  is not a false finding.
- `AopDiagnostics` — explains Kotlin's final-by-default rule and refuses `suspend` advice in Kotlin
  wording.
- `SuspendCallbackChecks` — reports a `suspend` method the framework invokes reflectively (a command
  body, scheduled task, lifecycle callback or autowire method), which cannot receive a continuation.
- `ObjectUsageChecks` — reports `object` module main classes, `@ConfigEntity` and `@Configuration`,
  which are constructed outside the bean container and stay unsupported; component objects are
  accepted.
- `KotlinShapeAssertions` — one aggregate entry point for a module's test suite or build step.

The checks return `KotlinCheckFinding` values. A caller decides the consequence: fail a build, fail a
test, log a warning at module startup. `requireValid` produces one exception that names every finding.

`ultitools-kotlin-ksp` is the compile-time counterpart. It scans source declarations with KSP and
emits compiler errors for the same shapes, so a Gradle module fails before a test exists. KSP sees
the source before all-open rewrites finality, so the Gradle plugin passes `ultitools.allOpen=true`;
the processor then skips the final-class/final-method checks. Maven consumers keep the runtime
checks and the JUnit bridge: KSP has no supported Maven route.

### 3. Coroutine bridges and the module scope

`coroutines/Coroutines.kt` keeps the framework's thread ownership explicit:

- `TaskContext.asCoroutineDispatcher()` and `TaskContext.asCoroutineScope()` run coroutines on the
  module's own task context. The scope is not cancelled by the framework; a module cancels it on unload.
- `DataOperator.transactionAsync(action)` runs the blocking transaction body on `Dispatchers.IO` and
  suspends the caller. The body is intentionally non-suspendable: a framework transaction owns a
  thread-bound connection or table locks for its whole block, so suspending inside it would release
  the thread while the transaction is still open. Offload the blocking work, not the transaction owner.

`coroutines/ModuleCoroutineScope.kt` binds a scope to one task context and to its owner's lifetime;
`KotlinModule` gives a module one and cancels it on `onUnregister`. `close()` cancels the scope's
job only: the dispatcher wraps the framework-owned executor, so the framework retires that executor
with the module. `reloadSelf` does not cancel the scope, matching how a scheduled task survives a
reload; a module that needs different rules overrides `onReload`.

### 4. Kotlin-first authoring helpers

`ext/` is a thin, optional Kotlin layer over the framework's author-facing Java API. It exists
because several framework shapes are correct but verbose or stringly typed in Kotlin:

- `ext/DataExtensions.kt` resolves a `KProperty1` reference to the field's `@Column` name, so a
  renamed property cannot leave a stale column string. It uses `KProperty.name` plus
  `java.lang.reflect.Field`; the library deliberately does not depend on `kotlin-reflect`, which
  would add several megabytes to every module that shades the library. The same constraint is why
  Java synthetic properties (the inherited `id`) cannot be referenced and fall back to the framework's
  string API.
- `ext/PluginExtensions.kt` adds reified `config<T>()`/`dataOperator<T>()` and container-backed
  `scheduler`/`messages` accessors; a missing service becomes one exception naming the module.
- `ext/EventExtensions.kt` subscribes with a lambda and a reified event type.
- `ext/SchedulingExtensions.kt` adds the coroutine calls the task context does not name itself:
  `supplyAwait`, `runAwait`, `TaskHandle.await`, `delayTicks`, a ticker flow and `n.ticks`.
- `ext/TextExtensions.kt` turns `name to value` pairs into the framework's named `Arg`s.
- `ext/GuiExtensions.kt`, `ext/ItemExtensions.kt` and `ext/CommandExtensions.kt` wrap the declarative
  GUI builders, `ItemSpec` and the command context. The wrappers keep the framework builder as the
  receiver, so every option stays reachable; the DSL adds only the Kotlin-specific spelling
  (`action { }` for the ambiguous `onClick`, typed parameters and replies). Paper/Adventure/
  Brigadier types are compileOnly, like the rest of the framework API.
- `KotlinModule` is the opt-in lifecycle base class; a module that prefers the plain
  `UltiToolsPlugin` can build a `ModuleCoroutineScope` explicitly.

The helpers change no framework behaviour and add no dependency. A module that does not shade them
keeps using the Java API unchanged.

### 5. Gradle tooling

The build moved from Maven to Gradle because the Kotlin ecosystem's tooling lives there. The
`:ultitools-kotlin-gradle-plugin` project publishes `com.ultikits.kotlin`, which applies Kotlin JVM,
all-open, the framework/Paper compileOnly dependencies, the library dependency and (optionally) KSP.
It pins Kotlin 2.5.0 through its own classpath; a project that needs another Kotlin version uses the
manual recipe instead. `:ultitools-kotlin-ksp` publishes the processor that the plugin wires in.

The plugin is opt-in sugar, not a framework contract: a module can apply Kotlin itself, configure
all-open manually and add the library/KSP dependencies directly, which is what the example module
does. The plugin's functional tests are its reference.

## Build-time interoperability (all-open)

The framework's AOP is inheritance-based, so Kotlin's final-by-default rule blocks
`@Transactional`/`@ExceptionCatch` advice unless the class or method is open. The library does not
ship a compiler plugin: that would be a second artifact every consumer must configure. Instead the
documented Gradle/Maven recipe enables Kotlin's own all-open plugin and lists the framework's AOP
annotations as markers (see `docs/USAGE.md`, "Build setup: all-open"), and the Gradle plugin applies
that recipe automatically. all-open changes only the compiled bytecode; `AopDiagnostics` confirms the
result by reading the class, so the check and the build recipe agree without runtime support.

## Row map from #1270

| Row | Where it lives here |
|---|---|
| K-01 (bridge constructors) | `KotlinInstantiation.constructorCandidates`, exposed by the runtime `UltiToolsKotlinExtension` provider |
| K-02 (object container beans) | `KotlinInstantiation.existingInstance`, exposed by the runtime `UltiToolsKotlinExtension`; other `object` uses are reported by `ObjectUsageChecks` at build/test time |
| K-04 (AOP diagnostics, suspend) | `AopDiagnostics`; the KSP processor applies the same rules at compile time |
| K-05 (Kotlin detection) | `KotlinMetadata` |
| K-06 (entity shapes) | `EntityShapeChecks`; the KSP processor applies the same rules at compile time |
| K-08 (config `val`/delegate) | `ConfigShapeChecks`; the KSP processor applies the same rules at compile time |
| K-09 (coroutine helpers) | `coroutines/Coroutines.kt` |
| K-10 (runtime packaging) | decided in [`PACKAGING.md`](PACKAGING.md): each consumer bundles the library and `kotlin-stdlib`; the framework stays Kotlin-free |
| K-11 (fixture matrix) | this repository's Kotlin tests; the framework's CI does not compile Kotlin |
| K-03, K-07 | core Framework decisions, not this repository |

The Kotlin-first helper layer is not one of #1270's rows: it is additive authoring sugar, not a
runtime contract. all-open is the build-time half of K-04 (AOP diagnostics): the diagnostics explain
the finding, the compiler plugin removes the need for the `open` keyword.

## Non-goals

- No core change is requested by this library. If the extension point is insufficient, the gap is
  raised in #1270 before the interface is finalised.
- A module main class, `@ConfigEntity`, `@Configuration` or `@ContextEntry` written as an `object`
  is outside the extension point. The limitation is documented, and a project can catch it with the
  checks.
- `@Autowired` constructor/method injection is a framework issue, independent of Kotlin.
- A parallel GUI, item or command framework. The `ext/GuiExtensions.kt`, `ext/ItemExtensions.kt` and
  `ext/CommandExtensions.kt` layer wraps the existing builders and command context; it does not
  replace or fork the framework's declarative model.
- Compile-time enforcement for Maven consumers. The KSP processor is Gradle-only, so a Maven module
  keeps using the reflection checks and the JUnit bridge. A Kotlin compiler plugin is not shipped:
  it would be a second artifact with its own version matrix for every consumer.
- `suspend` support for framework-invoked callbacks (commands, schedules, lifecycle, autowire).
  The framework invokes those methods reflectively and supplies no `Continuation`; the library
  reports the shape instead of promising a bridge it cannot keep.

## Compatibility

`ultitools-kotlin` versions target the framework line named in the README matrix. The library
depends on the published framework artifact; it does not build against a framework checkout.
