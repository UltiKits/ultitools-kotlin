# Changelog

## Unreleased

### Changed

- Development version is `0.1.1-SNAPSHOT` after the `0.1.0` JitPack tag.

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

- `BeanInstantiationExtension` runtime integration, blocked on the framework interface
  ([#1](https://github.com/UltiKits/ultitools-kotlin/issues/1)).
- Publishing coordinates and the first release.
