# Compatibility

## Matrix

| ultitools-kotlin | UltiTools-API | Kotlin | Gradle | KSP | Java | Notes |
|---|---|---|---|---|---|---|
| 0.2.x library | 7.5.0+ | 2.5 | 8.14 – 9.8.1 | — | 25 | Runtime `BeanInstantiationExtension` included |
| 0.2.x Gradle plugin | 7.5.0+ | 2.5 (pinned by the plugin) | 8.14 – 9.8.1 | 2.3.15 (bundled) | 25 | Adds Kotlin, all-open, dependencies and the optional KSP checks |
| 0.2.x KSP processor | 7.5.0+ | 2.5 | 8.14 – 9.8.1 | 2.3.15 | 25 | Compile-time counterpart of the runtime checks |
| 0.1.x checks | 7.4.0+ | 2.5 | n/a (Maven build) | — | 25 | No runtime adapter; superseded by 0.2.x |

The compile target is `7.5.0-SNAPSHOT` until 7.5.0 is released. `BeanInstantiationExtension` is
`@since 7.5.0`; 0.2.x cannot compile against 7.4.0 because the adapter names that interface.

## Artifacts

The Gradle build publishes three artifacts from one repository:

| Coordinate (Maven Central convention) | Purpose |
|---|---|
| `com.ultikits:ultitools-kotlin:0.2.0` | runtime library, helpers and checks |
| `com.ultikits:ultitools-kotlin-gradle-plugin:0.2.0` | `com.ultikits.kotlin` plugin |
| `com.ultikits:ultitools-kotlin-ksp:0.2.0` | KSP processor |

`0.2.x` tags are published through JitPack. JitPack publishes a multi-module Gradle project under
`com.github.UltiKits.ultitools-kotlin:<artifact>:<tag>`; the first tagged build is the source of
truth for the exact coordinate, and the README/RELEASING notes are updated from it. The old
single-module coordinate `com.github.UltiKits:ultitools-kotlin:0.1.0` stays available for 0.1.x
consumers.

## Distribution

The Gradle plugin is resolved from JitPack through a `pluginManagement` `eachPlugin` mapping (see
README); once the project moves to Maven Central it uses the plain plugin marker. The KSP processor
is an ordinary `ksp(...)` dependency. The organization coordinate on Maven Central is reserved for
the first Central release.

## What the versions mean

- The library follows the framework line it targets, not the framework's release cadence.
- `0.x` makes no API-stability promise. The public surface is expected to settle with the first
  runtime release.
- A framework release does not wait for this library, and this library does not block a framework
  release.

## Kotlin and Gradle

The library is compiled with Kotlin 2.5.0 and publishes Kotlin metadata from that compiler. A
consumer compiling against it needs a Kotlin compiler that can read that metadata (2.5 or newer).
The `kotlin-stdlib` dependency is a normal API dependency and is not shaded.

The Kotlin-first helper layer (`ext/`, `KotlinModule`, `ModuleCoroutineScope`) uses `KProperty.name`
and JDK reflection only; it does not depend on `kotlin-reflect`. The Gradle plugin pins Kotlin 2.5.0
through its own classpath, applies all-open itself and applies KSP 2.3.15; a consumer that needs
another Kotlin version uses the manual setup in `docs/USAGE.md`. KSP2 is version-decoupled from the
Kotlin compiler and requires KGP 2.2.10+ and Gradle 8.13+, both satisfied here.

## Java and Paper

The framework requires Java 25 and Paper 26.3. The runtime checks and the
`BeanInstantiationExtension` adapter use JDK reflection and framework annotations. `paper-api` is
`compileOnly` (provided) because the GUI, item and command DSL name Paper, Adventure and Brigadier
types in their signatures; it is not a runtime dependency of the library and consumers already
provide it. `paper-api` is also a test dependency for the tests.

## Framework API surface used

Only types the framework publishes as author-facing API are referenced:

- `com.ultikits.ultitools.annotations.*` (`Table`, `Column`, `ConfigEntry`, `ConfigEntity`,
  `Configuration`, `ContextEntry`, `Transactional`, `ExceptionCatch`, `Scheduled`, `PostConstruct`,
  `PreDestroy`, `Autowired`, `command.CmdMapping`)
- `com.ultikits.ultitools.abstracts.UltiToolsPlugin`, `AbstractConfigEntity`
- `com.ultikits.ultitools.abstracts.data.BaseDataEntity`
- `com.ultikits.ultitools.abstracts.command.CommandContext`
- `com.ultikits.ultitools.abstracts.gui.declarative.*`
- `com.ultikits.ultitools.command.BrigadierCommand`
- `com.ultikits.ultitools.context.BeanInstantiationExtension`
- `com.ultikits.ultitools.item.ItemSpec`
- `com.ultikits.ultitools.scheduling.TaskContext`, `Scheduler`, `TaskHandle`, `Ticks`
- `com.ultikits.ultitools.interfaces.DataOperator`, `Query`
- `com.ultikits.ultitools.events.EventBus`, `ModuleEvent`, `EventPriority`
- `com.ultikits.ultitools.entities.WhereCondition`, `Comparison`, `Subscription`
- `com.ultikits.ultitools.text.Messages`, `Text`, `Arg`
- `com.ultikits.ultitools.ui.SlotContainer`, `BindingMode`
- `com.ultikits.ultitools.api.UltiToolsAPI` (`getEventBus()` only)
- Paper/Adventure/Brigadier types for the DSL signatures (`Material`, `Key`, `Player`,
  `CommandSender`, `CommandSourceStack`, `LiteralArgumentBuilder`)

No framework-internal class is imported. The `ServiceLoader` discovery class is framework-internal,
but the provider only implements the public interface and declares the standard descriptor; it does
not reference the internal manager.
