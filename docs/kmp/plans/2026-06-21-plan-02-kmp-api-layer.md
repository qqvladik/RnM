# KMP Migration — Plan 02: Migrate the non-UI `api` layer

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Convert the four non-UI api modules — `remote_api`, `domain_api`, `data_api`, `database_api` — to Kotlin Multiplatform (`commonMain`), reusing the `kmp-module-convention` from Plan 01, while the legacy Android app keeps assembling.

**Architecture:** Dual-stack migration per [ADR 007](../../decisions/007-kmp-migration.md). These four modules are pure interfaces + data classes; their only platform couplings are (1) `androidx.paging.PagingData` in `domain_api`/`data_api` (swap `paging-runtime` → KMP `paging-common`) and (2) `java.lang.ref.WeakReference` inside `database_api`'s `WeakNotifier` (resolved with the **first `expect/actual` seam**, `WeakRef`). No Room or Retrofit annotations live in these modules — those are in the impl modules (`database_room`, `remote_retrofit`), which stay legacy `com.android.library` and consume the **Android variant** of these now-KMP modules, exactly as they consume `model` after Plan 01. No `-Pstack` switch yet. The legacy build (`./gradlew :app:assembleDebug`) must stay green throughout.

**Tech Stack:** Gradle 8.12, Kotlin 2.1.10 (multiplatform), AGP 8.8.2, JVM toolchain 21, `kotlinx-coroutines-core` 1.9.0 (validated by `spike/`), `androidx.paging:paging-common` 3.3.6 (KMP).

> **Corrections to the planning docs discovered while writing this plan (kept here, not silently applied):**
> - [`per-module-checklist.md`](../per-module-checklist.md) calls `database_api` "Pure." It is **not**: `WeakNotifier` uses `java.lang.ref.WeakReference`. Task 5 introduces a `WeakRef` `expect/actual` to fix this.
> - The checklist's `remote_api` row says "Add `@Serializable`/`@SerialName` to all DTOs." That is **deferred to Plan 03**, where `remote_ktorfit` is the first consumer that needs it. Adding it now would mean wiring the serialization plugin for a feature nothing uses yet (YAGNI). The `kotlin-serialization` plugin alias already exists in the catalog, so Plan 03 can add it cheaply.
> - The Plan 01 `kmp-module-convention` was created **without** the `kotlinx-coroutines-core` dependency that the draft in [`convention-plugins.md` §4](../convention-plugins.md) intends every shared module to carry. Task 1 brings the live plugin in line with that design.

---

## Plan series (this is Plan 02 of the migration)

| # | Plan | Delivers |
|---|---|---|
| 01 | Build foundation + `model` ✅ | KMP convention plugin; `model` is multiplatform; legacy app still assembles |
| **02** | **Non-UI api layer** (this doc) | `domain_api`, `data_api`, `database_api`, `remote_api` → KMP (+ `paging-common`, first `expect/actual` seam) |
| 03 | `-Pstack` infra + `remote_ktorfit` | New plain-Ktor HTTP module wired into `stack=kmp` only; `remote_retrofit` untouched; add `@Serializable` to `remote_api` DTOs |
| 04 | DI-agnostic impls + seams | `core`/`data`/`domain` → KMP, strip DI annotations, `expect/actual` for Log + connectivity |
| 05 | Room → Room-KMP | `database_room` on `BundledSQLiteDriver`, `expect` db path |
| 06 | CMP UI | `core_ui` (MVI/ViewModel/nav) + `design_system` (composeResources) + feature `*_api` |
| 07 | DI wiring modules | `di_kotlininject` graph + de-annotate features; relocate Dagger into `di_dagger` |
| 08 | `composeApp` + Desktop/Android entry | shared `App()`, `-Pstack` wired into app |
| 09 | iOS entry + Xcode project | CI/macOS only |
| 10 | Hardening | R8, CI matrix, deep links, material3-adaptive iOS check |

---

## File structure (Plan 02)

