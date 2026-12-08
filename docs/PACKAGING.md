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

A module using Maven shades the library and the standard library into the module JAR:

```xml
<dependency>
    <groupId>com.ultikits</groupId>
    <artifactId>ultitools-kotlin</artifactId>
    <version>0.1.0-SNAPSHOT</version>
</dependency>
```

`kotlin-stdlib` arrives transitively; include it in the shaded artifact along with
`ultitools-kotlin`. The framework API remains `provided`, exactly as before.

An external plugin may instead declare the runtime in Paper's `libraries:` and shade only the
library, but then that plugin owns the Kotlin version for its own loader.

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
