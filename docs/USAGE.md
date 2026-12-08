# Usage

## Gradle plugin

The `com.ultikits.kotlin` plugin is the one-line setup for a module:

```kotlin
plugins {
    id("com.ultikits.kotlin") version "0.2.0"
}

ultitoolsKotlin {
    frameworkVersion = "7.5.0-SNAPSHOT"
    paperVersion = "26.3.build.258-stable"
    shapeChecks = true
}
```

It applies Kotlin JVM and the all-open compiler plugin, opens the framework's AOP annotations
(`@Service`, `@Component`, `@Configuration`, `@Transactional`, `@ExceptionCatch`), adds
UltiTools-API and Paper as `compileOnly`, adds this library as `implementation`, and applies KSP
with the compile-time shape checks. The JVM target defaults to 25.

The plugin pins Kotlin 2.5.0 through its own classpath and rejects a `frameworkVersion` below 7.5.0
(the runtime adapter needs `BeanInstantiationExtension`). A project that needs another Kotlin
version should apply `kotlin("jvm")` itself, use the manual recipe below and add the library/KSP
dependencies directly. The plugin does not add repositories unless `manageRepositories = true`;
that is deliberate, so a consumer's `FAIL_ON_PROJECT_REPOS` setting keeps working.

The JitPack coordinate in `settings.gradle.kts` is in the README; a Maven Central release uses the
`com.ultikits` coordinates.

## Shape checks

The checks are plain functions; nothing has to be registered or started.

```kotlin
import com.ultikits.ultitools.kotlin.checks.EntityShapeChecks
import com.ultikits.ultitools.kotlin.checks.KotlinShapeAssertions
import com.ultikits.ultitools.kotlin.checks.ObjectUsageChecks

// One narrow check:
val entityFindings = EntityShapeChecks.check(MyEntity::class)

// One call for a module's own test suite, covering entities, configuration classes,
// object uses, AOP declarations and suspend callbacks:
KotlinShapeAssertions.assertValid(
    MyEntity::class,
    MyOtherEntity::class,
    MyConfig::class,
    MyTransactionalService::class,
)

// Inspect a module main class, including the @ContextEntry target it names:
val moduleFindings = ObjectUsageChecks.checkModule(MyModule::class)

// Or assert on the module, including that @ContextEntry target:
KotlinShapeAssertions.assertModuleValid(MyModule::class)
```

Every check has a Kotlin-first `KClass` overload next to its Java-facing `Class` one.
`KotlinShapeAssertions.assertValid` also inspects the `@ContextEntry` target when one of the
classes is a module main class, so passing the module to `assertValid` is equivalent to
`assertModuleValid` for it.

`KotlinShapeAssertions.assertValid` throws one `AssertionError` naming every finding; use
`KotlinShapeAssertions.findings(...)` when a caller wants to log or report findings itself.
A production module can call `EntityShapeChecks.requireValid(...)` from its own startup hook if it
prefers a hard refusal over a test failure.

With JUnit 5, an annotation registers its own extension:

```kotlin
@CheckKotlinShapes(MyEntity::class, MyConfig::class, MyService::class)
class ModuleShapeTest {
    @Test
    fun moduleIsValid() {
        KotlinShapeAssertions.assertModuleValid(MyModule::class)
    }
}
```

`@CheckKotlinModule` also names the module main class, so the `@ContextEntry` target is checked
without a second call:

```kotlin
@CheckKotlinModule(MyModule::class, MyEntity::class, MyConfig::class, MyService::class)
class ModuleShapeTest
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

`SuspendCallbackChecks` covers the methods the framework invokes reflectively: a `suspend`
`@CmdMapping` body, `@Scheduled` task, `@PostConstruct`/`@PreDestroy` callback or `@Autowired`
method is reported, with the remedy to declare a normal `fun` and launch a coroutine from it.
`@Transactional`/`@ExceptionCatch` suspend methods stay in `AopDiagnostics`, which reports them
once.

## Compile-time checks (KSP)

The `ultitools-kotlin-ksp` processor runs the same rules as the runtime checks and fails the
compilation instead of waiting for a test. The Gradle plugin adds it automatically when
`shapeChecks = true`; a build that configures KSP itself does this:

```kotlin
plugins {
    id("com.google.devtools.ksp") version "2.3.15"
}

