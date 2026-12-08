# UltiTools Kotlin

[![JitPack](https://jitpack.io/v/UltiKits/ultitools-kotlin.svg)](https://jitpack.io/#UltiKits/ultitools-kotlin)

Kotlin support for [UltiTools-API](https://github.com/UltiKits/UltiTools-Reborn), maintained outside the
framework so the core stays Kotlin-free. The direction is recorded in
[UltiTools-Reborn#1270](https://github.com/UltiKits/UltiTools-Reborn/issues/1270).

## Status

`0.1.0` provides the checks, diagnostics, JUnit bridge and coroutine bridges. The runtime integration
is waiting for the framework's single extension point,
`BeanInstantiationExtension`, planned for UltiTools-API 7.5.0. Until that interface ships:

- the compile-time checks, diagnostics and coroutine bridges in this repository are usable as a library and in tests;
- the `BeanInstantiationExtension` implementation is documented in [`docs/RUNTIME.md`](docs/RUNTIME.md)
  and tracked in [#1](https://github.com/UltiKits/ultitools-kotlin/issues/1); it will be added once
  the interface is on the framework's main line;
- no runtime code changes are needed in UltiTools-API for the checks to work.

## What it provides

| Area | Entry point | Notes |
|---|---|---|
| Kotlin declaration detection | `KotlinMetadata` | `object` instances, default-argument bridge constructors, `suspend` methods, delegated and final fields |
| Entity shape checks | `EntityShapeChecks` | A Kotlin `@Table` entity needs mutable `var` columns, no delegated backing field and a usable no-arg constructor |
| Config shape checks | `ConfigShapeChecks` | Flags `@ConfigEntry` properties that compile to final fields or delegate backing fields |
| AOP diagnostics | `AopDiagnostics` | Explains Kotlin's final-by-default rule and refuses `suspend` advice with a readable finding |
| Object usage checks | `ObjectUsageChecks` | Reports `object` module main classes, `@ConfigEntity` and `@Configuration`, which the container extension cannot serve; component objects are accepted |
| Aggregate test check | `KotlinShapeAssertions` | One call runs every check over a set of classes and fails with all findings; `assertModuleValid` also inspects the `@ContextEntry` target |
| JUnit 5 bridge | `@CheckKotlinShapes` + `KotlinShapeExtension` | Declarative shape verification for a test class; JUnit API is a provided dependency |
| Coroutine bridges | `coroutines/Coroutines.kt` | `TaskContext` as a dispatcher or scope; `transactionAsync` runs a blocking transaction on `Dispatchers.IO` and suspends the caller |

The checks return structured findings; callers decide whether to fail a build, a module load or a test.
A `requireValid` helper throws one message naming every finding, for use in a plugin's own startup.

## Supported shapes

- Container beans written as Kotlin classes, including classes with default arguments, through the
  framework extension point once it exists.
- `object` declarations **as container beans only**: the extension point returns `INSTANCE`. A module main
  class, `@ConfigEntity`, `@Configuration` or `@ContextEntry` written as an `object` is not supported and
  is documented as a limitation.
- Kotlin `@Table` entities as normal classes with `var` properties, defaults for every property and a
  no-arg constructor. A `val` column, a delegated property or a primary-constructor-only entity is
  refused with a diagnostic instead of silently losing writes.

## Install

Releases are distributed through [JitPack](https://jitpack.io/#UltiKits/ultitools-kotlin) while the
runtime interface is being finished:

```xml
<repositories>
    <repository>
        <id>jitpack.io</id>
        <url>https://jitpack.io</url>
    </repository>
</repositories>

<dependency>
    <groupId>com.github.UltiKits</groupId>
    <artifactId>ultitools-kotlin</artifactId>
    <version>0.1.0</version>
</dependency>
```

A git tag is a version. Once the extension point is final and the library reaches 1.0, the maintainer
publishes it under the organization coordinate `com.ultikits:ultitools-kotlin` on Maven Central.

## Compatibility

| ultitools-kotlin | Minimum UltiTools-API | Kotlin | Runtime extension |
|---|---|---|---|
| 0.1.x (checks, coroutine bridges) | 7.4.0+ | 2.5 | not required |
| 0.1.x (runtime extension) | 7.5.0+ with `BeanInstantiationExtension` | 2.5 | pending |

The full matrix and the framework surface used are in [`COMPATIBILITY.md`](COMPATIBILITY.md).
Usage examples are in [`docs/USAGE.md`](docs/USAGE.md); changes are listed in
[`CHANGELOG.md`](CHANGELOG.md); the release checklist is in [`RELEASING.md`](RELEASING.md).

## Example

[`examples/kotlin-module`](examples/kotlin-module) is a minimal UltiTools module written in Kotlin
that passes the checks and shows the supported entity, configuration, main-class and AOP shapes.

## Development

Requires JDK 25 and Maven 3.9+. Kotlin 2.5.0 is pinned in `pom.xml`.

```bash
mvn -B verify
```

## Limitations

- The framework core does not know Kotlin. There is no core `KotlinDetector`, no Kotlin-specific error
  code and no Kotlin-specific AOP diagnostics; everything Kotlin-specific lives here.
- `@Autowired` constructor/method injection is a framework issue tracked separately, not a Kotlin feature
  of this library.
- Kotlin runtime packaging is a decision for this library: it is not shaded into UltiTools-API.
  Each consumer bundles the library and `kotlin-stdlib`; see [`docs/PACKAGING.md`](docs/PACKAGING.md)
  for the decision and the "do not relocate `kotlin.*`" rule.

## License

MIT, matching the framework. See [`LICENSE`](LICENSE).