- **Modify:** `gradle/libs.versions.toml` — add `coroutines` version, `kotlinx-coroutines-core` and `androidx-paging-common` library aliases.
- **Modify:** `build-logic/src/main/java/scripts/kmp-module-convention.gradle.kts` — add `kotlinx-coroutines-core` to `commonMain` (per [convention-plugins.md §4](../convention-plugins.md)).
- **Per module** (`remote_api`, `domain_api`, `data_api`, `database_api`):
  - **Modify** `build.gradle.kts` — swap to `scripts.kmp-module-convention`, declare `commonMain` deps.
  - **Move** `src/main/java/pl/mankevich/<pkg>/` → `src/commonMain/kotlin/pl/mankevich/<pkg>/` (whole package tree, preserving git history).
  - **Delete** `src/main/AndroidManifest.xml` and the orphaned `src/main` tree.
- **`database_api` only — the `WeakRef` seam:**
  - **Modify:** `src/commonMain/kotlin/pl/mankevich/databaseapi/dao/WeakNotifier.kt` — use `WeakRef` instead of `java.lang.ref.WeakReference`.
  - **Create:** `src/commonMain/kotlin/pl/mankevich/databaseapi/dao/WeakRef.kt` — `expect class WeakRef`.
  - **Create:** `src/androidMain/kotlin/pl/mankevich/databaseapi/dao/WeakRef.kt` — JVM `actual` (java.lang.ref).
  - **Create:** `src/desktopMain/kotlin/pl/mankevich/databaseapi/dao/WeakRef.kt` — JVM `actual` (java.lang.ref).
  - **Create:** `src/iosMain/kotlin/pl/mankevich/databaseapi/dao/WeakRef.kt` — native `actual` (kotlin.native.ref; compiled on macOS/CI only).
  - **Create:** `src/commonTest/kotlin/pl/mankevich/databaseapi/dao/WeakNotifierTest.kt`.

---

## Task 1: Add `coroutines` + `paging-common` to the catalog and convention

These four api modules use `kotlinx.coroutines.flow.Flow` (today provided only transitively) and `androidx.paging.PagingData`. The KMP `commonMain` needs both as first-class dependencies. Per [convention-plugins.md §4](../convention-plugins.md), `kotlinx-coroutines-core` belongs in the shared convention plugin so **every** shared module gets it; `paging-common` is declared per-module (only the paging modules need it).

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `build-logic/src/main/java/scripts/kmp-module-convention.gradle.kts`

- [ ] **Step 1: Add the version and library aliases to the catalog**

In `gradle/libs.versions.toml`, add this line to the `[versions]` block (e.g. directly under `paging = "3.3.6"`):

```toml
coroutines = "1.9.0"
```

In the `[libraries]` block, add the `paging-common` alias next to the existing paging entries (after `androidx-paging-compose`):

```toml
androidx-paging-common = { group = "androidx.paging", name = "paging-common", version.ref = "paging" }
```

…and add the coroutines alias (e.g. next to `kotlinx-serialization-json`):

```toml
kotlinx-coroutines-core = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-core", version.ref = "coroutines" }
```

- [ ] **Step 2: Commit the catalog change**

```bash
git add gradle/libs.versions.toml
git commit -m "build: add coroutines-core and paging-common catalog aliases"
```

- [ ] **Step 3: Add `kotlinx-coroutines-core` to the KMP convention**

Overwrite `build-logic/src/main/java/scripts/kmp-module-convention.gradle.kts` with (the only changes vs Plan 01 are the new `import extensions.libs` line and the `sourceSets.apply { … }` block):

```kotlin
package scripts

import com.android.build.gradle.LibraryExtension
import extensions.libs
import org.gradle.api.JavaVersion
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
}

configure<KotlinMultiplatformExtension> {
    jvmToolchain(21)

    androidTarget()        // publishes the variant legacy com.android.library modules consume
    jvm("desktop")
    iosX64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets.apply {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}

configure<LibraryExtension> {
    compileSdk = 35
    // namespace must mirror the package, same rule as android-module-convention
    namespace = "pl.mankevich.${name.replace("_", "")}"
    defaultConfig { minSdk = 21 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    lint { disable += "EmptyNavDeepLink" }
}
```

`libs` here is the `extensions.libs` accessor (`LibrariesForLibs`) already used by `android-convention`; `libs.kotlinx.coroutines.core` resolves to the catalog alias added in Step 1.

- [ ] **Step 4: Verify build-logic compiles and `model` (Plan 01) still builds with coroutines on its classpath**