dependencies {
    ksp("com.github.UltiKits.ultitools-kotlin:ultitools-kotlin-ksp:0.2.0")
}

ksp {
    arg("ultitools.allOpen", "true") // the module also enables all-open
}
```

Options: `ultitools.allOpen` (default `false`) suppresses the final-class/final-method checks for a
build that enables all-open; `ultitools.checkEntities`, `ultitools.checkConfigs`,
`ultitools.checkObjects`, `ultitools.checkAop` and `ultitools.checkCallbacks` (all default `true`)
turn individual groups off. Each diagnostic names the declaration and the same remedy as the runtime
finding.

Maven consumers cannot run KSP, so they keep using `KotlinShapeAssertions` and the JUnit bridge.

## Typed columns and queries

A property reference keeps the Kotlin property and the framework's `@Column` name in step:

```kotlin
import com.ultikits.ultitools.kotlin.ext.eq
import com.ultikits.ultitools.kotlin.ext.firstOrNull
import com.ultikits.ultitools.kotlin.ext.where

val matches = operator.getAll(KotlinGreeting::message eq "hi")

val greeting = operator.query()
    .where(KotlinGreeting::message)
    .eq("hi")
    .firstOrNull()
```

The condition builders mirror the framework's comparisons: `eq`, `gt`, `lt`, `contains`,
`startsWith`, `endsWith`. `Query` also gains typed `where`, `and`, `orderBy` and `orderByDesc`.
`ne`, `gte`, `lte` and `like` are not `WhereCondition` comparisons in the framework; keep using
`Query`'s own methods for those.

Resolution walks the entity's superclass chain, so a column declared on a project base entity
resolves too. It uses the field's `@Column` annotation and fails with an `IllegalArgumentException`
naming the property when the field is missing or unmapped. Two cases cannot use a property
reference:

- `BaseDataEntity::id` is a Java synthetic property, so Kotlin cannot build a reference to it; use
  the string `"id"` with the framework's string API.
- Java entities have no Kotlin property references; use the framework's string API.

Other helpers:

```kotlin
suspend fun load() {
    val row = operator["id"]                 // operator[id], null when no row exists
    val all = operator.withIo { getAll() }   // runs on Dispatchers.IO
}
```

`withIo` runs a blocking block on `Dispatchers.IO` and suspends the caller. It is not a transaction;
use the existing `transactionAsync` when several writes must commit together, for the same
reasoning it documents (a framework transaction owns a thread-bound connection or table locks for
its whole block).

## Plugin accessors

The `::class.java` noise and the null case have a Kotlin spelling:

```kotlin
// inside a module, or through a module instance
val myConfig = config<MyConfig>()
val greetingOperator = dataOperator<MyGreeting>()
val taskContext = scheduler.global()
val texts = messages
val bus = eventBus
```

The first two require a reified type; the services are resolved from the module's own container.
A missing configuration or service fails with an `IllegalStateException` naming the module and the
missing configuration type or service instead of a bare null. Access them after the framework attaches the container (inside
`registerSelf` or a bean's `@PostConstruct`), not from the module constructor.

## Events

```kotlin
import com.ultikits.ultitools.kotlin.ext.subscribe

eventBus.subscribe<MyEvent> { event ->
    // runs on the thread that published the event
}

eventBus.subscribe<MyEvent>(
    priority = EventPriority.HIGH,
    ownerInstance = this,   // the module instance, when it is at hand
) { event ->
    // ...
}
```

A handler runs on the publishing thread, so it cannot be a `suspend` function directly; launch
from it when the body needs to suspend. Ownership and cancellation are the framework's: registering
during module load files the handler under that module, and unloading the module releases it.

## Coroutines and scheduling

The existing bridges turn a task context into a dispatcher or scope. The helper layer adds the
missing pieces:

```kotlin
import com.ultikits.ultitools.kotlin.ext.await
import com.ultikits.ultitools.kotlin.ext.delayTicks
import com.ultikits.ultitools.kotlin.ext.supplyAwait
import com.ultikits.ultitools.kotlin.ext.ticks
import com.ultikits.ultitools.kotlin.ext.ticker

class MyModule : KotlinModule() {

