# Compatibility

## Matrix

| ultitools-kotlin | UltiTools-API | Kotlin | Java | Notes |
|---|---|---|---|---|
| 0.1.x checks and coroutine bridges | 7.4.0+ | 2.5 | 25 | CI runs the suite against both 7.4.0 and 7.5.0-SNAPSHOT |
| 0.1.x runtime extension | 7.5.0+ with `BeanInstantiationExtension` | 2.5 | 25 | Pending the framework interface (issue #1) |

The compile-target snapshot is `7.5.0-SNAPSHOT`; the `-Pframework-7.4.0` profile runs the same suite against the released 7.4.0 artifact.

## Distribution

`0.1.x` tags are published through JitPack as `com.github.UltiKits:ultitools-kotlin:<tag>`. The
organization coordinate `com.ultikits:ultitools-kotlin` on Maven Central is reserved for the point
where the runtime interface is final. The extension implementation will be released
against the framework version that contains `BeanInstantiationExtension`; the README matrix is
updated when that version is known.

## What the versions mean

- The library follows the framework line it targets, not the framework's release cadence.
- `0.x` makes no API-stability promise. The public surface is expected to settle with the first
  runtime release.
- A framework release does not wait for this library, and this library does not block a framework
  release.

## Kotlin

The library is compiled with Kotlin 2.5.0 and publishes Kotlin metadata from that compiler. A
consumer compiling against it needs a Kotlin compiler that can read that metadata (2.5 or newer).
The `kotlin-stdlib` dependency is normal Maven scope and is not shaded.

## Java and Paper

The framework requires Java 25 and Paper 26.3. The checks only use JDK reflection and framework
annotations; the coroutine bridges use the framework's scheduling and data interfaces. `paper-api`
is a test-scope dependency for the checks' tests, not a runtime dependency of the library.

## Framework API surface used

Only types the framework publishes as author-facing API are referenced:

- `com.ultikits.ultitools.annotations.*` (`Table`, `Column`, `ConfigEntry`, `ConfigEntity`,
  `Configuration`, `ContextEntry`, `Transactional`, `ExceptionCatch`)
- `com.ultikits.ultitools.abstracts.UltiToolsPlugin` (type check only); `abstracts.data.BaseDataEntity`
  appears in test fixtures, not in the library's production code
- `com.ultikits.ultitools.scheduling.TaskContext`
- `com.ultikits.ultitools.interfaces.DataOperator`

No framework-internal class is imported.