Run: `./gradlew.bat :model:compileKotlinDesktop`
Expected: BUILD SUCCESSFUL. (Forces the included `build-logic` build to recompile the convention plugin; a bad accessor or import fails here. Also proves the convention change didn't break the already-migrated `model` module.)

If `implementation(libs.kotlinx.coroutines.core)` fails to resolve as a typed accessor inside the convention, STOP and report — do not guess. (Fallback, only if reported as needed: the catalog alias may not be regenerating for `build-logic`; confirm Step 1 was committed/applied before recompiling.)

- [ ] **Step 5: Commit the convention change**

```bash
git add build-logic/src/main/java/scripts/kmp-module-convention.gradle.kts
git commit -m "build: add coroutines-core to kmp-module-convention commonMain"
```

---

## Task 2: Migrate `remote_api` to KMP

The simplest module — pure interfaces, `*Response`/`*FilterQuery` data classes, `NetworkProvider`. **Zero** android/java/retrofit imports (verified). No `@Serializable` yet (deferred to Plan 03). The package has subpackages (`api/`, `di/`, `query/`, `response/`), so move the whole package directory.

**Files:**
- Modify: `sources/api/remote_api/build.gradle.kts`
- Move: `sources/api/remote_api/src/main/java/pl/mankevich/remoteapi/` → `sources/api/remote_api/src/commonMain/kotlin/pl/mankevich/remoteapi/`
- Delete: `sources/api/remote_api/src/main/AndroidManifest.xml`

- [ ] **Step 1: Replace the build file**

Overwrite `sources/api/remote_api/build.gradle.kts` with:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
}
```

(`remote_api` needs no extra dependencies; `kotlinx-coroutines-core` arrives via the convention even though only `suspend` is used.)

- [ ] **Step 2: Move the package into `commonMain` (preserving git history)**

Run (PowerShell, from repo root):

```powershell
$base = "sources/api/remote_api/src"
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich" | Out-Null
git mv "$base/main/java/pl/mankevich/remoteapi" "$base/commonMain/kotlin/pl/mankevich/remoteapi"
```

Before running, confirm `$base/main/java/pl/mankevich/remoteapi` exists. After running, confirm no `.kt` file remains under `$base/main`.

- [ ] **Step 3: Remove the orphaned Android `src/main` tree**

```powershell
git rm sources/api/remote_api/src/main/AndroidManifest.xml
Remove-Item -Recurse -Force sources/api/remote_api/src/main
```

- [ ] **Step 4: Verify it compiles for common + desktop**

Run: `./gradlew.bat :remote_api:compileKotlinDesktop`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add sources/api/remote_api
git commit -m "refactor(remote_api): migrate to KMP (commonMain), keep Android target"
```

---

## Task 3: Migrate `domain_api` to KMP

UseCase interfaces, `*Result` data classes (which expose `Flow<PagingData<…>>`), and `DomainProvider`. Depends on `:model` (already KMP) and needs `paging-common`. No `javax.inject` qualifiers present (verified), so nothing to strip.

**Files:**
- Modify: `sources/api/domain_api/build.gradle.kts`
- Move: `sources/api/domain_api/src/main/java/pl/mankevich/domainapi/` → `sources/api/domain_api/src/commonMain/kotlin/pl/mankevich/domainapi/`
- Delete: `sources/api/domain_api/src/main/AndroidManifest.xml`

- [ ] **Step 1: Replace the build file**

