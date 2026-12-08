# Releasing

Status: the release profile exists and produces all three Central artifacts, but **do not publish
until the maintainer confirms the coordinate**. The `com.ultikits` group is proposed; the README
marks it provisional.

## Artifacts

A release build attaches:

- `ultitools-kotlin-<version>.jar` — the library;
- `-sources.jar` — Kotlin sources (registered through build-helper);
- `-javadoc.jar` — Dokka's Javadoc-format output, required by Maven Central.

## Rehearsal (no credentials)

```bash
mvn -B -Prelease -Dgpg.skip=true package
```

Check that all three JARs exist under `target/` and that the main JAR has no `kotlin/**` entries
(the library depends on the standard library, it does not shade it).

## Publishing

Prerequisites, once the coordinate is confirmed:

1. The `com.ultikits` namespace (or the chosen one) is verified in the Central Portal.
2. A GPG key is available and its public part is on a keyserver.
3. `~/.m2/settings.xml` has a server with id `central` holding the Portal token.

Then:

```bash
mvn -B -Prelease deploy
```

`autoPublish` is `false`: the deployment lands in the Central Portal for a manual release. Update
`CHANGELOG.md`, the compatibility matrix in `COMPATIBILITY.md`, and tag the commit after the
release is visible.

## Version policy

- `0.x` until the runtime extension adapter ships; the public surface may still change.
- The library follows the framework line it targets, not the framework's release cadence.
- A framework release never waits for this library, and this library never blocks a framework
  release.
