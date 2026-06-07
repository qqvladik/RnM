# 001 — Build system: version catalogs, convention plugins, KSP

**Status:** Accepted

## Context

The project started with a `buildSrc` folder holding hand-written `Configs`/`Libs`/`Versions` objects (`bfa2cab`). As modules multiplied, every `build.gradle.kts` repeated the same Android/Kotlin/Compose/Dagger boilerplate, and `buildSrc` changes invalidated the whole build cache.

## Decision

- **Dependencies** are declared in a Gradle **version catalog** (`gradle/libs.versions.toml`); `Libs.kt`/`Versions.kt` were removed (`9a006be`).
- **Shared build config** lives in **precompiled convention script plugins** under `build-logic/` (a composite build), not `buildSrc` (`9a006be`, `868140c`): `android-module-convention`, `application-convention`, `compose-ui-convention`, `dagger-convention`, `room-convention`.
- Annotation processing uses **KSP**, not kapt (`45df6d4`).
- **atomicfu** is applied as both a Gradle plugin and a dependency, added *by hand* in the catalog (`bd44a35`).

## Why (over alternatives)

- Version catalog gives type-safe `libs.*` accessors shared by app modules *and* `build-logic`, with one place to bump versions.
- A composite `build-logic` build compiles the convention plugins once and applies them by id, so a module's build file is just `plugins { id("scripts.…") }` plus its unique deps. `buildSrc` was rejected because edits there bust the entire build cache.
- KSP over kapt: faster, no stub generation, and the path the Android/Room/Dagger ecosystem is moving to.
- atomicfu is used by the MVI layer (see [003](003-mvi.md)) for lock-free side-effect handling; at the time its Gradle plugin didn't cleanly support the `kotlin-android` plugin, hence the manual catalog wiring.

## Notes / cross-references

- Accessing the version catalog (`LibrariesForLibs`) *inside* convention plugins relies on a known workaround — the `Project.libs get() = the<LibrariesForLibs>()` accessor in `build-logic/.../extensions/ProjectExt.kt` (`b6cb955`). This is a Gradle limitation, not a stable API → tracked in [`TECH-DEBT.md`](../TECH-DEBT.md).
- Convention plugins were later given per-module compiler opt-ins instead of one global list (`ac264b6`).