Overwrite `sources/api/domain_api/build.gradle.kts` with:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":model"))
            implementation(libs.androidx.paging.common)
        }
    }
}
```

(Mirrors the original scoping: `model` is `api`, paging is `implementation`. `coroutines-core` comes from the convention. `libs.androidx.paging.common` is the standard module-level catalog accessor.)

- [ ] **Step 2: Move the package into `commonMain`**

```powershell
$base = "sources/api/domain_api/src"
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich" | Out-Null
git mv "$base/main/java/pl/mankevich/domainapi" "$base/commonMain/kotlin/pl/mankevich/domainapi"
```

Confirm the source path exists before, and that no `.kt` remains under `$base/main` after.

- [ ] **Step 3: Remove the orphaned `src/main` tree**

```powershell
git rm sources/api/domain_api/src/main/AndroidManifest.xml
Remove-Item -Recurse -Force sources/api/domain_api/src/main
```

- [ ] **Step 4: Verify it compiles for common + desktop**

Run: `./gradlew.bat :domain_api:compileKotlinDesktop`
Expected: BUILD SUCCESSFUL. (Confirms `PagingData` resolves from `paging-common` and `Flow` from `coroutines-core` in `commonMain`.)

- [ ] **Step 5: Commit**

```bash
git add sources/api/domain_api
git commit -m "refactor(domain_api): migrate to KMP (commonMain), paging-common"
```

---

## Task 4: Migrate `data_api` to KMP

Repository interfaces, `*ResultDto` data classes (also expose `Flow<PagingData<…>>`), and `DataProvider`. Same dependency shape as `domain_api`. **Drop the `implementation(project(":core"))` line** — no source file in `data_api` references `pl.mankevich.core` (verified), and `core` is not KMP until Plan 04, so keeping it would pull a non-KMP module into `commonMain`.

**Files:**
- Modify: `sources/api/data_api/build.gradle.kts`
- Move: `sources/api/data_api/src/main/java/pl/mankevich/dataapi/` → `sources/api/data_api/src/commonMain/kotlin/pl/mankevich/dataapi/`
- Delete: `sources/api/data_api/src/main/AndroidManifest.xml`

- [ ] **Step 1: Replace the build file**

Overwrite `sources/api/data_api/build.gradle.kts` with:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":model"))
            implementation(libs.androidx.paging.common)
        }
    }
}
```

(Note the dropped `:core` dependency vs the original.)

- [ ] **Step 2: Move the package into `commonMain`**

```powershell
$base = "sources/api/data_api/src"
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich" | Out-Null
git mv "$base/main/java/pl/mankevich/dataapi" "$base/commonMain/kotlin/pl/mankevich/dataapi"
```

Confirm the source path exists before, and that no `.kt` remains under `$base/main` after.

- [ ] **Step 3: Remove the orphaned `src/main` tree**

```powershell
git rm sources/api/data_api/src/main/AndroidManifest.xml
Remove-Item -Recurse -Force sources/api/data_api/src/main
```

- [ ] **Step 4: Verify it compiles for common + desktop**

Run: `./gradlew.bat :data_api:compileKotlinDesktop`
Expected: BUILD SUCCESSFUL.

- [ ] **Step 5: Commit**

```bash
git add sources/api/data_api
git commit -m "refactor(data_api): migrate to KMP (commonMain), drop unused core dep"
```

---

## Task 5: Migrate `database_api` to KMP (first `expect/actual` seam)

DAO abstractions (`abstract class`/`interface`, **no Room annotations** — those are in `database_room`), `entity/*` data classes, `StorageProvider`, `Transaction`, `DaoBase`, and `WeakNotifier`. Everything moves to `commonMain` **except** that `WeakNotifier` uses `java.lang.ref.WeakReference`, which doesn't exist in `commonMain`. Introduce a tiny `expect class WeakRef<T : Any>` and platform actuals.

> Android and Desktop are both JVM and use an identical actual. The convention plugin's default source-set hierarchy gives no shared JVM parent for `androidMain`+`desktopMain`, so the JVM actual is intentionally duplicated across both (≈6 lines). This is simpler and lower-risk in a subagent-executed plan than wiring an intermediate `jvmShared` source set; a later cleanup can dedupe if desired.

**Files:**
- Modify: `sources/api/database_api/build.gradle.kts`
- Move: `sources/api/database_api/src/main/java/pl/mankevich/databaseapi/` → `sources/api/database_api/src/commonMain/kotlin/pl/mankevich/databaseapi/`
- Delete: `sources/api/database_api/src/main/AndroidManifest.xml`
- Modify: `…/src/commonMain/kotlin/pl/mankevich/databaseapi/dao/WeakNotifier.kt`
- Create: `…/src/commonMain/kotlin/pl/mankevich/databaseapi/dao/WeakRef.kt`
- Create: `…/src/androidMain/kotlin/pl/mankevich/databaseapi/dao/WeakRef.kt`
- Create: `…/src/desktopMain/kotlin/pl/mankevich/databaseapi/dao/WeakRef.kt`
- Create: `…/src/iosMain/kotlin/pl/mankevich/databaseapi/dao/WeakRef.kt`
- Create: `…/src/commonTest/kotlin/pl/mankevich/databaseapi/dao/WeakNotifierTest.kt`

- [ ] **Step 1: Replace the build file**

Overwrite `sources/api/database_api/build.gradle.kts` with:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
}