    suspend fun refresh() {
        val snapshot = scheduler.global().supplyAwait { readSnapshot() }

        // wait one second on the tick context, not wall-clock time
        scheduler.global().delayTicks(20)

        // run once after forty ticks and suspend until the task ends
        val handle = scheduler.global().runLater(40.ticks) { save(snapshot) }
        handle.await()
    }

    fun watch() {
        launch {
            scheduler.global().ticker(20.ticks).collect { /* once per second */ }
        }
    }
}
```

`5.ticks` is the framework's `Ticks.of(5)`; `delayTicks` cancels its scheduled task when the
caller is cancelled, and submitting after the owner unloaded throws `RejectedExecutionException`
exactly like any other framework submission. `ticker` emits through a callback flow: cancelling
the flow cancels the repeating task, and a collector slower than the period drops ticks instead of
growing an unbounded queue.

`TaskHandle.await()` suspends until the handle completes, normally or exceptionally.

## Module base class

`KotlinModule` adds a scope whose lifetime is the module's:

```kotlin
import com.ultikits.ultitools.kotlin.KotlinModule

@UltiToolsModule
class MyModule : KotlinModule() {

    override fun registerSelf(): Boolean {
        launch {
            val rows = operator.withIo { getAll() }
            // back on the module's global context
        }
        return true
    }

    private val operator by lazy { dataOperator<MyGreeting>() }
}
```

The scope runs on the module's own global task context, reports an uncaught coroutine failure
through the module logger, and is cancelled on `onUnregister`. `reloadSelf` does not cancel it, the
same way a scheduled task survives a reload; override `onReload` when a module needs a stricter
rule. `asyncDispatcher` exposes the framework's async context for the blocking or I/O part of a
coroutine.

A module that keeps the plain `UltiToolsPlugin` base can build the same scope explicitly:

```kotlin
val scope = ModuleCoroutineScope(scheduler.global())
// ... launch work ...
// in the module's own onUnregister:
scope.close()
```

`ModuleCoroutineScope.close()` cancels the scope's job only. It deliberately does not close the
dispatcher borrowed from the framework, because the framework owns that executor and retires it
with the module.

## Runtime bean integration

With UltiTools-API 7.5.0+, the library JAR registers a `BeanInstantiationExtension` provider, so
the framework's container can use Kotlin declarations directly:

```kotlin
@Service
object ClockService {
    fun now(): Instant = Instant.now()
}

@Service
class GreetingService(val prefix: String = "Hello") {
    fun greet(name: String) = "$prefix, $name"
}
```

The first bean is served through the object's `INSTANCE`; for the second, the extension removes
Kotlin's synthetic default-argument bridge so the container selects the real constructor. An object
bean is used as-is and gets no AOP subclass, so `@Transactional` / `@ExceptionCatch` advice needs a
class bean. No
registration code is needed: discovery is through the module's own class loader and the
`META-INF/services/com.ultikits.ultitools.context.BeanInstantiationExtension` file in this library.
If the module shades the library, preserve service files (`ServicesResourceTransformer` for Maven
Shade, `mergeServiceFiles()` for Gradle Shadow).

The extension is consulted only for container-created beans. A module main class, `@ConfigEntity`,
`@Configuration` or `@ContextEntry` target written as an `object` is still constructed outside the
container and is reported by the checks; see [`RUNTIME.md`](RUNTIME.md) for the exact contract.

## Message arguments

```kotlin
import com.ultikits.ultitools.kotlin.ext.text

val text = messages.text("greeting", "player" to player.name, "count" to count)
messages.send(player, text)
```

Each pair becomes an `Arg` with the framework's own kind inference; the argument name rules are the
framework's (`[a-z0-9_-]+`), and a `null` value is refused with a message naming the argument
instead of failing later while rendering. The first pair is required so this overload never
collides with the zero-argument `Messages.text(String, Arg...)` call.

## GUI, items and commands

The DSL wraps the framework's builders without hiding them:

```kotlin
import com.ultikits.ultitools.kotlin.ext.action
import com.ultikits.ultitools.kotlin.ext.container
import com.ultikits.ultitools.kotlin.ext.grid
import com.ultikits.ultitools.kotlin.ext.item
import com.ultikits.ultitools.kotlin.ext.itemDisplay
import com.ultikits.ultitools.kotlin.ext.textButton

