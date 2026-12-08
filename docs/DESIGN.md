# Design

## Why this repository exists

UltiTools-API is a Java framework and stays Kotlin-free. Kotlin support is this separate library,
the way `jackson-module-kotlin` sits beside Jackson. The dependency direction is one-way:
`ultitools-kotlin` depends on the published UltiTools-API; the framework's build, CI, release and
documentation do not reference this repository. Its release cadence is independent.

The maintainer's direction is recorded in
[UltiTools-Reborn#1270](https://github.com/UltiKits/UltiTools-Reborn/issues/1270).

## Layers

### 1. Runtime integration (waiting for the framework)

The core opens one extension point, `BeanInstantiationExtension` (planned for 7.5.0), discovered per
module/plugin class loader through `ServiceLoader`. It is consulted only where the IoC container
instantiates a bean. The two decisions already exist, tested, as `runtime/KotlinInstantiation.kt`;
the adapter only implements the interface and delegates:

- `existingInstance` returns a Kotlin `object`'s `INSTANCE` so the container uses the declaration;
- `constructorCandidates` filters the default-argument bridge constructor Kotlin emits, so the real
  constructor is selected.

The core's constructor-selection rules do not change. See [`RUNTIME.md`](RUNTIME.md) for the planned
implementation and the exact provider file.

### 2. Compile-time checks and diagnostics

Everything that does not need the container hook lives here as a library API:

- `KotlinMetadata` — Kotlin declarations, `object` instances, bridge constructors, `suspend`
  methods, final fields and delegate backing fields.
- `EntityShapeChecks` — a Kotlin `@Table` entity must use mutable `var` columns and have a usable
  no-arg constructor. This turns silent write loss into a finding.
- `ConfigShapeChecks` — a `@ConfigEntry` must be a plain `var`; final fields and delegated backing
  fields are reported.
- `AopDiagnostics` — explains Kotlin's final-by-default rule and refuses `suspend` advice in Kotlin
  wording.
- `ObjectUsageChecks` — reports `object` module main classes, `@ConfigEntity` and `@Configuration`,
  which are constructed outside the bean container and stay unsupported; component objects are
  accepted.
- `KotlinShapeAssertions` — one aggregate entry point for a module's test suite or build step.

The checks return `KotlinCheckFinding` values. A caller decides the consequence: fail a build, fail a
test, log a warning at module startup. `requireValid` produces one exception that names every finding.

### 3. Coroutine bridges

`coroutines/Coroutines.kt` keeps the framework's thread ownership explicit:

- `TaskContext.asCoroutineDispatcher()` and `TaskContext.asCoroutineScope()` run coroutines on the
  module's own task context. The scope is not cancelled by the framework; a module cancels it on unload.
- `DataOperator.transactionAsync(action)` runs the blocking transaction body on `Dispatchers.IO` and
  suspends the caller. The body is intentionally non-suspendable: a framework transaction owns a
  thread-bound connection or table locks for its whole block, so suspending inside it would release
  the thread while the transaction is still open. Offload the blocking work, not the transaction owner.

## Row map from #1270

| Row | Where it lives here |
|---|---|
| K-01 (bridge constructors) | `UltiToolsKotlinExtension.constructorCandidates` (runtime, pending) |
| K-02 (object container beans) | `UltiToolsKotlinExtension.existingInstance` (runtime, pending); other `object` uses are reported by `ObjectUsageChecks` at build/test time |
| K-04 (AOP diagnostics, suspend) | `AopDiagnostics` |
| K-05 (Kotlin detection) | `KotlinMetadata` |
| K-06 (entity shapes) | `EntityShapeChecks` |
| K-08 (config `val`/delegate) | `ConfigShapeChecks` |
| K-09 (coroutine helpers) | `coroutines/Coroutines.kt` |
| K-10 (runtime packaging) | decided in [`PACKAGING.md`](PACKAGING.md): each consumer bundles the library and `kotlin-stdlib`; the framework stays Kotlin-free |
| K-11 (fixture matrix) | this repository's Kotlin tests; the framework's CI does not compile Kotlin |
| K-03, K-07 | core Framework decisions, not this repository |

## Non-goals

- No core change is requested by this library. If the extension point is insufficient, the gap is
  raised in #1270 before the interface is finalised.
- A module main class, `@ConfigEntity`, `@Configuration` or `@ContextEntry` written as an `object`
  is outside the extension point. The limitation is documented, and a project can catch it with the
  checks.
- `@Autowired` constructor/method injection is a framework issue, independent of Kotlin.

## Compatibility

`ultitools-kotlin` versions target the framework line named in the README matrix. The library
depends on the published framework artifact; it does not build against a framework checkout.
