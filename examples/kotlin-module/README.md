# Kotlin example module

A minimal UltiTools module written in Kotlin. It exists to show the supported shapes and to run
`ultitools-kotlin`'s checks in a real module build.

- `KotlinExampleModule` — a normal class main class. An `object` here is rejected by
  `ObjectUsageChecks`, because the framework constructs the main class outside the bean container.
- `KotlinExampleConfig` — mutable `var` settings with `@ConfigEntry`.
- `KotlinGreeting` — a `@Table` entity with mutable columns, defaults and an implicit no-arg
  constructor.
- `KotlinGreetingService` — an `open` class with an `open` `@Transactional` method; Kotlin's
  final-by-default rule would otherwise make the advice impossible.
- `KotlinModuleShapeTest` — runs the checks with `@CheckKotlinShapes` and
  `KotlinShapeAssertions.assertModuleValid`.

## Build

```bash
mvn -B -f ../.. install -DskipTests
mvn -B -f examples/kotlin-module verify
```

The module JAR is not runnable on a server as-is: a real deployment must shade `ultitools-kotlin`
and `kotlin-stdlib` into it, as described in [`../../docs/PACKAGING.md`](../../docs/PACKAGING.md).