val ui = container {
    child(textButton("Close") { slot(8); action { player.closeInventory() } })
    child(grid(columns = 7, startSlot = 9) {
        child(itemDisplay(item(Key.key("minecraft", "chest")) { name("Storage") }) { slot(0) })
    })
}
```

`action { }` is the click-only shorthand; the framework's `onClick` also accepts a `GridAction`,
so use `onClick { click -> ... }` when the click position is needed.

Commands get typed parameters and a reply helper:

```kotlin
@CmdMapping(format = "backpack <name>")
fun open(@CmdParam("name") name: String, context: CommandContext) {
    val player = context.requirePlayer()
    context.reply(messages, "backpack.opened", "name" to name)
}
```

A hand-built Brigadier tree can be registered as a bean:

```kotlin
@Bean
fun backpack(): BrigadierCommand = brigadierCommand(
    label = "backpack",
    aliases = listOf("bp"),
    description = "Open the backpack",
) {
    executes { 1 }
}
```

The DSL types come from Paper/Adventure/Brigadier; they are `compileOnly` for this library, exactly
like the rest of the framework API.

## Build setup: all-open

Kotlin classes and methods are final by default; the framework's AOP is inheritance-based, so a
`@Transactional` or `@ExceptionCatch` declaration cannot be proxied unless it is open. Rather than
writing `open` on every bean method, apply Kotlin's all-open compiler plugin and treat the
framework's AOP annotations as markers. With Gradle:

```kotlin
plugins {
    kotlin("jvm") version "2.5.0"
    id("org.jetbrains.kotlin.plugin.allopen") version "2.5.0"
}

allOpen {
    annotation("com.ultikits.ultitools.annotations.Service")
    annotation("com.ultikits.ultitools.annotations.Component")
    annotation("com.ultikits.ultitools.annotations.Configuration")
    annotation("com.ultikits.ultitools.annotations.Transactional")
    annotation("com.ultikits.ultitools.annotations.ExceptionCatch")
}
```

A Maven consumer uses the equivalent compiler-plugin configuration:

```xml
<plugin>
    <groupId>org.jetbrains.kotlin</groupId>
    <artifactId>kotlin-maven-plugin</artifactId>
    <version>${kotlin.version}</version>
    <dependencies>
        <!-- all-open is a compiler plugin; Maven resolves its adapter as a plugin dependency. -->
        <dependency>
            <groupId>org.jetbrains.kotlin</groupId>
            <artifactId>kotlin-maven-allopen</artifactId>
            <version>${kotlin.version}</version>
        </dependency>
    </dependencies>
    <configuration>
        <compilerPlugins>
            <plugin>all-open</plugin>
        </compilerPlugins>
        <pluginOptions>
            <option>all-open:annotation=com.ultikits.ultitools.annotations.Service</option>
            <option>all-open:annotation=com.ultikits.ultitools.annotations.Component</option>
            <option>all-open:annotation=com.ultikits.ultitools.annotations.Configuration</option>
            <option>all-open:annotation=com.ultikits.ultitools.annotations.Transactional</option>
            <option>all-open:annotation=com.ultikits.ultitools.annotations.ExceptionCatch</option>
        </pluginOptions>
    </configuration>
</plugin>
```

A class marked `@Service`/`@Component`/`@Configuration` becomes open, and its members become open
with it; a method marked `@Transactional` or `@ExceptionCatch` is opened even when its class is not
annotated. all-open runs at compile time only, so there is no runtime dependency and no change to
the framework. `AopDiagnostics` reads the compiled class, so it confirms the result: the finding
disappears once the plugin is applied. A module that prefers explicit `open` keywords can skip the
plugin; both shapes pass the checks.

`examples/kotlin-module/build.gradle.kts` is the working reference for this manual configuration.
The `com.ultikits.kotlin` Gradle plugin applies the same recipe automatically (see above).

## What is not supported yet

- A Kotlin `object` as a module main class, `@ConfigEntity`, `@Configuration` or `@ContextEntry`
  target. Container beans are served through `BeanInstantiationExtension`; the checks report the
  other uses.
- `suspend` methods invoked by the framework: command bodies, scheduled tasks, lifecycle callbacks
  and `@Autowired` methods. The framework calls them reflectively and passes no `Continuation`;
  `SuspendCallbackChecks` reports the shape and the remedy is a normal `fun` that launches a
  coroutine.
- `@Autowired` constructor or method injection. That is a framework issue, independent of Kotlin.