kotlin {
    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
```

(`Flow` in the DAOs comes from `coroutines-core` via the convention; no other `commonMain` deps. `database_api` has no `:model` dependency — its entities are its own types.)

- [ ] **Step 2: Move the package into `commonMain`**

```powershell
$base = "sources/api/database_api/src"
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich" | Out-Null
git mv "$base/main/java/pl/mankevich/databaseapi" "$base/commonMain/kotlin/pl/mankevich/databaseapi"
```

Confirm the source path exists before, and that no `.kt` remains under `$base/main` after.

- [ ] **Step 3: Remove the orphaned `src/main` tree**

```powershell
git rm sources/api/database_api/src/main/AndroidManifest.xml
Remove-Item -Recurse -Force sources/api/database_api/src/main
```

- [ ] **Step 4: Rewrite `WeakNotifier` to use `WeakRef` instead of `java.lang.ref`**

Overwrite `sources/api/database_api/src/commonMain/kotlin/pl/mankevich/databaseapi/dao/WeakNotifier.kt` with:

```kotlin
package pl.mankevich.databaseapi.dao

class WeakNotifier { //TODO think about moving to core or util module

    private val listeners = mutableListOf<WeakRef<() -> Unit>>()

    fun addListener(listener: () -> Unit) {
        listeners.add(WeakRef(listener))
    }

    fun notifyListeners() {
        val iterator = listeners.iterator()
        while (iterator.hasNext()) {
            val listener = iterator.next().get()
            if (listener == null) {
                iterator.remove()
            } else {
                listener.invoke()
            }
        }
    }
}
```

(Behaviour is unchanged from the original — weakly-held listeners, dead entries pruned on notify — only the weak-reference type is now multiplatform.)

- [ ] **Step 5: Create the `expect` declaration (commonMain)**

Create `sources/api/database_api/src/commonMain/kotlin/pl/mankevich/databaseapi/dao/WeakRef.kt`:

```kotlin
package pl.mankevich.databaseapi.dao

/**
 * Minimal multiplatform weak reference. Lets [WeakNotifier] hold listeners without preventing their
 * garbage collection. JVM (android + desktop) delegate to java.lang.ref.WeakReference; iOS uses
 * kotlin.native.ref.WeakReference.
 */
expect class WeakRef<T : Any>(referred: T) {
    fun get(): T?
}
```

- [ ] **Step 6: Create the JVM actual for Android**

Create `sources/api/database_api/src/androidMain/kotlin/pl/mankevich/databaseapi/dao/WeakRef.kt`:

```kotlin
package pl.mankevich.databaseapi.dao

import java.lang.ref.WeakReference

actual class WeakRef<T : Any> actual constructor(referred: T) {
    private val ref = WeakReference(referred)
    actual fun get(): T? = ref.get()
}
```

- [ ] **Step 7: Create the JVM actual for Desktop (identical to Android)**

Create `sources/api/database_api/src/desktopMain/kotlin/pl/mankevich/databaseapi/dao/WeakRef.kt`:

```kotlin
package pl.mankevich.databaseapi.dao

import java.lang.ref.WeakReference

actual class WeakRef<T : Any> actual constructor(referred: T) {
    private val ref = WeakReference(referred)
    actual fun get(): T? = ref.get()
}
```

- [ ] **Step 8: Create the native actual for iOS (compiled on macOS/CI only)**

Create `sources/api/database_api/src/iosMain/kotlin/pl/mankevich/databaseapi/dao/WeakRef.kt`:

```kotlin
package pl.mankevich.databaseapi.dao

import kotlin.native.ref.WeakReference

actual class WeakRef<T : Any> actual constructor(referred: T) {
    private val ref = WeakReference(referred)
    actual fun get(): T? = ref.value
}
```

(On Windows the iOS targets only *configure*; this file compiles on macOS/CI. Note native `WeakReference` exposes `.value`, not `.get()`.)

- [ ] **Step 9: Add a common test for `WeakNotifier`**

Create `sources/api/database_api/src/commonTest/kotlin/pl/mankevich/databaseapi/dao/WeakNotifierTest.kt`:

```kotlin
package pl.mankevich.databaseapi.dao

import kotlin.test.Test
import kotlin.test.assertEquals

class WeakNotifierTest {

    @Test
    fun notifyListeners_invokes_a_strongly_held_listener_each_time() {
        val notifier = WeakNotifier()
        var invocations = 0
        // Bind the listener to a local val so a strong reference keeps it alive across notify().
        val listener: () -> Unit = { invocations++ }
        notifier.addListener(listener)

        notifier.notifyListeners()
        notifier.notifyListeners()

        assertEquals(2, invocations)
    }
}
```

(Exercises the `WeakRef` actual end-to-end on the desktop JVM: `WeakRef.get()` must return the live referent. The `val` binding is required — an inline lambda could be collected before `notify`, making the test flaky.)

- [ ] **Step 10: Verify common+desktop, the Android actual, and the test**

Run each, expecting BUILD SUCCESSFUL:

```
./gradlew.bat :database_api:compileKotlinDesktop
./gradlew.bat :database_api:compileDebugKotlinAndroid
./gradlew.bat :database_api:desktopTest
```

- `compileKotlinDesktop` validates `commonMain` + the desktop `actual`.
- `compileDebugKotlinAndroid` validates the Android `actual` (the seam must satisfy both JVM source sets).
- `desktopTest` runs `WeakNotifierTest` (expect: 1 test passed).

- [ ] **Step 11: Commit**

```bash
git add sources/api/database_api
git commit -m "refactor(database_api): migrate to KMP with WeakRef expect/actual seam"
```

---

## Task 6: Prove the legacy Android app still assembles

The coexistence gate. Every consumer of these four modules is a legacy `com.android.library` impl: `data` → `data_api`/`database_api`/`remote_api`; `database_room` → `database_api`; `domain` → `domain_api`/`data_api`; `dependencies` → `domain_api`; `remote_retrofit` → `remote_api`. All must resolve the modules' **Android variant** (proven possible for `model` in Plan 01 with a bare `androidTarget()`).

**Files:** none (verification only).

- [ ] **Step 1: Assemble the legacy debug APK**

Run: `./gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL; an APK at `app/build/outputs/apk/debug/app-debug.apk`. (This also compiles each api module's Android variant, including `database_api`'s `androidMain` `WeakRef` actual, as consumed by `database_room`.)

This is a real Android build; allow a generous timeout (e.g. 600000 ms).

- [ ] **Step 2: If it fails with a variant-resolution error**

Only if Gradle reports it cannot choose a variant of one of these modules for an Android consumer, add `publishLibraryVariants` in `build-logic/src/main/java/scripts/kmp-module-convention.gradle.kts` (this fixes it for **all** shared modules at once) and re-run Step 1:

```kotlin
androidTarget {
    publishLibraryVariants("release", "debug")
}
```

If Step 1 fails for any other reason, STOP and report the full error — do not apply unrelated fixes.

- [ ] **Step 3: Commit any fix**

```bash
git add build-logic/src/main/java/scripts/kmp-module-convention.gradle.kts
git commit -m "build: publish android variants for legacy consumers"
```

(Skip this commit if Step 1 passed without changes — Plan 01 confirmed the bare `androidTarget()` resolves, so no change is expected here.)

---

## Done criteria for Plan 02

- [ ] `./gradlew.bat :app:assembleDebug` → BUILD SUCCESSFUL (legacy app intact).
- [ ] `./gradlew.bat :remote_api:compileKotlinDesktop` → BUILD SUCCESSFUL.
- [ ] `./gradlew.bat :domain_api:compileKotlinDesktop` → BUILD SUCCESSFUL.
- [ ] `./gradlew.bat :data_api:compileKotlinDesktop` → BUILD SUCCESSFUL.
- [ ] `./gradlew.bat :database_api:desktopTest` → 1 test passes.
- [ ] `./gradlew.bat :database_api:compileDebugKotlinAndroid` → BUILD SUCCESSFUL (both JVM actuals satisfy the `WeakRef` seam).
- [ ] All four modules' sources live under `src/commonMain/kotlin`; no `src/main` remains in any of them.
- [ ] `data_api` no longer depends on `:core`; `database_api`'s `WeakNotifier` no longer imports `java.lang.ref`.
- [ ] `kmp-module-convention` provides `kotlinx-coroutines-core` to `commonMain`.

Next: **Plan 03** adds the `-Pstack` switch infrastructure and the new plain-Ktor `remote_ktorfit` module (wired into `stack=kmp` only, `remote_retrofit` untouched), and adds `@Serializable`/`@SerialName` to the `remote_api` DTOs that the Ktor stack consumes.
