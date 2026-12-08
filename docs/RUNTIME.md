# Runtime integration

Status: implemented against UltiTools-API 7.5.0 and shipped in `0.2.0`. The adapter is in
`com.ultikits.ultitools.kotlin.runtime` and is loaded through `ServiceLoader`; a module needs
UltiTools-API 7.5.0 or newer to use it.

The maintainer's direction on
[UltiTools-Reborn#1270](https://github.com/UltiKits/UltiTools-Reborn/issues/1270) was that the core
opens exactly one extension point:

```java
public interface BeanInstantiationExtension {
    /** An existing instance to use directly (e.g. a Kotlin object's INSTANCE); null = not handled. */
    default @Nullable Object existingInstance(Class<?> declaredType) { return null; }

    /** Filter the constructors the container is about to consider; must return a subset of the input. */
    default List<Constructor<?>> constructorCandidates(Class<?> declaredType, Class<?> instantiatedType,
                                                       List<Constructor<?>> candidates) { return candidates; }
}
```

The framework discovers implementations through `ServiceLoader` using each module's or external
plugin's own class loader, so only a module that bundles `ultitools-kotlin` gets the Kotlin
behaviour. The extension is consulted only where the IoC container instantiates a bean; the core's
constructor-selection rules do not change.

## Implementation

[`UltiToolsKotlinExtension.kt`](../src/main/kotlin/com/ultikits/ultitools/kotlin/runtime/UltiToolsKotlinExtension.kt)
is a public class with a public no-argument constructor:

```kotlin
package com.ultikits.ultitools.kotlin.runtime

import com.ultikits.ultitools.context.BeanInstantiationExtension
import java.lang.reflect.Constructor

class UltiToolsKotlinExtension : BeanInstantiationExtension {

    override fun existingInstance(declaredType: Class<*>): Any? =
        KotlinInstantiation.existingInstance(declaredType)

    override fun constructorCandidates(
        declaredType: Class<*>,
        instantiatedType: Class<*>,
        candidates: List<Constructor<*>>,
    ): List<Constructor<*>> =
        KotlinInstantiation.constructorCandidates(declaredType, instantiatedType, candidates)
}
```

The decisions live in [`KotlinInstantiation.kt`](../src/main/kotlin/com/ultikits/ultitools/kotlin/runtime/KotlinInstantiation.kt)
so they stay testable without a framework container. The service descriptor is:

```text
META-INF/services/com.ultikits.ultitools.context.BeanInstantiationExtension
com.ultikits.ultitools.kotlin.runtime.UltiToolsKotlinExtension
```

`isDefaultArgumentBridge` checks the parameter types for `kotlin.jvm.internal.DefaultConstructorMarker`
in addition to `Constructor.isSynthetic()`, because `instantiatedType` may be an AOP-generated
subclass whose copied constructor no longer carries the synthetic flag.

## Behaviour

- Existing instance: a Kotlin `object` is served through its `INSTANCE`; every other type returns
  `null`, so the container falls back to its normal selection. The framework uses that instance
  as-is and does **not** create an AOP subclass for it, so `@Transactional` / `@ExceptionCatch`
  advice on an object bean is not proxied; use a class bean when advice is needed.
- Constructor candidates: the default-argument bridge is removed from the candidates and the input
  order is preserved. The filter never adds a constructor and never changes the framework's
  no-arg-first/most-parameters selection.
- Empty input stays empty. For a normal Kotlin class with a default-argument primary constructor the
  filter still leaves the real no-arg and full constructors, so the contract's non-empty subset holds.
- Exceptions from either callback propagate to the framework, which fails that bean's creation with
  the extension and bean identified.

## Packaging

The library JAR contains the descriptor, so a module normally gets the provider automatically when
it shades the library. The framework reads the descriptor from the **module's own JAR or compiled
class directory**, not from an arbitrary dependency JAR, so a module that leaves `ultitools-kotlin`
as a separate classpath JAR must copy the descriptor into its own resources (or shade the library).
Shading must preserve service files: enable the Maven Shade `ServicesResourceTransformer`, the Gradle
Shadow `mergeServiceFiles()`, or an equivalent setting. A descriptor overwritten by another
dependency's service file silently disables Kotlin object/default argument support while leaving the
rest of the library working.

The provider is loaded from the module's own JAR or compiled class directory; it is not a global
framework service and does not affect other modules.

## Verification

`UltiToolsKotlinExtensionTest` covers both callbacks and loads the provider with
`ServiceLoader.load(BeanInstantiationExtension::class.java)`, so a missing or broken service
descriptor fails the test suite. `KotlinInstantiationTest` covers the object and bridge decisions.

## What this covers, and what it does not

- Covered: a container bean written as a Kotlin `object` (the container uses `INSTANCE`), and a
  Kotlin class whose primary constructor has default arguments (the bridge is filtered so the real
  constructor is selected).
- Not covered: a module main class, `@ConfigEntity`, `@Configuration` or `@ContextEntry` written as
  an `object`. Those are instantiated outside the bean container and are documented limitations;
  the checks flag them in a test or at KSP time.
- Not covered: `@Autowired` constructor/method injection. That is a framework issue independent of
  Kotlin and is tracked separately in the core.

## Version rule

The interface is `@since 7.5.0`. `0.2.x` therefore requires UltiTools-API **7.5.0+**; `0.1.x` keeps
the checks and coroutine bridges for 7.4.0 but has no runtime adapter. The compile target remains
`7.5.0-SNAPSHOT` until 7.5.0 is released.
