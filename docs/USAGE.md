# Usage

## Shape checks

The checks are plain functions; nothing has to be registered or started.

```kotlin
import com.ultikits.ultitools.kotlin.checks.EntityShapeChecks
import com.ultikits.ultitools.kotlin.checks.KotlinShapeAssertions
import com.ultikits.ultitools.kotlin.checks.ObjectUsageChecks

// One narrow check:
val entityFindings = EntityShapeChecks.check(MyEntity::class.java)

// One call for a module's own test suite, covering entities, configuration classes,
// object uses and AOP declarations:
KotlinShapeAssertions.assertValid(
    MyEntity::class.java,
    MyOtherEntity::class.java,
    MyConfig::class.java,
    MyTransactionalService::class.java,
)

// Inspect a module main class, including the @ContextEntry target it names:
val moduleFindings = ObjectUsageChecks.checkModule(MyModule::class.java)

// Or assert on the module, including that @ContextEntry target:
KotlinShapeAssertions.assertModuleValid(MyModule::class.java)
```

`KotlinShapeAssertions.assertValid` throws one `AssertionError` naming every finding; use
`KotlinShapeAssertions.findings(...)` when a caller wants to log or report findings itself.
A production module can call `EntityShapeChecks.requireValid(...)` from its own startup hook if it
prefers a hard refusal over a test failure.

With JUnit 5, the annotation registers its own extension:

```kotlin
@CheckKotlinShapes(MyEntity::class, MyConfig::class, MyService::class)
class ModuleShapeTest {
    @Test
    fun moduleIsValid() {
        KotlinShapeAssertions.assertModuleValid(MyModule::class.java)
    }
}
```

Findings are data:

```kotlin
data class KotlinCheckFinding(
    val kind: Kind,
    val location: String,
    val message: String,
    val remedy: String,
)
```

## Coroutine bridges

```kotlin
import com.ultikits.ultitools.kotlin.coroutines.asCoroutineScope
import com.ultikits.ultitools.kotlin.coroutines.transactionAsync
import kotlinx.coroutines.launch

// Run coroutines on the module's own task context.
val scope = scheduler.global().asCoroutineScope()
scope.launch {
    val count = operator.transactionAsync {
        // Blocking body: the transaction owns a connection or table locks for this whole block.
        operator.getAll().size
    }
    // The caller resumes here after the transaction committed.
}
```

`transactionAsync` runs the body on `Dispatchers.IO` and suspends the caller. The body is
deliberately **not** suspendable: a framework transaction holds a thread-bound connection or a set
of table locks for its whole block, and suspending inside it would release the thread while the
transaction is still open.

`asCoroutineScope()` is not cancelled by the framework. Cancel it in the module's unload path
(`scope.cancel()`) so no coroutine outlives the module's class loader.

## What is not supported yet

- A Kotlin `object` as a module main class, `@ConfigEntity`, `@Configuration` or `@ContextEntry`
  target. Only container beans are served through the framework's planned
  `BeanInstantiationExtension`; the checks report the other uses.
- Runtime instantiation of Kotlin container beans and default-argument constructors, until the
  extension interface is released. The checks and coroutine bridges work today.
- `@Autowired` constructor or method injection. That is a framework issue, independent of Kotlin.
