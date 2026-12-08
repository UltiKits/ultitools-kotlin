# Runtime packaging decision (K-10)

Status: decided for 0.1.x. Reopen if the framework or Paper starts providing a shared Kotlin
runtime, or if the maintainers choose a different distribution model.

## Decision

Each consumer bundles `ultitools-kotlin` and the Kotlin standard library it needs. The framework
does not depend on, shade or provide Kotlin, and the library does not shade `kotlin-stdlib` into
its own JAR.

## Options considered

1. **The framework shades Kotlin.** Rejected. The core stays Kotlin-free (the maintainer's direction
   in UltiTools-Reborn#1270), one Kotlin version would be imposed on every module, and a framework
   upgrade would silently change every module's Kotlin runtime.
2. **One shared Kotlin runtime for all modules.** Not the default. UltiTools module class loaders are
   isolated per module, so two modules may legitimately need different Kotlin versions; a shared
   runtime turns that into a class-loader conflict with no safe resolution. Paper's `libraries:`
   mechanism can provide a shared jar for an *external* plugin, but it has the same version-coupling
   problem and is not a framework-wide policy.
3. **Each consumer bundles what it uses.** Chosen. A module is already a self-contained JAR with its
   own class loader; adding the Kotlin runtime and this library to it keeps the dependency direction
   one-way and the versions per module.

## What a module author does

A module using the Gradle plugin gets the library as an `implementation` dependency:

```kotlin
plugins {
    id("com.ultikits.kotlin") version "0.2.0"
}
```

The plugin adds `ultitools-kotlin` and its coroutine dependency; `kotlin-stdlib` arrives
transitively. Shade the library and the standard library into the module JAR. The framework API
(UltiTools-API and Paper) stays `compileOnly`, exactly as before.

A module that does not use the plugin adds the dependency directly:

```kotlin
implementation("com.github.UltiKits.ultitools-kotlin:ultitools-kotlin:0.2.0")
```

An external plugin may instead declare the runtime in Paper's `libraries:` and shade only the
library, but then that plugin owns the Kotlin version for its own loader.

## Helper layer and all-open

The Kotlin-first helpers and the DSL (`ext/`, `KotlinModule`, `ModuleCoroutineScope`) ship inside
the same JAR and add no dependency: they use `kotlin-stdlib`, the existing coroutine dependency,
Paper's compileOnly API and JDK reflection. They deliberately avoid `kotlin-reflect`, which would add
several megabytes to every module that shades the library, so a consumer shades the same artifacts
as before.

The Gradle plugin and the KSP processor are **build-time tools**. They are not shaded into the
module: the plugin runs in Gradle's plugin classpath, and the processor runs in KSP's. all-open is a
compiler plugin applied by the build (`docs/USAGE.md`, "Build setup: all-open" or the Gradle plugin);
it changes the compiled bytecode only and adds nothing to the shaded runtime.

The library also registers `com.ultikits.ultitools.kotlin.runtime.UltiToolsKotlinExtension` in
`META-INF/services/com.ultikits.ultitools.context.BeanInstantiationExtension`, which is how the
framework finds the runtime adapter. The descriptor must be in the **module's own JAR or compiled
class directory**, because the framework reads that code source rather than an arbitrary classpath
JAR; shading the library puts it there. A shade configuration must preserve that file: enable Maven
Shade's `ServicesResourceTransformer` or Gradle Shadow's `mergeServiceFiles()`. If the descriptor is
overwritten, Kotlin `object` beans and default-argument constructors silently fall back to the
container's Java rules while the rest of the library keeps working; the runtime adapter test catches
a missing descriptor only in this repository's own build.

## Do not relocate `kotlin.*`

Kotlin metadata, reflection and the compiler's own checks assume the `kotlin` package names. A
relocated standard library breaks `object` detection, default-argument bridges and suspend
continuation plumbing in ways that surface far from the relocation. If artifact size matters,
reduce what is shaded, not the package names.

## Consequences

- Every Kotlin module carries its own Kotlin runtime; this is the price of class-loader isolation.
- The framework never pays for Kotlin, and a framework release never changes a module's Kotlin
  version.
- The library's compatibility matrix lives in `COMPATIBILITY.md`; a module pins the library version
  it was built against.
