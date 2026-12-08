# Runtime integration design

Status: waiting for the framework interface. Nothing in this file is compiled yet.

The maintainer's direction on
[UltiTools-Reborn#1270](https://github.com/UltiKits/UltiTools-Reborn/issues/1270) is that the core
opens exactly one extension point, written by the maintainer side and planned for UltiTools-API
7.5.0:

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

## Planned implementation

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

`KotlinInstantiation` already exists and is tested (5 tests) in `com.ultikits.ultitools.kotlin.runtime`, so the
adapter has no logic of its own: it only names the interface the framework will publish.

The provider file will be
`src/main/resources/META-INF/services/com.ultikits.ultitools.context.BeanInstantiationExtension`
containing `com.ultikits.ultitools.kotlin.UltiToolsKotlinExtension`.

`isDefaultArgumentBridge` checks the parameter types for `kotlin.jvm.internal.DefaultConstructorMarker`
in addition to `Constructor.isSynthetic()`, because `instantiatedType` may be an AOP-generated
subclass whose copied constructor no longer carries the synthetic flag.

## What this covers, and what it does not

- Covered: a container bean written as a Kotlin `object` (the container uses `INSTANCE`), and a
  Kotlin class whose primary constructor has default arguments (the bridge constructor is removed
  from the candidates, so the real one is selected).
- Not covered: a module main class, `@ConfigEntity`, `@Configuration` or `@ContextEntry` written as
  an `object`. Those are instantiated outside the bean container and are documented limitations;
  the compile-time checks can flag them in a test.
- Not covered: `@Autowired` constructor/method injection. That is a framework issue independent of
  Kotlin and is tracked separately in the core.

## Follow-up

When the interface lands:

1. Add the interface as a compile dependency (already the case through `UltiTools-API`).
2. Add the class and the provider file above.
3. Add a Java test in the framework's extension-point test set if the maintainer asks for one;
   the Kotlin test lives here.
4. Publish the first version against the framework release that contains the interface.
