# KMP Migration — Plan 04: DI-agnostic impls (`core`/`data`/`domain`) + platform seams

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Convert `core`, `data`, and `domain` to Kotlin Multiplatform: move all implementation code (repositories, use cases, paging sources/mediators, mappers, utils) into `commonMain` as **plain, framework-free classes**, introduce the `expect/actual` seams for connectivity and logging, and keep the Dagger graph alive (relocated to each module's `androidMain`) so the legacy Android app still assembles at every commit.

**Architecture:** Dual-stack migration per [ADR 007 §3–§4](../../decisions/007-kmp-migration.md). `commonMain` cannot reference `javax.inject.*`, `dagger.*`, `android.util.Log`, or `java.net.*`, so every `@Inject`/`@AssistedInject`/`@Assisted` annotation is stripped and the assisted-inject factories become hand-written plain factory classes (ADR 007 §3). The Dagger wiring that used to live in these modules (`DispatchersModule`, `DataModule`/`DataComponent`, `DomainModule`/`DomainComponent`, plus the `@Dispatcher`/`@FeatureScope` qualifiers and `AndroidDependenciesProvider`/`Component`) is **moved to each module's `androidMain`** and rewritten from `@Binds`-over-`@Inject` to `@Provides` that construct the plain impls. This androidMain Dagger code is a **temporary shim** — Plan 07 deletes it and recreates the graph in `di_dagger`/`di_kotlininject`. The seams (`checkConnection`, `isNoConnectionError`, `Logger`) live in `core`.

**Tech Stack:** Gradle 8.12, Kotlin 2.1.10 (multiplatform), AGP 8.8.2, JVM toolchain 21, Dagger 2.53.1 (KSP, androidMain only), `androidx.paging:paging-common` 3.3.6 (KMP), `kotlinx-coroutines` 1.9.0. No `-Pstack` switch involved — `core`/`data`/`domain` are shared by both stacks. The legacy build (`./gradlew :app:assembleDebug`) must stay green throughout.

## Global Constraints

- **Legacy app stays green at every commit.** `./gradlew.bat :app:assembleDebug` is the primary regression gate after each module (Tasks 2, 3, 4 each end with it). No `-Pstack` is used in this plan.
- **`commonMain` is framework-free.** No `javax.inject.*`, no `dagger.*`, no `android.*`, no `java.*` in any `commonMain` file. Impls expose **plain constructors**; assisted factories become **plain factory classes**.
- **Dagger lives only in `androidMain`** of these modules for now (the `kmp-dagger-android-convention` adds it to `kspAndroid` + `androidMainImplementation` only). It is deleted in Plan 07.
- **Behaviour is preserved.** This is a refactor: no logic changes beyond the mechanical annotation strip, the three seams, and the `String.format` → `padStart` rewrite in `SeasonEpisodeExt`.
- **Package names are unchanged.** Files keep `pl.mankevich.core.*`, `pl.mankevich.data.*`, `pl.mankevich.domain.*`; only the source set (`commonMain` vs `androidMain`) and annotations change.
- **iOS source sets only configure on Windows** (`kotlin.native.ignoreDisabledTargets=true`, set in Plan 01); the iOS `actual`s compile on macOS/CI only.

---

## Plan series (this is Plan 04 of the migration)

| # | Plan | Delivers |
|---|---|---|
| 01 | Build foundation + `model` ✅ | KMP convention plugin; `model` multiplatform |
| 02 | Non-UI api layer ✅ | `domain_api`/`data_api`/`database_api`/`remote_api` → KMP; first `expect/actual` seam |
| 03 | `-Pstack` + `remote_ktorfit` ✅ | Stack switch; new plain-Ktor module (kmp stack only); `remote_retrofit` untouched |
| **04** | **DI-agnostic impls + seams** (this doc) | `core`/`data`/`domain` → KMP, strip DI annotations, `expect/actual` Log + connectivity; Dagger temporarily relocated to `androidMain` |
| 05 | Room → Room-KMP | `database_room` on `BundledSQLiteDriver`, `expect` db path |
| 06 | CMP UI | `core_ui` + `design_system` + feature `*_api` |
| 07 | DI wiring modules | `di_kotlininject` graph + relocate Dagger into `di_dagger` (deletes the Task 2–4 androidMain Dagger shims) |
| 08 | `composeApp` + Desktop/Android entry | shared `App()`, `-Pstack` wired into the app |
| 09 | iOS entry + Xcode project | CI/macOS only |
| 10 | Hardening | R8, CI matrix, deep links, material3-adaptive iOS check |

---

## Why the Dagger graph moves to `androidMain` now (and not into `di_dagger`)

`commonMain` can't carry `javax.inject`/`dagger` symbols, so the impls **must** be de-annotated to compile multiplatform. But `di_dagger` (the permanent home of the relocated graph) isn't created until Plan 07. The legacy app — `AppComponent.init()` — still calls `DataComponent.init(...)`, `DomainComponent.init(...)`, and `AndroidDependenciesComponent.init(...)` (see `app/src/main/java/pl/mankevich/rnm/di/AppComponent.kt`). To keep that chain compiling at every commit, this plan keeps those Dagger components **in the same packages** but in each module's `androidMain` source set, rewritten so they construct the now-plain impls via `@Provides`. Android consumers (the legacy app + features) resolve each KMP module's **android variant**, which includes `androidMain`, so nothing downstream changes. Plan 07 deletes these `androidMain/di/` shims and rebuilds the graph centrally.

This mirrors how Plan 03 used a temporary local `Endpoints.kt` copy rather than waiting for `core` to become KMP: a scoped, documented shim that the named later plan removes.

> **Deferrals from the [per-module checklist](../per-module-checklist.md) (kept here, not silently applied):**
> - The checklist's `core` row says `AndroidDependenciesProvider.provideContext(): Context` should be "delete[d] from common; replace[d] with `PlatformProvider`." This plan satisfies the *"out of `commonMain`"* half — `AndroidDependenciesProvider`/`AndroidDependenciesComponent` move to `core/androidMain` — but **defers the `PlatformProvider` redesign to Plan 07**, where the DI bootstrap (`AppComponent.init(context)` → per-stack `di_*`) is actually rebuilt. Introducing `PlatformProvider` now would mean redesigning the bootstrap twice. `Context` is already confined to `androidMain` after this plan, which is the multiplatform-correctness goal.
> - Likewise `DispatchersModule` (Dagger) moves to `core/androidMain` now, not into `di_*` — same temporary-shim reasoning. The plain `RnmDispatchers` enum is the only dispatcher symbol in `commonMain`.

---

## File structure (Plan 04)

**Build wiring:**
- Create: `build-logic/src/main/java/scripts/kmp-dagger-android-convention.gradle.kts` — adds Dagger to `androidMainImplementation` + `kspAndroid` only. Applied (temporarily) by `core`/`data`/`domain`.

**`core` (→ KMP):**
- Modify: `sources/base/core/build.gradle.kts`
- `commonMain` (moved/rewritten): `Constants.kt`, `paging/PagingSource.kt`, `util/KotlinExt.kt`, `util/SeasonEpisodeExt.kt` (drop `String.format`), `di/RnmDispatchers.kt` (split out of `Dispatcher.kt`).
- `commonMain` (new seams): `util/ConnectionCheckUtil.kt` (`expect`), `util/Logger.kt` (`expect`).
- `androidMain`: `di/Dispatcher.kt` (the `@Qualifier`), `di/FeatureScope.kt`, `di/DispatchersModule.kt`, `di/AndroidDependenciesProvider.kt`, `di/AndroidDependenciesComponent.kt`, `util/ConnectionCheckUtil.kt` (`actual`), `util/Logger.kt` (`actual`).
- `desktopMain`: `util/ConnectionCheckUtil.kt` (`actual`, = android), `util/Logger.kt` (`actual`, stdout).
- `iosMain`: `util/ConnectionCheckUtil.kt` (`actual`, placeholder), `util/Logger.kt` (`actual`, stdout).
- `commonTest`: `util/SeasonEpisodeExtTest.kt`.

**`data` (→ KMP):**
- Modify: `sources/base/data/build.gradle.kts`
- `commonMain` (de-annotated): all `repository/*`, `paging/**` (sources, mediators, creators → plain classes), `mapper/*` (move as-is).
- `commonMain` seam usage: `repository/CharacterRepositoryImpl.kt` + `EpisodeRepositoryImpl.kt` use `Logger` + `isNoConnectionError` instead of `Log` + `UnknownHostException`.
- `androidMain`: `di/DataModule.kt` (now `@Provides`), `di/DataComponent.kt` (unchanged shape, moved).

**`domain` (→ KMP):**
- Modify: `sources/base/domain/build.gradle.kts`
- `commonMain` (de-annotated): all `usecase/*`.
- `androidMain`: `di/DomainModule.kt` (now `@Provides`), `di/DomainComponent.kt` (moved).
- `commonTest`: `usecase/LoadCharactersByEpisodeIdUseCaseTest.kt`.

---

## Task 1: Add the `kmp-dagger-android-convention` plugin

A precompiled convention that applies the KSP plugin and wires Dagger **only** into the android target (`androidMainImplementation` + `kspAndroid`), leaving `commonMain`/`desktopMain`/`iosMain` Dagger-free. Applied by `core`/`data`/`domain` on top of `kmp-module-convention`. The KSP Gradle plugin is already on `build-logic`'s classpath (used by `dagger-convention`/`room-convention`), so no new `build-logic` dependency is needed.

**Files:**
- Create: `build-logic/src/main/java/scripts/kmp-dagger-android-convention.gradle.kts`

**Interfaces:**
- Produces: a plugin id `scripts.kmp-dagger-android-convention` that adds `libs.dagger.core` to `androidMainImplementation` and `libs.dagger.compiler` to `kspAndroid`.

- [ ] **Step 1: Create the convention plugin**

Create `build-logic/src/main/java/scripts/kmp-dagger-android-convention.gradle.kts`:

```kotlin
package scripts

import extensions.libs
import org.gradle.kotlin.dsl.dependencies

// TEMPORARY (Plan 04 → removed in Plan 07): wires Dagger into a KMP module's ANDROID target only,
// so commonMain/desktopMain/iosMain stay framework-free. Applied by core/data/domain alongside
// kmp-module-convention while the Dagger graph still lives in their androidMain source sets.
plugins {
    id("com.google.devtools.ksp")
}

dependencies {
    add("androidMainImplementation", libs.dagger.core)
    add("kspAndroid", libs.dagger.compiler)
}
```

- [ ] **Step 2: Verify `build-logic` compiles the new plugin**

Run: `./gradlew.bat help -q`
Expected: success. (`help` forces the included `build-logic` build to compile; a bad import or accessor fails here.)

> **KSP configuration-name note (resolve in Task 2 Step 8, the first android compile that runs Dagger):** `kspAndroid` is the aggregate KSP configuration name used by the project's own draft in [`convention-plugins.md` §6](../convention-plugins.md). On some KSP/AGP combinations the KMP android target instead exposes only the per-variant configurations `kspAndroidDebug`/`kspAndroidRelease`. If `:core:compileDebugKotlinAndroid` (Task 2 Step 8) fails with *"configuration 'kspAndroid' not found"* or the Dagger-generated `DaggerAndroidDependenciesComponent`/`DaggerDataComponent` is missing, change the dagger-compiler line in this plugin to target both variants and re-run:
>
> ```kotlin
> add("kspAndroidDebug", libs.dagger.compiler)
> add("kspAndroidRelease", libs.dagger.compiler)
> ```
>
> (The app only assembles `debug`, but the android library declares both build types, so both configurations exist.) Commit the adjustment with the Task 2 commit.

- [ ] **Step 3: Commit**

```bash
git add build-logic/src/main/java/scripts/kmp-dagger-android-convention.gradle.kts
git commit -m "build: add kmp-dagger-android-convention (Dagger on android target only)"
```

---

## Task 2: Migrate `core` to KMP (pure code + seams in common, Dagger/Android in androidMain)

`core` is the foundation every other module builds on. Its pure pieces (`Constants`, the `PagingSource` base, `KotlinExt`, `SeasonEpisodeExt`, the `RnmDispatchers` enum) move to `commonMain`; the connectivity + logging seams become `expect/actual`; and the Dagger/Android-bound DI files move to `androidMain` so legacy consumers keep resolving them.

**Files:**
- Modify: `sources/base/core/build.gradle.kts`
- Move: `sources/base/core/src/main/java/pl/mankevich/core/` → `sources/base/core/src/commonMain/kotlin/pl/mankevich/core/`
- Delete: `sources/base/core/src/main/AndroidManifest.xml`
- Relocate to `androidMain`: `di/AndroidDependenciesProvider.kt`, `di/AndroidDependenciesComponent.kt`, `di/DispatchersModule.kt`, `di/FeatureScope.kt`
- Split: `di/Dispatcher.kt` → `commonMain/di/RnmDispatchers.kt` (enum) + `androidMain/di/Dispatcher.kt` (qualifier)
- Rewrite: `util/SeasonEpisodeExt.kt` (commonMain), `util/ConnectionCheckUtil.kt` (expect + actuals), create `util/Logger.kt` (expect + actuals)
- Create: `commonTest/.../util/SeasonEpisodeExtTest.kt`

**Interfaces:**
- Produces (commonMain): `enum class RnmDispatchers { Default, IO }`; `suspend fun checkConnection(dispatcher: CoroutineDispatcher): Boolean`; `fun isNoConnectionError(throwable: Throwable): Boolean`; `object Logger { fun warn(tag: String, message: String) }`; `abstract class PagingSource<Value : Any>`; unchanged `Constants`/`KotlinExt`/`SeasonEpisodeExt` symbols.
- Produces (androidMain, for legacy Dagger): `@Dispatcher(rnmDispatcher: RnmDispatchers)` qualifier, `@FeatureScope`, `object DispatchersModule`, `interface AndroidDependenciesProvider`, `AndroidDependenciesComponent`.

- [ ] **Step 1: Replace the build file**

Overwrite `sources/base/core/build.gradle.kts`:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-dagger-android-convention") // TEMPORARY: androidMain Dagger shim, removed in Plan 07
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.androidx.paging.common)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
```

(`androidx.paging.runtime` → `androidx.paging.common`: the `PagingSource` base only needs `paging-common`. `coroutines-core` comes from the convention.)

- [ ] **Step 2: Move the whole package into `commonMain`**

Run (PowerShell, from repo root):

```powershell
$base = "sources/base/core/src"
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich" | Out-Null
git mv "$base/main/java/pl/mankevich/core" "$base/commonMain/kotlin/pl/mankevich/core"
git rm "$base/main/AndroidManifest.xml"
Remove-Item -Recurse -Force "$base/main"
```

Confirm `$base/commonMain/kotlin/pl/mankevich/core` now holds `Constants.kt`, `di/`, `paging/`, `util/`; no `.kt` remains under `$base/main`.

- [ ] **Step 3: Relocate the Dagger/Android DI files to `androidMain`**

These reference `dagger.*`/`android.content.Context` and can't live in `commonMain`. Run (PowerShell):

```powershell
$cm = "sources/base/core/src/commonMain/kotlin/pl/mankevich/core/di"
$am = "sources/base/core/src/androidMain/kotlin/pl/mankevich/core/di"
New-Item -ItemType Directory -Force $am | Out-Null
"AndroidDependenciesProvider","AndroidDependenciesComponent","DispatchersModule","FeatureScope" | ForEach-Object {
    git mv "$cm/$_.kt" "$am/$_.kt"
}
```

- [ ] **Step 4: Split `Dispatcher.kt` — enum to commonMain, qualifier to androidMain**

The file currently holds both the `@Dispatcher` `javax.inject` qualifier (Dagger-only) and the `RnmDispatchers` enum (needed in `commonMain`). Split them.

First create the commonMain enum at `sources/base/core/src/commonMain/kotlin/pl/mankevich/core/di/RnmDispatchers.kt`:

```kotlin
package pl.mankevich.core.di

enum class RnmDispatchers {
    Default,
    IO,
}
```

Then move the old `Dispatcher.kt` to androidMain and reduce it to just the qualifier. Run (PowerShell):

```powershell
$cm = "sources/base/core/src/commonMain/kotlin/pl/mankevich/core/di"
$am = "sources/base/core/src/androidMain/kotlin/pl/mankevich/core/di"
git mv "$cm/Dispatcher.kt" "$am/Dispatcher.kt"
```

Then overwrite `sources/base/core/src/androidMain/kotlin/pl/mankevich/core/di/Dispatcher.kt`:

```kotlin
package pl.mankevich.core.di

import javax.inject.Qualifier
import kotlin.annotation.AnnotationRetention.RUNTIME

@Qualifier
@Retention(RUNTIME)
annotation class Dispatcher(val rnmDispatcher: RnmDispatchers)
```

(The qualifier references `RnmDispatchers` from `commonMain` — visible to the android variant.)

- [ ] **Step 5: Rewrite `SeasonEpisodeExt` to drop the JVM-only `String.format`**

`"S%02d".format(...)` is a JVM extension absent from `commonMain`. Replace it with multiplatform `padStart`. Overwrite `sources/base/core/src/commonMain/kotlin/pl/mankevich/core/util/SeasonEpisodeExt.kt`:

```kotlin
package pl.mankevich.core.util

// Format the season and episode as "SxxExx"
fun formatSeasonAndEpisode(season: Int?, episode: Int?): String? {
    if (season == null && episode == null) {
        return null
    }
    val seasonStr = if (season != null && season >= 0) "S" + season.toString().padStart(2, '0') else ""
    val episodeStr = if (episode != null && episode >= 0) "E" + episode.toString().padStart(2, '0') else ""
    return seasonStr + episodeStr
}

fun String?.extractSeason(): Int? {
    if (this == null) {
        return null
    }
    val regex = "S(\\d{2})".toRegex()
    val matchResult = regex.find(this)
    return matchResult?.groupValues[1]?.toInt()
}

fun String?.extractEpisode(): Int? {
    if (this == null) {
        return null
    }
    val regex = "E(\\d{2})".toRegex()
    val matchResult = regex.find(this)
    return matchResult?.groupValues[1]?.toInt()
}
```

(`padStart(2, '0')` reproduces `%02d` for the guarded non-negative inputs: `1` → `"01"`, `12` → `"12"`, `123` → `"123"`. `Regex`/`groupValues` are already multiplatform.)

- [ ] **Step 6: Make `checkConnection` (+ a new `isNoConnectionError`) an `expect/actual` seam**

`checkConnection` uses `java.net.Socket`; the repositories also catch `java.net.UnknownHostException`, which `commonMain` can't name. Provide both as seams. Overwrite the moved `sources/base/core/src/commonMain/kotlin/pl/mankevich/core/util/ConnectionCheckUtil.kt` with the `expect` declarations:

```kotlin
package pl.mankevich.core.util

import kotlinx.coroutines.CoroutineDispatcher

/** True when the device currently has network connectivity. */
expect suspend fun checkConnection(dispatcher: CoroutineDispatcher): Boolean

/**
 * True when [throwable] indicates the device has no network connectivity, so a caller may safely
 * swallow it (offline-first). Replaces the legacy `catch (UnknownHostException)` in the repositories.
 */
expect fun isNoConnectionError(throwable: Throwable): Boolean
```

Create the JVM `actual` for android at `sources/base/core/src/androidMain/kotlin/pl/mankevich/core/util/ConnectionCheckUtil.kt`:

```kotlin
package pl.mankevich.core.util

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import java.net.UnknownHostException

actual suspend fun checkConnection(dispatcher: CoroutineDispatcher): Boolean {
    return withContext(dispatcher) {
        try {
            val timeoutMs = 1500
            val sock = Socket()
            val sockAddress: SocketAddress = InetSocketAddress("8.8.8.8", 53)

            sock.connect(sockAddress, timeoutMs)
            sock.close()

            true
        } catch (e: IOException) {
            false
        }
    }
}

actual fun isNoConnectionError(throwable: Throwable): Boolean = throwable is UnknownHostException
```

Create the identical JVM `actual` for desktop at `sources/base/core/src/desktopMain/kotlin/pl/mankevich/core/util/ConnectionCheckUtil.kt`:

```kotlin
package pl.mankevich.core.util

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketAddress
import java.net.UnknownHostException

actual suspend fun checkConnection(dispatcher: CoroutineDispatcher): Boolean {
    return withContext(dispatcher) {
        try {
            val timeoutMs = 1500
            val sock = Socket()
            val sockAddress: SocketAddress = InetSocketAddress("8.8.8.8", 53)

            sock.connect(sockAddress, timeoutMs)
            sock.close()

            true
        } catch (e: IOException) {
            false
        }
    }
}

actual fun isNoConnectionError(throwable: Throwable): Boolean = throwable is UnknownHostException
```

(Android + Desktop share the JVM Socket implementation; the convention's default hierarchy gives no shared JVM parent, so the ~20 lines are intentionally duplicated — same trade as Plan 02's `WeakRef`.)

Create the iOS `actual` (placeholder; compiled on macOS/CI only) at `sources/base/core/src/iosMain/kotlin/pl/mankevich/core/util/ConnectionCheckUtil.kt`:

```kotlin
package pl.mankevich.core.util

import kotlinx.coroutines.CoroutineDispatcher

// Placeholder until the kmp app entry (Plan 08+). iOS connectivity (NWPathMonitor) is wired then;
// until then assume online so the offline-first flows attempt the network. Ktor surfaces its own
// connectivity exceptions, which isNoConnectionError() will need to recognise in a later plan.
actual suspend fun checkConnection(dispatcher: CoroutineDispatcher): Boolean = true

actual fun isNoConnectionError(throwable: Throwable): Boolean = false
```

- [ ] **Step 7: Add the `Logger` seam (replaces `android.util.Log`)**

Create the `expect` at `sources/base/core/src/commonMain/kotlin/pl/mankevich/core/util/Logger.kt`:

```kotlin
package pl.mankevich.core.util

/** Minimal multiplatform logging seam. Android → Logcat; desktop/iOS → stdout. */
expect object Logger {
    fun warn(tag: String, message: String)
}
```

Create the android `actual` at `sources/base/core/src/androidMain/kotlin/pl/mankevich/core/util/Logger.kt`:

```kotlin
package pl.mankevich.core.util

import android.util.Log

actual object Logger {
    actual fun warn(tag: String, message: String) {
        Log.w(tag, message)
    }
}
```

Create the desktop `actual` at `sources/base/core/src/desktopMain/kotlin/pl/mankevich/core/util/Logger.kt`:

```kotlin
package pl.mankevich.core.util

actual object Logger {
    actual fun warn(tag: String, message: String) {
        println("W/$tag: $message")
    }
}
```

Create the iOS `actual` (stdout; `println` routes to NSLog on Kotlin/Native) at `sources/base/core/src/iosMain/kotlin/pl/mankevich/core/util/Logger.kt`:

```kotlin
package pl.mankevich.core.util

actual object Logger {
    actual fun warn(tag: String, message: String) {
        println("W/$tag: $message")
    }
}
```

- [ ] **Step 8: Verify `core` compiles for common + desktop and the android variant**

Run, expecting BUILD SUCCESSFUL for both:

```
./gradlew.bat :core:compileKotlinDesktop
./gradlew.bat :core:compileDebugKotlinAndroid
```

- `compileKotlinDesktop` validates `commonMain` + the desktop `actual`s (connectivity, logger) and the `SeasonEpisodeExt` rewrite.
- `compileDebugKotlinAndroid` validates the `androidMain` Dagger/Android files (`Dispatcher`, `FeatureScope`, `DispatchersModule`, `AndroidDependenciesComponent`) and the android `actual`s — i.e. KSP/Dagger runs over `androidMain` only.

- [ ] **Step 9: Add a common test for the `SeasonEpisodeExt` rewrite**

Create `sources/base/core/src/commonTest/kotlin/pl/mankevich/core/util/SeasonEpisodeExtTest.kt`:

```kotlin
package pl.mankevich.core.util

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SeasonEpisodeExtTest {

    @Test
    fun formatSeasonAndEpisode_pads_to_two_digits() {
        assertEquals("S01E01", formatSeasonAndEpisode(1, 1))
        assertEquals("S12E34", formatSeasonAndEpisode(12, 34))
    }

    @Test
    fun formatSeasonAndEpisode_includes_only_present_parts() {
        assertEquals("S03", formatSeasonAndEpisode(3, null))
        assertEquals("E07", formatSeasonAndEpisode(null, 7))
        assertNull(formatSeasonAndEpisode(null, null))
    }

    @Test
    fun extract_reads_back_the_formatted_string() {
        assertEquals(2, "S02E05".extractSeason())
        assertEquals(5, "S02E05".extractEpisode())
        assertNull(null.extractSeason())
    }
}
```

- [ ] **Step 10: Run the test on the desktop target**

Run: `./gradlew.bat :core:desktopTest`
Expected: BUILD SUCCESSFUL; 3 tests pass.

- [ ] **Step 11: Verify the legacy Android app still assembles**

Run: `./gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL; APK at `app/build/outputs/apk/debug/app-debug.apk`. (`data`/`domain`/features are unchanged and still resolve `core`'s android variant: `@Dispatcher`, `@FeatureScope`, `DispatchersModule`, `AndroidDependenciesComponent` are all still in package `pl.mankevich.core.di`, now in `androidMain`.)

This is a real Android build; allow a generous timeout (e.g. 600000 ms). If Gradle reports it cannot choose a variant of `:core` for an Android consumer, add `publishLibraryVariants("release", "debug")` inside `androidTarget { }` in `build-logic/src/main/java/scripts/kmp-module-convention.gradle.kts` and re-run (Plans 01–02 did not need this, so none is expected). If it fails for any other reason, STOP and report the full error.

- [ ] **Step 12: Commit**

```bash
git add sources/base/core build-logic
git commit -m "refactor(core): migrate to KMP — common pure code + Log/connectivity seams, Dagger in androidMain"
```

---

## Task 3: Migrate `data` to KMP (plain impls/factories in common, Dagger `@Provides` in androidMain)

The heaviest task: strip `@Inject`/`@AssistedInject`/`@Assisted` from every repository, paging source, remote mediator, and creator, turning the assisted factories into plain factory classes; swap `android.util.Log`/`UnknownHostException` for the `core` seams; move everything to `commonMain`; and relocate `DataModule`/`DataComponent` to `androidMain`, rewriting `DataModule` from `@Binds` to `@Provides` that hand-wire the plain impls.

**Files:**
- Modify: `sources/base/data/build.gradle.kts`
- Move: `sources/base/data/src/main/java/pl/mankevich/data/` → `sources/base/data/src/commonMain/kotlin/pl/mankevich/data/`
- Delete: `sources/base/data/src/main/AndroidManifest.xml`
- Rewrite (commonMain): `repository/CharacterRepositoryImpl.kt`, `repository/EpisodeRepositoryImpl.kt`, `repository/LocationRepositoryImpl.kt`, `repository/NetworkManager.kt`, and all 6 `paging/{character,episode,location}/*Creator.kt`, `*PagingSourceOnline.kt`, `*PagingSourceOffline.kt`, `*RemoteMediator.kt`.
- Relocate to androidMain: `di/DataModule.kt` (→ `@Provides`), `di/DataComponent.kt` (moved unchanged).

**Interfaces:**
- Consumes (from Task 2): `pl.mankevich.core.util.Logger`, `pl.mankevich.core.util.isNoConnectionError`, `pl.mankevich.core.util.checkConnection`, `pl.mankevich.core.di.RnmDispatchers` (commonMain); `pl.mankevich.core.di.{Dispatcher, FeatureScope}` (androidMain).
- Produces (commonMain plain types consumed by androidMain `DataModule`): `NetworkManager(dispatcher)`; per entity `XPagingSourceCreator(online, offline)`, `XPagingSourceCreatorOnline(dao, transaction)`, `XPagingSourceCreatorOffline(dao, transaction)`, `XRemoteMediatorCreator(online)`, `XRemoteMediatorCreatorOnline(transaction, dao, relationsDao, api)`, `XRepositoryImpl(...)`.
- Produces (androidMain): `object DataModule` (`@Provides`), `DataComponent` (`DataProvider`).

- [ ] **Step 1: Replace the build file**

Overwrite `sources/base/data/build.gradle.kts`:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-dagger-android-convention") // TEMPORARY: androidMain Dagger shim, removed in Plan 07
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=androidx.paging.ExperimentalPagingApi",
        )
    }
    sourceSets {
        commonMain.dependencies {
            api(project(":data_api"))
            implementation(project(":core"))
            implementation(project(":database_api"))
            implementation(project(":remote_api"))
            implementation(libs.androidx.paging.common)
        }
    }
}
```

(`paging.runtime` → `paging.common`; `Pager`, `PagingConfig`, `InvalidatingPagingSourceFactory`, `RemoteMediator`, `PagingState`, `LoadType` are all in `paging-common`. The opt-ins move from the old `compilerOptions.freeCompilerArgs = listOf(...)` to the MPP-wide `compilerOptions { }` block.)

- [ ] **Step 2: Move the whole package into `commonMain`**

```powershell
$base = "sources/base/data/src"
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich" | Out-Null
git mv "$base/main/java/pl/mankevich/data" "$base/commonMain/kotlin/pl/mankevich/data"
git rm "$base/main/AndroidManifest.xml"
Remove-Item -Recurse -Force "$base/main"
```

Confirm no `.kt` remains under `$base/main`. The `mapper/*` files are pure (no annotations) and need no edits — they ride along.

- [ ] **Step 3: De-annotate the character paging sources**

Overwrite `…/data/paging/character/CharacterPagingSourceOnline.kt` (drop `dagger.assisted.*`, plain constructor):

```kotlin
package pl.mankevich.data.paging.character

import pl.mankevich.core.paging.PagingSource
import pl.mankevich.data.mapper.mapToCharacter
import pl.mankevich.data.mapper.mapToEntity
import pl.mankevich.model.Character
import pl.mankevich.model.CharacterFilter
import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.Transaction

class CharacterPagingSourceOnline(
    private val characterDao: CharacterDao,
    private val transaction: Transaction,
    private val characterFilter: CharacterFilter,
) : PagingSource<Character>() {

    override suspend fun getCount(): Int {
        return characterDao.getPageKeysCount(characterFilter.mapToEntity())
    }

    override suspend fun getData(limit: Int, offset: Int): List<Character> {
        val characterIds = characterDao.getCharacterIds(
            characterFilter.mapToEntity(),
            limit,
            offset
        )
        return characterDao.getCharactersByIds(characterIds).map { it.mapToCharacter() }
    }

    override suspend fun <R> withTransaction(block: suspend () -> R): R =
        transaction(block)
}
```

Overwrite `…/data/paging/character/CharacterPagingSourceOffline.kt`:

```kotlin
package pl.mankevich.data.paging.character

import pl.mankevich.core.paging.PagingSource
import pl.mankevich.data.mapper.mapToCharacter
import pl.mankevich.data.mapper.mapToEntity
import pl.mankevich.model.Character
import pl.mankevich.model.CharacterFilter
import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.Transaction

class CharacterPagingSourceOffline(
    private val characterDao: CharacterDao,
    private val transaction: Transaction,
    private val characterFilter: CharacterFilter,
) : PagingSource<Character>() {

    override suspend fun getCount(): Int {
        return characterDao.getCharactersCount(characterFilter.mapToEntity())
    }

    override suspend fun getData(limit: Int, offset: Int): List<Character> {
        return characterDao.getCharactersList(
            characterFilter.mapToEntity(),
            limit,
            offset
        ).map { it.mapToCharacter() }
    }

    override suspend fun <R> withTransaction(block: suspend () -> R): R =
        transaction(block)
}
```

- [ ] **Step 4: Replace the character `@AssistedFactory` interfaces with plain factory classes**

Overwrite `…/data/paging/character/CharacterPagingSourceCreator.kt` (the two `@AssistedFactory` interfaces become plain classes holding the non-assisted deps):

```kotlin
package pl.mankevich.data.paging.character

import pl.mankevich.core.paging.PagingSource
import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.Character
import pl.mankevich.model.CharacterFilter

class CharacterPagingSourceCreator(
    private val characterPagingSourceCreatorOnline: CharacterPagingSourceCreatorOnline,
    private val characterPagingSourceCreatorOffline: CharacterPagingSourceCreatorOffline,
) {

    fun create(isOnline: Boolean, characterFilter: CharacterFilter): PagingSource<Character> {
        return if (isOnline) {
            characterPagingSourceCreatorOnline.create(characterFilter)
        } else {
            characterPagingSourceCreatorOffline.create(characterFilter)
        }
    }
}

class CharacterPagingSourceCreatorOnline(
    private val characterDao: CharacterDao,
    private val transaction: Transaction,
) {
    fun create(characterFilter: CharacterFilter): CharacterPagingSourceOnline =
        CharacterPagingSourceOnline(characterDao, transaction, characterFilter)
}

class CharacterPagingSourceCreatorOffline(
    private val characterDao: CharacterDao,
    private val transaction: Transaction,
) {
    fun create(characterFilter: CharacterFilter): CharacterPagingSourceOffline =
        CharacterPagingSourceOffline(characterDao, transaction, characterFilter)
}
```

- [ ] **Step 5: De-annotate the character remote mediator + its creator**

Overwrite `…/data/paging/character/CharacterRemoteMediator.kt` — drop `dagger.assisted.*`, plain constructor (body unchanged):

```kotlin
package pl.mankevich.data.paging.character

import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import pl.mankevich.data.mapper.mapToCharacterDto
import pl.mankevich.data.mapper.mapToEntity
import pl.mankevich.data.mapper.mapToQuery
import pl.mankevich.model.Character
import pl.mankevich.model.CharacterFilter
import pl.mankevich.remoteapi.api.CharacterApi
import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.databaseapi.entity.CharacterPageKeyEntity

class CharacterRemoteMediator(
    private val transaction: Transaction,
    private val characterDao: CharacterDao,
    private val relationsDao: RelationsDao,
    private val characterApi: CharacterApi,
    private val characterFilter: CharacterFilter,
) : RemoteMediator<Int, Character>() {

    override suspend fun load(
        loadType: LoadType,
        state: PagingState<Int, Character>
    ): MediatorResult {
        return try {
            val currentPage = when (loadType) {
                LoadType.REFRESH -> {
                    1
                }

                LoadType.PREPEND -> {
                    val remoteKey = state.firstItemOrNull()?.let {
                        characterDao.getPageKey(it.id, characterFilter.mapToEntity())
                    }
                    remoteKey?.previousPageKey ?: return MediatorResult.Success(remoteKey != null)
                }

                LoadType.APPEND -> {
                    val remoteKey = state.lastItemOrNull()?.let {
                        characterDao.getPageKey(it.id, characterFilter.mapToEntity())
                    }
                    remoteKey?.nextPageKey ?: return MediatorResult.Success(remoteKey != null)
                }
            }

            val charactersListResponse = characterApi.fetchCharactersList(
                page = currentPage,
                filter = characterFilter.mapToQuery()
            )
            val responseInfo = charactersListResponse.info

            val idPageKeys = charactersListResponse.charactersResponse.map {
                CharacterPageKeyEntity(
                    characterId = it.id,
                    filter = characterFilter.mapToEntity(),
                    value = currentPage,
                    previousPageKey = responseInfo.prev,
                    nextPageKey = responseInfo.next
                )
            }

            transaction {
                val characters = charactersListResponse.charactersResponse.map { characterResponse ->
                    relationsDao.insertCharacterEpisodes(characterResponse.id, characterResponse.episodeIds)
                    characterResponse.mapToCharacterDto()
                }

                characterDao.insertPageKeysList(idPageKeys)
                characterDao.insertCharactersList(characters)
            }
            MediatorResult.Success(endOfPaginationReached = responseInfo.next == null)
        } catch (e: Exception) {
            e.printStackTrace()
            return MediatorResult.Error(e)
        }
    }
}
```

Overwrite `…/data/paging/character/CharacterRemoteMediatorCreator.kt` (the `@AssistedFactory` interface becomes a plain `…Online` class):

```kotlin
package pl.mankevich.data.paging.character

import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.CharacterFilter
import pl.mankevich.remoteapi.api.CharacterApi

class CharacterRemoteMediatorCreator(
    private val characterRemoteMediatorCreatorOnline: CharacterRemoteMediatorCreatorOnline,
) {

    fun create(isOnline: Boolean, characterFilter: CharacterFilter): CharacterRemoteMediator? {
        return if (isOnline) {
            characterRemoteMediatorCreatorOnline.create(characterFilter)
        } else {
            null
        }
    }
}

class CharacterRemoteMediatorCreatorOnline(
    private val transaction: Transaction,
    private val characterDao: CharacterDao,
    private val relationsDao: RelationsDao,
    private val characterApi: CharacterApi,
) {
    fun create(characterFilter: CharacterFilter): CharacterRemoteMediator =
        CharacterRemoteMediator(transaction, characterDao, relationsDao, characterApi, characterFilter)
}
```

- [ ] **Step 6: De-annotate the episode paging classes**

Overwrite `…/data/paging/episode/EpisodePagingSourceOnline.kt`:

```kotlin
package pl.mankevich.data.paging.episode

import pl.mankevich.core.paging.PagingSource
import pl.mankevich.data.mapper.mapToEntity
import pl.mankevich.data.mapper.mapToEpisode
import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.Episode
import pl.mankevich.model.EpisodeFilter

class EpisodePagingSourceOnline(
    private val episodeDao: EpisodeDao,
    private val transaction: Transaction,
    private val episodeFilter: EpisodeFilter,
) : PagingSource<Episode>() {

    override suspend fun getCount(): Int {
        return episodeDao.getPageKeysCount(episodeFilter.mapToEntity())
    }

    override suspend fun getData(limit: Int, offset: Int): List<Episode> {
        val episodeIds = episodeDao.getEpisodeIds(
            episodeFilter.mapToEntity(),
            limit,
            offset
        )
        return episodeDao.getEpisodesByIds(episodeIds).map { it.mapToEpisode() }
    }

    override suspend fun <R> withTransaction(block: suspend () -> R): R =
        transaction(block)
}
```

Overwrite `…/data/paging/episode/EpisodePagingSourceOffline.kt` (drop `dagger.assisted.*`, plain constructor; body unchanged):

```kotlin
package pl.mankevich.data.paging.episode

import pl.mankevich.core.paging.PagingSource
import pl.mankevich.data.mapper.mapToEntity
import pl.mankevich.data.mapper.mapToEpisode
import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.Episode
import pl.mankevich.model.EpisodeFilter

class EpisodePagingSourceOffline(
    private val episodeDao: EpisodeDao,
    private val transaction: Transaction,
    private val episodeFilter: EpisodeFilter,
) : PagingSource<Episode>() {

    override suspend fun getCount(): Int {
        return episodeDao.getEpisodesCount(episodeFilter.mapToEntity())
    }

    override suspend fun getData(limit: Int, offset: Int): List<Episode> {
        return episodeDao.getEpisodesList(
            episodeFilter.mapToEntity(),
            limit,
            offset
        ).map { it.mapToEpisode() }
    }

    override suspend fun <R> withTransaction(block: suspend () -> R): R =
        transaction(block)
}
```

Overwrite `…/data/paging/episode/EpisodePagingSourceCreator.kt`:

```kotlin
package pl.mankevich.data.paging.episode

import pl.mankevich.core.paging.PagingSource
import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.Episode
import pl.mankevich.model.EpisodeFilter

class EpisodePagingSourceCreator(
    private val episodePagingSourceCreatorOnline: EpisodePagingSourceCreatorOnline,
    private val episodePagingSourceCreatorOffline: EpisodePagingSourceCreatorOffline,
) {

    fun create(isOnline: Boolean, episodeFilter: EpisodeFilter): PagingSource<Episode> {
        return if (isOnline) {
            episodePagingSourceCreatorOnline.create(episodeFilter)
        } else {
            episodePagingSourceCreatorOffline.create(episodeFilter)
        }
    }
}

class EpisodePagingSourceCreatorOnline(
    private val episodeDao: EpisodeDao,
    private val transaction: Transaction,
) {
    fun create(episodeFilter: EpisodeFilter): EpisodePagingSourceOnline =
        EpisodePagingSourceOnline(episodeDao, transaction, episodeFilter)
}

class EpisodePagingSourceCreatorOffline(
    private val episodeDao: EpisodeDao,
    private val transaction: Transaction,
) {
    fun create(episodeFilter: EpisodeFilter): EpisodePagingSourceOffline =
        EpisodePagingSourceOffline(episodeDao, transaction, episodeFilter)
}
```

Overwrite `…/data/paging/episode/EpisodeRemoteMediator.kt` — drop `dagger.assisted.*` (the import `androidx.paging.RemoteMediator.MediatorResult` stays), plain constructor:

```kotlin
package pl.mankevich.data.paging.episode

import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import androidx.paging.RemoteMediator.MediatorResult
import pl.mankevich.data.mapper.mapToEpisodeDto
import pl.mankevich.data.mapper.mapToEntity
import pl.mankevich.data.mapper.mapToQuery
import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.databaseapi.entity.EpisodePageKeyEntity
import pl.mankevich.model.Episode
import pl.mankevich.model.EpisodeFilter
import pl.mankevich.remoteapi.api.EpisodeApi

class EpisodeRemoteMediator(
    private val transaction: Transaction,
    private val episodeDao: EpisodeDao,
    private val relationsDao: RelationsDao,
    private val episodeApi: EpisodeApi,
    private val episodeFilter: EpisodeFilter,
) : RemoteMediator<Int, Episode>() {

    override suspend fun load(
        loadType: LoadType,
        state: PagingState<Int, Episode>
    ): MediatorResult {
        return try {
            val currentPage = when (loadType) {
                LoadType.REFRESH -> {
                    1
                }

                LoadType.PREPEND -> {
                    val remoteKey = state.firstItemOrNull()?.let {
                        episodeDao.getPageKey(it.id, episodeFilter.mapToEntity())
                    }
                    remoteKey?.previousPageKey ?: return MediatorResult.Success(remoteKey != null)
                }

                LoadType.APPEND -> {
                    val remoteKey = state.lastItemOrNull()?.let {
                        episodeDao.getPageKey(it.id, episodeFilter.mapToEntity())
                    }
                    remoteKey?.nextPageKey ?: return MediatorResult.Success(remoteKey != null)
                }
            }

            val episodesListResponse = episodeApi.fetchEpisodesList(
                page = currentPage,
                filter = episodeFilter.mapToQuery()
            )
            val responseInfo = episodesListResponse.info

            val idPageKeys = episodesListResponse.episodesResponse.map {
                EpisodePageKeyEntity(
                    episodeId = it.id,
                    filter = episodeFilter.mapToEntity(),
                    value = currentPage,
                    previousPageKey = responseInfo.prev,
                    nextPageKey = responseInfo.next
                )
            }

            transaction {
                val episodes = episodesListResponse.episodesResponse.map { episodeResponse ->
                    relationsDao.insertEpisodeCharacters(episodeResponse.id, episodeResponse.characterIds)
                    episodeResponse.mapToEpisodeDto()
                }

                episodeDao.insertPageKeysList(idPageKeys)
                episodeDao.insertEpisodesList(episodes)
            }
            MediatorResult.Success(endOfPaginationReached = responseInfo.next == null)
        } catch (e: Exception) {
            e.printStackTrace()
            return MediatorResult.Error(e)
        }
    }
}
```

Overwrite `…/data/paging/episode/EpisodeRemoteMediatorCreator.kt`:

```kotlin
package pl.mankevich.data.paging.episode

import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.EpisodeFilter
import pl.mankevich.remoteapi.api.EpisodeApi

class EpisodeRemoteMediatorCreator(
    private val episodeRemoteMediatorCreatorOnline: EpisodeRemoteMediatorCreatorOnline,
) {

    fun create(isOnline: Boolean, episodeFilter: EpisodeFilter): EpisodeRemoteMediator? {
        return if (isOnline) {
            episodeRemoteMediatorCreatorOnline.create(episodeFilter)
        } else {
            null
        }
    }
}

class EpisodeRemoteMediatorCreatorOnline(
    private val transaction: Transaction,
    private val episodeDao: EpisodeDao,
    private val relationsDao: RelationsDao,
    private val episodeApi: EpisodeApi,
) {
    fun create(episodeFilter: EpisodeFilter): EpisodeRemoteMediator =
        EpisodeRemoteMediator(transaction, episodeDao, relationsDao, episodeApi, episodeFilter)
}
```

- [ ] **Step 7: De-annotate the location paging classes**

Overwrite `…/data/paging/location/LocationPagingSourceOnline.kt`:

```kotlin
package pl.mankevich.data.paging.location

import pl.mankevich.core.paging.PagingSource
import pl.mankevich.data.mapper.mapToLocation
import pl.mankevich.data.mapper.mapToEntity
import pl.mankevich.model.Location
import pl.mankevich.model.LocationFilter
import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.Transaction

class LocationPagingSourceOnline(
    private val locationDao: LocationDao,
    private val transaction: Transaction,
    private val locationFilter: LocationFilter,
) : PagingSource<Location>() {

    override suspend fun getCount(): Int {
        return locationDao.getPageKeysCount(locationFilter.mapToEntity())
    }

    override suspend fun getData(limit: Int, offset: Int): List<Location> {
        val locationIds = locationDao.getLocationIds(
            locationFilter.mapToEntity(),
            limit,
            offset
        )
        return locationDao.getLocationsByIds(locationIds).map { it.mapToLocation() }
    }

    override suspend fun <R> withTransaction(block: suspend () -> R): R =
        transaction(block)
}
```

Overwrite `…/data/paging/location/LocationPagingSourceOffline.kt` (drop `dagger.assisted.*`, plain constructor; body unchanged):

```kotlin
package pl.mankevich.data.paging.location

import pl.mankevich.core.paging.PagingSource
import pl.mankevich.data.mapper.mapToLocation
import pl.mankevich.data.mapper.mapToEntity
import pl.mankevich.model.Location
import pl.mankevich.model.LocationFilter
import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.Transaction

class LocationPagingSourceOffline(
    private val locationDao: LocationDao,
    private val transaction: Transaction,
    private val locationFilter: LocationFilter,
) : PagingSource<Location>() {

    override suspend fun getCount(): Int {
        return locationDao.getLocationsCount(locationFilter.mapToEntity())
    }

    override suspend fun getData(limit: Int, offset: Int): List<Location> {
        return locationDao.getLocationsList(
            locationFilter.mapToEntity(),
            limit,
            offset
        ).map { it.mapToLocation() }
    }

    override suspend fun <R> withTransaction(block: suspend () -> R): R =
        transaction(block)
}
```

Overwrite `…/data/paging/location/LocationPagingSourceCreator.kt`:

```kotlin
package pl.mankevich.data.paging.location

import pl.mankevich.core.paging.PagingSource
import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.Location
import pl.mankevich.model.LocationFilter

class LocationPagingSourceCreator(
    private val locationPagingSourceCreatorOnline: LocationPagingSourceCreatorOnline,
    private val locationPagingSourceCreatorOffline: LocationPagingSourceCreatorOffline,
) {

    fun create(isOnline: Boolean, locationFilter: LocationFilter): PagingSource<Location> {
        return if (isOnline) {
            locationPagingSourceCreatorOnline.create(locationFilter)
        } else {
            locationPagingSourceCreatorOffline.create(locationFilter)
        }
    }
}

class LocationPagingSourceCreatorOnline(
    private val locationDao: LocationDao,
    private val transaction: Transaction,
) {
    fun create(locationFilter: LocationFilter): LocationPagingSourceOnline =
        LocationPagingSourceOnline(locationDao, transaction, locationFilter)
}

class LocationPagingSourceCreatorOffline(
    private val locationDao: LocationDao,
    private val transaction: Transaction,
) {
    fun create(locationFilter: LocationFilter): LocationPagingSourceOffline =
        LocationPagingSourceOffline(locationDao, transaction, locationFilter)
}
```

Overwrite `…/data/paging/location/LocationRemoteMediator.kt` — drop `dagger.assisted.*`, plain constructor:

```kotlin
package pl.mankevich.data.paging.location

import androidx.paging.LoadType
import androidx.paging.PagingState
import androidx.paging.RemoteMediator
import androidx.paging.RemoteMediator.MediatorResult
import pl.mankevich.data.mapper.mapToLocationDto
import pl.mankevich.data.mapper.mapToEntity
import pl.mankevich.data.mapper.mapToQuery
import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.databaseapi.entity.LocationPageKeyEntity
import pl.mankevich.model.Location
import pl.mankevich.model.LocationFilter
import pl.mankevich.remoteapi.api.LocationApi

class LocationRemoteMediator(
    private val transaction: Transaction,
    private val locationDao: LocationDao,
    private val relationsDao: RelationsDao,
    private val locationApi: LocationApi,
    private val locationFilter: LocationFilter,
) : RemoteMediator<Int, Location>() {

    override suspend fun load(
        loadType: LoadType,
        state: PagingState<Int, Location>
    ): MediatorResult {
        return try {
            val currentPage = when (loadType) {
                LoadType.REFRESH -> {
                    1
                }

                LoadType.PREPEND -> {
                    val remoteKey = state.firstItemOrNull()?.let {
                        locationDao.getPageKey(it.id, locationFilter.mapToEntity())
                    }
                    remoteKey?.previousPageKey ?: return MediatorResult.Success(remoteKey != null)
                }

                LoadType.APPEND -> {
                    val remoteKey = state.lastItemOrNull()?.let {
                        locationDao.getPageKey(it.id, locationFilter.mapToEntity())
                    }
                    remoteKey?.nextPageKey ?: return MediatorResult.Success(remoteKey != null)
                }
            }

            val locationsListResponse = locationApi.fetchLocationsList(
                page = currentPage,
                filter = locationFilter.mapToQuery()
            )
            val responseInfo = locationsListResponse.info

            val idPageKeys = locationsListResponse.locationsResponse.map {
                LocationPageKeyEntity(
                    locationId = it.id,
                    filter = locationFilter.mapToEntity(),
                    value = currentPage,
                    previousPageKey = responseInfo.prev,
                    nextPageKey = responseInfo.next
                )
            }

            transaction {
                val locations = locationsListResponse.locationsResponse.map { locationResponse ->
                    relationsDao.insertLocationCharacters(locationResponse.id, locationResponse.residentIds)
                    locationResponse.mapToLocationDto()
                }

                locationDao.insertPageKeysList(idPageKeys)
                locationDao.insertLocationsList(locations)
            }
            MediatorResult.Success(endOfPaginationReached = responseInfo.next == null)
        } catch (e: Exception) {
            e.printStackTrace()
            return MediatorResult.Error(e)
        }
    }
}
```

Overwrite `…/data/paging/location/LocationRemoteMediatorCreator.kt`:

```kotlin
package pl.mankevich.data.paging.location

import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.LocationFilter
import pl.mankevich.remoteapi.api.LocationApi

class LocationRemoteMediatorCreator(
    private val locationRemoteMediatorCreatorOnline: LocationRemoteMediatorCreatorOnline,
) {

    fun create(isOnline: Boolean, locationFilter: LocationFilter): LocationRemoteMediator? {
        return if (isOnline) {
            locationRemoteMediatorCreatorOnline.create(locationFilter)
        } else {
            null
        }
    }
}

class LocationRemoteMediatorCreatorOnline(
    private val transaction: Transaction,
    private val locationDao: LocationDao,
    private val relationsDao: RelationsDao,
    private val locationApi: LocationApi,
) {
    fun create(locationFilter: LocationFilter): LocationRemoteMediator =
        LocationRemoteMediator(transaction, locationDao, relationsDao, locationApi, locationFilter)
}
```

- [ ] **Step 8: De-annotate `NetworkManager`**

Overwrite `…/data/repository/NetworkManager.kt` (drop `javax.inject` + the `@Dispatcher` qualifier; plain constructor):

```kotlin
package pl.mankevich.data.repository

import kotlinx.coroutines.CoroutineDispatcher
import pl.mankevich.core.util.checkConnection

class NetworkManager(
    private val dispatcher: CoroutineDispatcher,
) {

    suspend fun isOnline(): Boolean =
        checkConnection(dispatcher)
}
```

- [ ] **Step 9: De-annotate `CharacterRepositoryImpl` and apply the seams**

Overwrite `…/data/repository/CharacterRepositoryImpl.kt` — plain constructor (no `@Inject`/`@Dispatcher`), `Log` → `Logger`, `UnknownHostException` catch → `catch (Exception)` gated by `isNoConnectionError`:

```kotlin
package pl.mankevich.data.repository

import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingSourceFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import pl.mankevich.core.util.Logger
import pl.mankevich.core.util.isNoConnectionError
import pl.mankevich.data.mapper.mapToCharacter
import pl.mankevich.data.mapper.mapToCharacterDto
import pl.mankevich.data.paging.character.CharacterPagingSourceCreator
import pl.mankevich.data.paging.character.CharacterRemoteMediatorCreator
import pl.mankevich.dataapi.dto.CharacterDetailResultDto
import pl.mankevich.dataapi.dto.CharactersResultDto
import pl.mankevich.dataapi.repository.CharacterRepository
import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.Character
import pl.mankevich.model.CharacterFilter
import pl.mankevich.remoteapi.api.CharacterApi

class CharacterRepositoryImpl(
    private val characterApi: CharacterApi,
    private val characterDao: CharacterDao,
    private val relationsDao: RelationsDao,
    private val transaction: Transaction,
    private val characterPagingSourceCreator: CharacterPagingSourceCreator,
    private val characterRemoteMediatorCreator: CharacterRemoteMediatorCreator,
    private val networkManager: NetworkManager,
    private val dispatcher: CoroutineDispatcher,
) : CharacterRepository {

    private lateinit var onTableUpdateListener: () -> Unit

    override suspend fun getCharactersPageFlow(characterFilter: CharacterFilter): CharactersResultDto {
        val isOnline = networkManager.isOnline()
        val characterPagingSourceFactory = createPagingSourceFactory {
            characterPagingSourceCreator.create(isOnline, characterFilter)
        }

        val pager = Pager(
            config = PagingConfig(
                pageSize = ITEMS_PER_PAGE,
                initialLoadSize = ITEMS_PER_PAGE * 2,
                maxSize = 200
            ),
            remoteMediator = characterRemoteMediatorCreator.create(isOnline, characterFilter),
            pagingSourceFactory = characterPagingSourceFactory,
        )

        return CharactersResultDto(
            isOnline = isOnline,
            characters = pager.flow.flowOn(dispatcher)
        )
    }

    override fun getCharacterDetail(characterId: Int): Flow<CharacterDetailResultDto> {
        val fetchFlow = flow {
            emit(null)

            val isOnline = networkManager.isOnline()
            if (isOnline) {
                val characterResponse = characterApi.fetchCharacterById(characterId)
                characterDao.insertCharacter(characterResponse.mapToCharacterDto())
                relationsDao.insertCharacterEpisodes(characterId, characterResponse.episodeIds)
            }

            emit(isOnline)
        }

        val loadFlow = characterDao.getCharacterById(characterId)
            .distinctUntilChanged()
            .map {
                it?.mapToCharacter()
            }

        return loadFlow.combine(fetchFlow) { character, isOnline ->
            CharacterDetailResultDto(
                isOnline = isOnline,
                character = character,
            )
        }.flowOn(dispatcher)
    }

    private fun createPagingSourceFactory(
        pagingSourceFactory: () -> PagingSource<Int, Character>
    ): PagingSourceFactory<Int, Character> {
        val invalidatingPagingSourceFactory = InvalidatingPagingSourceFactory(pagingSourceFactory)

        onTableUpdateListener = { invalidatingPagingSourceFactory.invalidate() }
        characterDao.addTableUpdateWeakListener(onTableUpdateListener)

        return invalidatingPagingSourceFactory
    }

    override fun getCharactersByEpisodeId(episodeId: Int): Flow<List<Character>> {
        val characterIds = relationsDao.getCharacterIdsByEpisodeId(episodeId)
        return characterIds
            .distinctUntilChanged()
            .flatMapLatest { characterIds ->
                if (characterIds.isNotEmpty()) {
                    try {
                        val charactersListResponse = characterApi.fetchCharactersByIds(characterIds)
                        transaction {
                            characterDao.insertCharactersList(charactersListResponse.map { it.mapToCharacterDto() })
                            charactersListResponse.forEach { characterResponse ->
                                relationsDao.insertEpisodeCharacters(
                                    characterResponse.id,
                                    characterResponse.episodeIds
                                )
                            }
                        }
                    } catch (e: Exception) {
                        if (!isNoConnectionError(e)) throw e
                        // TODO use ConnectionManager in future and remove this error handling.
                        // Avoids throw of error if there is no internet access
                        Logger.warn("CharacterRepositoryImpl", "getCharactersByEpisodeId: $e")
                    }
                }

                characterDao.getCharactersFlowByIds(characterIds)
                    .distinctUntilChanged()
                    .map { list -> list.map { it.mapToCharacter() } }
            }.flowOn(dispatcher)
    }

    override fun getCharactersByLocationId(locationId: Int): Flow<List<Character>> {
        val episodeIdsFlow = relationsDao.getCharacterIdsByLocationId(locationId)
        return episodeIdsFlow
            .distinctUntilChanged()
            .flatMapLatest { characterIds ->
                if (characterIds.isNotEmpty()) {
                    try {
                        val charactersListResponse = characterApi.fetchCharactersByIds(characterIds)
                        transaction {
                            characterDao.insertCharactersList(charactersListResponse.map { it.mapToCharacterDto() })
                            charactersListResponse.forEach { characterResponse ->
                                relationsDao.insertEpisodeCharacters(
                                    characterResponse.id,
                                    characterResponse.episodeIds
                                )
                            }
                        }
                    } catch (e: Exception) {
                        if (!isNoConnectionError(e)) throw e
                        // TODO use ConnectionManager in future and remove this error handling
                        // Avoids throw of error if there is no internet access
                        Logger.warn("CharacterRepositoryImpl", "getCharactersByLocationId: $e")
                    }
                }

                characterDao.getCharactersFlowByIds(characterIds)
                    .distinctUntilChanged()
                    .map { list -> list.map { it.mapToCharacter() } }
            }.flowOn(dispatcher)
    }
}
```

(`catch (Exception)` + `if (!isNoConnectionError(e)) throw e` is behaviour-identical on Android — only `UnknownHostException` is swallowed, everything else rethrows — but is portable to `commonMain`.)

- [ ] **Step 10: De-annotate `EpisodeRepositoryImpl` and apply the seams**

Overwrite `…/data/repository/EpisodeRepositoryImpl.kt`:

```kotlin
package pl.mankevich.data.repository

import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingSourceFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import pl.mankevich.core.util.Logger
import pl.mankevich.core.util.isNoConnectionError
import pl.mankevich.data.mapper.mapToEpisode
import pl.mankevich.data.mapper.mapToEpisodeDto
import pl.mankevich.data.paging.episode.EpisodePagingSourceCreator
import pl.mankevich.data.paging.episode.EpisodeRemoteMediatorCreator
import pl.mankevich.dataapi.dto.EpisodeDetailResultDto
import pl.mankevich.dataapi.dto.EpisodesResultDto
import pl.mankevich.dataapi.repository.EpisodeRepository
import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.model.Episode
import pl.mankevich.model.EpisodeFilter
import pl.mankevich.remoteapi.api.EpisodeApi

class EpisodeRepositoryImpl(
    private val episodeApi: EpisodeApi,
    private val episodeDao: EpisodeDao,
    private val relationsDao: RelationsDao,
    private val transaction: Transaction,
    private val episodePagingSourceCreator: EpisodePagingSourceCreator,
    private val episodeRemoteMediatorCreator: EpisodeRemoteMediatorCreator,
    private val networkManager: NetworkManager,
    private val dispatcher: CoroutineDispatcher,
) : EpisodeRepository {

    private lateinit var onTableUpdateListener: () -> Unit

    override suspend fun getEpisodesPageFlow(episodeFilter: EpisodeFilter): EpisodesResultDto {
        val isOnline = networkManager.isOnline()
        val episodePagingSourceFactory = createPagingSourceFactory {
            episodePagingSourceCreator.create(isOnline, episodeFilter)
        }

        val pager = Pager(
            config = PagingConfig(
                pageSize = ITEMS_PER_PAGE,
                initialLoadSize = ITEMS_PER_PAGE * 2,
                maxSize = 200
            ),
            remoteMediator = episodeRemoteMediatorCreator.create(isOnline, episodeFilter),
            pagingSourceFactory = episodePagingSourceFactory,
        )

        return EpisodesResultDto(
            isOnline = isOnline,
            episodes = pager.flow.flowOn(dispatcher)
        )
    }

    override fun getEpisodeDetail(episodeId: Int): Flow<EpisodeDetailResultDto> {
        val fetchFlow = flow {
            emit(null)

            val isOnline = networkManager.isOnline()
            if (isOnline) {
                val episodeResponse = episodeApi.fetchEpisodeById(episodeId)
                episodeDao.insertEpisode(episodeResponse.mapToEpisodeDto())
                relationsDao.insertEpisodeCharacters(episodeId, episodeResponse.characterIds)
            }

            emit(isOnline)
        }

        val loadFlow = episodeDao.getEpisodeById(episodeId)
            .distinctUntilChanged()
            .map {
                it?.mapToEpisode()
            }

        return loadFlow.combine(fetchFlow) { episode, isOnline ->
            EpisodeDetailResultDto(
                isOnline = isOnline,
                episode = episode,
            )
        }.flowOn(dispatcher)
    }

    private fun createPagingSourceFactory(
        pagingSourceFactory: () -> PagingSource<Int, Episode>
    ): PagingSourceFactory<Int, Episode> {
        val invalidatingPagingSourceFactory =
            InvalidatingPagingSourceFactory(pagingSourceFactory)

        onTableUpdateListener = { invalidatingPagingSourceFactory.invalidate() }
        episodeDao.addTableUpdateWeakListener(onTableUpdateListener)

        return invalidatingPagingSourceFactory
    }

    override fun getEpisodesByCharacterId(characterId: Int): Flow<List<Episode>> {
        val episodeIdsFlow = relationsDao.getEpisodeIdsByCharacterId(characterId)
        return episodeIdsFlow
            .distinctUntilChanged()
            .flatMapLatest { episodeIds ->
                if (episodeIds.isNotEmpty()) {
                    try {
                        val episodesListResponse = episodeApi.fetchEpisodesByIds(episodeIds)
                        transaction {
                            episodeDao.insertEpisodesList(episodesListResponse.map { it.mapToEpisodeDto() })
                            episodesListResponse.forEach { episodeResponse ->
                                relationsDao.insertEpisodeCharacters(
                                    episodeResponse.id,
                                    episodeResponse.characterIds
                                )
                            }
                        }
                    } catch (e: Exception) {
                        if (!isNoConnectionError(e)) throw e
                        // TODO use ConnectionManager in future and remove this error handling.
                        // Avoids throw of error if there is no internet access
                        Logger.warn("EpisodeRepositoryImpl", "getEpisodesByCharacterId: $e")
                    }
                }

                episodeDao.getEpisodesFlowByIds(episodeIds)
                    .distinctUntilChanged()
                    .map { list -> list.map { it.mapToEpisode() } }
            }.flowOn(dispatcher)
    }
}
```

- [ ] **Step 11: De-annotate `LocationRepositoryImpl`**

`LocationRepositoryImpl` has no `Log`/`UnknownHostException` usage — only the `@Inject`/`@Dispatcher` strip. Overwrite `…/data/repository/LocationRepositoryImpl.kt`:

```kotlin
package pl.mankevich.data.repository

import androidx.paging.InvalidatingPagingSourceFactory
import androidx.paging.Pager
import androidx.paging.PagingConfig
import androidx.paging.PagingSource
import androidx.paging.PagingSourceFactory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import pl.mankevich.data.mapper.mapToLocation
import pl.mankevich.data.mapper.mapToLocationDto
import pl.mankevich.data.paging.location.LocationPagingSourceCreator
import pl.mankevich.data.paging.location.LocationRemoteMediatorCreator
import pl.mankevich.dataapi.dto.LocationDetailResultDto
import pl.mankevich.dataapi.dto.LocationsResultDto
import pl.mankevich.dataapi.repository.LocationRepository
import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.model.Location
import pl.mankevich.model.LocationFilter
import pl.mankevich.remoteapi.api.LocationApi

class LocationRepositoryImpl(
    private val locationApi: LocationApi,
    private val locationDao: LocationDao,
    private val relationsDao: RelationsDao,
    private val locationPagingSourceCreator: LocationPagingSourceCreator,
    private val locationRemoteMediatorCreator: LocationRemoteMediatorCreator,
    private val networkManager: NetworkManager,
    private val dispatcher: CoroutineDispatcher,
) : LocationRepository {

    private lateinit var onTableUpdateListener: () -> Unit

    override suspend fun getLocationsPageFlow(locationFilter: LocationFilter): LocationsResultDto {
        val isOnline = networkManager.isOnline()
        val locationPagingSourceFactory = createPagingSourceFactory {
            locationPagingSourceCreator.create(isOnline, locationFilter)
        }

        val pager = Pager(
            config = PagingConfig(
                pageSize = ITEMS_PER_PAGE,
                initialLoadSize = ITEMS_PER_PAGE * 2,
                maxSize = 200
            ),
            remoteMediator = locationRemoteMediatorCreator.create(isOnline, locationFilter),
            pagingSourceFactory = locationPagingSourceFactory,
        )

        return LocationsResultDto(
            isOnline = isOnline,
            locations = pager.flow.flowOn(dispatcher)
        )
    }

    override fun getLocationDetail(locationId: Int): Flow<LocationDetailResultDto> {
        val fetchFlow = flow {
            emit(null)

            val isOnline = networkManager.isOnline()
            if (isOnline) {
                val locationResponse = locationApi.fetchLocationById(locationId)
                locationDao.insertLocation(locationResponse.mapToLocationDto())
                relationsDao.insertLocationCharacters(locationId, locationResponse.residentIds)
            }

            emit(isOnline)
        }

        val loadFlow = locationDao.getLocationById(locationId)
            .distinctUntilChanged()
            .map {
                it?.mapToLocation()
            }

        return loadFlow.combine(fetchFlow) { location, isOnline ->
            LocationDetailResultDto(
                isOnline = isOnline,
                location = location,
            )
        }.flowOn(dispatcher)
    }

    private fun createPagingSourceFactory(
        pagingSourceFactory: () -> PagingSource<Int, Location>
    ): PagingSourceFactory<Int, Location> {
        val invalidatingPagingSourceFactory = InvalidatingPagingSourceFactory(pagingSourceFactory)

        onTableUpdateListener = { invalidatingPagingSourceFactory.invalidate() }
        locationDao.addTableUpdateWeakListener(onTableUpdateListener)

        return invalidatingPagingSourceFactory
    }
}
```

- [ ] **Step 12: Relocate the Dagger `di/` files out of `commonMain`**

The tree move in Step 2 left `di/DataModule.kt` and `di/DataComponent.kt` (both `import dagger.*`) in `commonMain`, where they can't compile. Move `DataComponent` to `androidMain` (unchanged) and delete the old `@Binds` `DataModule` (recreated as `@Provides` in Step 14 — it can no longer bind, since the impls have no `@Inject`). Run (PowerShell):

```powershell
$cm = "sources/base/data/src/commonMain/kotlin/pl/mankevich/data/di"
$am = "sources/base/data/src/androidMain/kotlin/pl/mankevich/data/di"
New-Item -ItemType Directory -Force $am | Out-Null
git mv "$cm/DataComponent.kt" "$am/DataComponent.kt"
git rm "$cm/DataModule.kt"
```

`DataComponent.kt` is unchanged — it still declares `@FeatureScope @Component(dependencies = [StorageProvider, NetworkProvider], modules = [DispatchersModule, DataModule])` and the `init(...)` factory. (`DispatchersModule` resolves from `core`'s androidMain.)

- [ ] **Step 13: Verify `commonMain` + desktop compile (framework-free)**

Run: `./gradlew.bat :data:compileKotlinDesktop`
Expected: BUILD SUCCESSFUL. (Proves the entire de-annotated impl graph compiles framework-free against `core`/`*_api`'s desktop variants. `commonMain` no longer contains any Dagger; the relocated `androidMain/di/DataComponent.kt` isn't part of the desktop compilation, and the `androidMain` `DataModule` is added next.)

- [ ] **Step 14: Create the `@Provides` `DataModule` in `androidMain`**

Recreate `DataModule` as an `object` of `@Provides` methods that hand-wire the plain impls (constructing each repo's plain creators inline). Create `sources/base/data/src/androidMain/kotlin/pl/mankevich/data/di/DataModule.kt`:

```kotlin
package pl.mankevich.data.di

import dagger.Module
import dagger.Provides
import kotlinx.coroutines.CoroutineDispatcher
import pl.mankevich.core.di.Dispatcher
import pl.mankevich.core.di.FeatureScope
import pl.mankevich.core.di.RnmDispatchers.IO
import pl.mankevich.data.paging.character.CharacterPagingSourceCreator
import pl.mankevich.data.paging.character.CharacterPagingSourceCreatorOffline
import pl.mankevich.data.paging.character.CharacterPagingSourceCreatorOnline
import pl.mankevich.data.paging.character.CharacterRemoteMediatorCreator
import pl.mankevich.data.paging.character.CharacterRemoteMediatorCreatorOnline
import pl.mankevich.data.paging.episode.EpisodePagingSourceCreator
import pl.mankevich.data.paging.episode.EpisodePagingSourceCreatorOffline
import pl.mankevich.data.paging.episode.EpisodePagingSourceCreatorOnline
import pl.mankevich.data.paging.episode.EpisodeRemoteMediatorCreator
import pl.mankevich.data.paging.episode.EpisodeRemoteMediatorCreatorOnline
import pl.mankevich.data.paging.location.LocationPagingSourceCreator
import pl.mankevich.data.paging.location.LocationPagingSourceCreatorOffline
import pl.mankevich.data.paging.location.LocationPagingSourceCreatorOnline
import pl.mankevich.data.paging.location.LocationRemoteMediatorCreator
import pl.mankevich.data.paging.location.LocationRemoteMediatorCreatorOnline
import pl.mankevich.data.repository.CharacterRepositoryImpl
import pl.mankevich.data.repository.EpisodeRepositoryImpl
import pl.mankevich.data.repository.LocationRepositoryImpl
import pl.mankevich.data.repository.NetworkManager
import pl.mankevich.dataapi.repository.CharacterRepository
import pl.mankevich.dataapi.repository.EpisodeRepository
import pl.mankevich.dataapi.repository.LocationRepository
import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.remoteapi.api.CharacterApi
import pl.mankevich.remoteapi.api.EpisodeApi
import pl.mankevich.remoteapi.api.LocationApi

// TEMPORARY (Plan 04 → Plan 07 moves this into di_dagger). Constructs the now-plain impls that used
// to be wired by @Inject/@AssistedInject. Each repo's paging/mediator creators are hand-built inline.
@Module
object DataModule {

    @Provides
    @FeatureScope
    fun provideNetworkManager(
        @Dispatcher(IO) dispatcher: CoroutineDispatcher,
    ): NetworkManager = NetworkManager(dispatcher)

    @Provides
    @FeatureScope
    fun provideCharacterRepository(
        characterApi: CharacterApi,
        characterDao: CharacterDao,
        relationsDao: RelationsDao,
        transaction: Transaction,
        networkManager: NetworkManager,
        @Dispatcher(IO) dispatcher: CoroutineDispatcher,
    ): CharacterRepository = CharacterRepositoryImpl(
        characterApi = characterApi,
        characterDao = characterDao,
        relationsDao = relationsDao,
        transaction = transaction,
        characterPagingSourceCreator = CharacterPagingSourceCreator(
            CharacterPagingSourceCreatorOnline(characterDao, transaction),
            CharacterPagingSourceCreatorOffline(characterDao, transaction),
        ),
        characterRemoteMediatorCreator = CharacterRemoteMediatorCreator(
            CharacterRemoteMediatorCreatorOnline(transaction, characterDao, relationsDao, characterApi),
        ),
        networkManager = networkManager,
        dispatcher = dispatcher,
    )

    @Provides
    @FeatureScope
    fun provideEpisodeRepository(
        episodeApi: EpisodeApi,
        episodeDao: EpisodeDao,
        relationsDao: RelationsDao,
        transaction: Transaction,
        networkManager: NetworkManager,
        @Dispatcher(IO) dispatcher: CoroutineDispatcher,
    ): EpisodeRepository = EpisodeRepositoryImpl(
        episodeApi = episodeApi,
        episodeDao = episodeDao,
        relationsDao = relationsDao,
        transaction = transaction,
        episodePagingSourceCreator = EpisodePagingSourceCreator(
            EpisodePagingSourceCreatorOnline(episodeDao, transaction),
            EpisodePagingSourceCreatorOffline(episodeDao, transaction),
        ),
        episodeRemoteMediatorCreator = EpisodeRemoteMediatorCreator(
            EpisodeRemoteMediatorCreatorOnline(transaction, episodeDao, relationsDao, episodeApi),
        ),
        networkManager = networkManager,
        dispatcher = dispatcher,
    )

    // NOTE: LocationRepositoryImpl itself has no `transaction` field, but its paging/mediator
    // creators do — so `transaction` is a method parameter here (Dagger supplies it from
    // StorageProvider) and is passed only into the creators, not into LocationRepositoryImpl.
    @Provides
    @FeatureScope
    fun provideLocationRepository(
        locationApi: LocationApi,
        locationDao: LocationDao,
        relationsDao: RelationsDao,
        transaction: Transaction,
        networkManager: NetworkManager,
        @Dispatcher(IO) dispatcher: CoroutineDispatcher,
    ): LocationRepository = LocationRepositoryImpl(
        locationApi = locationApi,
        locationDao = locationDao,
        relationsDao = relationsDao,
        locationPagingSourceCreator = LocationPagingSourceCreator(
            LocationPagingSourceCreatorOnline(locationDao, transaction),
            LocationPagingSourceCreatorOffline(locationDao, transaction),
        ),
        locationRemoteMediatorCreator = LocationRemoteMediatorCreator(
            LocationRemoteMediatorCreatorOnline(transaction, locationDao, relationsDao, locationApi),
        ),
        networkManager = networkManager,
        dispatcher = dispatcher,
    )
}
```

(The character/episode `@Provides` take `transaction` and pass it to both the repo and its creators; location passes it only to the creators since `LocationRepositoryImpl` has no transaction field.)

- [ ] **Step 15: Verify the android variant compiles (KSP/Dagger over androidMain)**

Run: `./gradlew.bat :data:compileDebugKotlinAndroid`
Expected: BUILD SUCCESSFUL. (Runs `kspAndroid` → Dagger generates `DaggerDataComponent`; the `@Provides` graph type-checks against `StorageProvider`/`NetworkProvider` bindings.)

- [ ] **Step 16: Verify the legacy Android app still assembles**

Run: `./gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL. (`DataComponent.init(storageProvider, networkProvider)` in `AppComponent.init()` still resolves — same package, now androidMain. `DomainComponent` still depends on `DataProvider` exactly as before.)

Allow a generous timeout (e.g. 600000 ms). If it fails, STOP and report the full error.

- [ ] **Step 17: Commit**

```bash
git add sources/base/data
git commit -m "refactor(data): migrate to KMP — plain impls/factories in common, Dagger @Provides in androidMain"
```

---

## Task 4: Migrate `domain` to KMP (plain use cases in common, Dagger `@Provides` in androidMain)

The lightest of the three: nine use case impls each take a single repository. Strip `@Inject`, move to `commonMain`, relocate `DomainModule`/`DomainComponent` to `androidMain` with `@Provides`.

**Files:**
- Modify: `sources/base/domain/build.gradle.kts`
- Move: `sources/base/domain/src/main/java/pl/mankevich/domain/` → `sources/base/domain/src/commonMain/kotlin/pl/mankevich/domain/`
- Delete: `sources/base/domain/src/main/AndroidManifest.xml`
- Edit (commonMain): all 9 `usecase/Load*UseCaseImpl.kt` (drop `@Inject` only)
- Relocate to androidMain: `di/DomainModule.kt` (→ `@Provides`), `di/DomainComponent.kt` (moved)
- Create: `commonTest/.../usecase/LoadCharactersByEpisodeIdUseCaseTest.kt`

**Interfaces:**
- Consumes: `pl.mankevich.dataapi.repository.{CharacterRepository, EpisodeRepository, LocationRepository}` (via `DataProvider`); `pl.mankevich.core.di.FeatureScope` (androidMain).
- Produces (androidMain): `object DomainModule` (`@Provides` for all 9 use cases), `DomainComponent` (`DomainProvider`).

- [ ] **Step 1: Replace the build file**

Overwrite `sources/base/domain/build.gradle.kts`:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-dagger-android-convention") // TEMPORARY: androidMain Dagger shim, removed in Plan 07
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":domain_api"))
            implementation(project(":core"))
            implementation(project(":data_api"))
            implementation(libs.androidx.paging.common)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
```

(`paging.common` is needed because the use cases reference `*Result` types from `domain_api` that expose `Flow<PagingData<…>>`, and `domain_api` keeps `paging-common` as `implementation` — not transitive.)

- [ ] **Step 2: Move the whole package into `commonMain`**

```powershell
$base = "sources/base/domain/src"
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich" | Out-Null
git mv "$base/main/java/pl/mankevich/domain" "$base/commonMain/kotlin/pl/mankevich/domain"
git rm "$base/main/AndroidManifest.xml"
Remove-Item -Recurse -Force "$base/main"
```

- [ ] **Step 3: Strip `@Inject` from all nine use case impls**

In each file below, delete the `import javax.inject.Inject` line and the `@Inject` annotation on the constructor (turning `class X\n@Inject constructor(...)` into `class X(...)`). The bodies and the top-level `mapToResult` functions are unchanged.

Files (under `…/domain/usecase/`):
`LoadCharacterDetailUseCaseImpl.kt`, `LoadCharactersByEpisodeIdUseCaseImpl.kt`, `LoadCharactersByLocationIdUseCaseImpl.kt`, `LoadCharactersListUseCaseImpl.kt`, `LoadEpisodeDetailUseCaseImpl.kt`, `LoadEpisodesByCharacterIdUseCaseImpl.kt`, `LoadEpisodesListUseCaseImpl.kt`, `LoadLocationDetailUseCaseImpl.kt`, `LoadLocationsListUseCaseImpl.kt`.

For example, `LoadCharactersListUseCaseImpl.kt` becomes:

```kotlin
package pl.mankevich.domain.usecase

import pl.mankevich.dataapi.dto.CharactersResultDto
import pl.mankevich.dataapi.repository.CharacterRepository
import pl.mankevich.domainapi.result.CharactersResult
import pl.mankevich.domainapi.usecase.LoadCharactersListUseCase
import pl.mankevich.model.CharacterFilter

class LoadCharactersListUseCaseImpl(
    private val characterRepository: CharacterRepository
) : LoadCharactersListUseCase {

    override suspend operator fun invoke(characterFilter: CharacterFilter): CharactersResult {
        return characterRepository.getCharactersPageFlow(characterFilter).mapToResult()
    }
}

fun CharactersResultDto.mapToResult() = CharactersResult(
    isOnline = isOnline,
    characters = characters
)
```

Apply the identical mechanical change (remove the `import javax.inject.Inject` line and the `@Inject` token) to the other eight files.

- [ ] **Step 4: Relocate the Dagger `di/` files out of `commonMain`**

The tree move in Step 2 left `di/DomainModule.kt` and `di/DomainComponent.kt` (both `import dagger.*`) in `commonMain`, where they can't compile. Move `DomainComponent` to `androidMain` (unchanged) and delete the old `@Binds` `DomainModule` (recreated as `@Provides` in Step 6). Run (PowerShell):

```powershell
$cm = "sources/base/domain/src/commonMain/kotlin/pl/mankevich/domain/di"
$am = "sources/base/domain/src/androidMain/kotlin/pl/mankevich/domain/di"
New-Item -ItemType Directory -Force $am | Out-Null
git mv "$cm/DomainComponent.kt" "$am/DomainComponent.kt"
git rm "$cm/DomainModule.kt"
```

`DomainComponent.kt` is unchanged (`@FeatureScope @Component(dependencies = [DataProvider], modules = [DomainModule])` + `init(dataProvider)`).

- [ ] **Step 5: Verify `commonMain` + desktop compile**

Run: `./gradlew.bat :domain:compileKotlinDesktop`
Expected: BUILD SUCCESSFUL. (`commonMain` is now Dagger-free: the only `dagger` references are in the relocated `androidMain/di/DomainComponent.kt`, not compiled for desktop.)

- [ ] **Step 6: Create the `@Provides` `DomainModule` in `androidMain`**

Create `sources/base/domain/src/androidMain/kotlin/pl/mankevich/domain/di/DomainModule.kt`:

```kotlin
package pl.mankevich.domain.di

import dagger.Module
import dagger.Provides
import pl.mankevich.core.di.FeatureScope
import pl.mankevich.dataapi.repository.CharacterRepository
import pl.mankevich.dataapi.repository.EpisodeRepository
import pl.mankevich.dataapi.repository.LocationRepository
import pl.mankevich.domain.usecase.LoadCharacterDetailUseCaseImpl
import pl.mankevich.domain.usecase.LoadCharactersByEpisodeIdUseCaseImpl
import pl.mankevich.domain.usecase.LoadCharactersByLocationIdUseCaseImpl
import pl.mankevich.domain.usecase.LoadCharactersListUseCaseImpl
import pl.mankevich.domain.usecase.LoadEpisodeDetailUseCaseImpl
import pl.mankevich.domain.usecase.LoadEpisodesByCharacterIdUseCaseImpl
import pl.mankevich.domain.usecase.LoadEpisodesListUseCaseImpl
import pl.mankevich.domain.usecase.LoadLocationDetailUseCaseImpl
import pl.mankevich.domain.usecase.LoadLocationsListUseCaseImpl
import pl.mankevich.domainapi.usecase.LoadCharacterDetailUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersByEpisodeIdUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersByLocationIdUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersListUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodeDetailUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodesByCharacterIdUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodesListUseCase
import pl.mankevich.domainapi.usecase.LoadLocationDetailUseCase
import pl.mankevich.domainapi.usecase.LoadLocationsListUseCase

// TEMPORARY (Plan 04 → Plan 07 moves this into di_dagger). Each use case takes exactly one repository.
@Module
object DomainModule {

    @Provides
    @FeatureScope
    fun provideLoadCharacterDetailUseCase(
        characterRepository: CharacterRepository,
    ): LoadCharacterDetailUseCase = LoadCharacterDetailUseCaseImpl(characterRepository)

    @Provides
    @FeatureScope
    fun provideLoadCharactersByEpisodeIdUseCase(
        characterRepository: CharacterRepository,
    ): LoadCharactersByEpisodeIdUseCase = LoadCharactersByEpisodeIdUseCaseImpl(characterRepository)

    @Provides
    @FeatureScope
    fun provideLoadCharactersByLocationIdUseCase(
        characterRepository: CharacterRepository,
    ): LoadCharactersByLocationIdUseCase = LoadCharactersByLocationIdUseCaseImpl(characterRepository)

    @Provides
    @FeatureScope
    fun provideLoadCharactersListUseCase(
        characterRepository: CharacterRepository,
    ): LoadCharactersListUseCase = LoadCharactersListUseCaseImpl(characterRepository)

    @Provides
    @FeatureScope
    fun provideLoadEpisodeDetailUseCase(
        episodeRepository: EpisodeRepository,
    ): LoadEpisodeDetailUseCase = LoadEpisodeDetailUseCaseImpl(episodeRepository)

    @Provides
    @FeatureScope
    fun provideLoadEpisodesByCharacterIdUseCase(
        episodeRepository: EpisodeRepository,
    ): LoadEpisodesByCharacterIdUseCase = LoadEpisodesByCharacterIdUseCaseImpl(episodeRepository)

    @Provides
    @FeatureScope
    fun provideLoadEpisodesListUseCase(
        episodeRepository: EpisodeRepository,
    ): LoadEpisodesListUseCase = LoadEpisodesListUseCaseImpl(episodeRepository)

    @Provides
    @FeatureScope
    fun provideLoadLocationDetailUseCase(
        locationRepository: LocationRepository,
    ): LoadLocationDetailUseCase = LoadLocationDetailUseCaseImpl(locationRepository)

    @Provides
    @FeatureScope
    fun provideLoadLocationsListUseCase(
        locationRepository: LocationRepository,
    ): LoadLocationsListUseCase = LoadLocationsListUseCaseImpl(locationRepository)
}
```

- [ ] **Step 7: Add a common test for a use case (proves a de-annotated impl runs on desktop)**

Create `sources/base/domain/src/commonTest/kotlin/pl/mankevich/domain/usecase/LoadCharactersByEpisodeIdUseCaseTest.kt`:

```kotlin
package pl.mankevich.domain.usecase

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import pl.mankevich.dataapi.dto.CharacterDetailResultDto
import pl.mankevich.dataapi.dto.CharactersResultDto
import pl.mankevich.dataapi.repository.CharacterRepository
import pl.mankevich.model.Character
import pl.mankevich.model.CharacterFilter
import pl.mankevich.model.LocationShort
import kotlin.test.Test
import kotlin.test.assertEquals

class LoadCharactersByEpisodeIdUseCaseTest {

    private fun character(id: Int) = Character(
        id = id,
        name = "Name $id",
        status = "Alive",
        species = "Human",
        type = "",
        gender = "Male",
        origin = LocationShort(id = 1, name = "Earth"),
        location = LocationShort(id = 20, name = "Earth"),
        image = "",
    )

    private val repository = object : CharacterRepository {
        override suspend fun getCharactersPageFlow(characterFilter: CharacterFilter): CharactersResultDto =
            throw UnsupportedOperationException("not needed")

        override fun getCharacterDetail(characterId: Int): Flow<CharacterDetailResultDto> =
            throw UnsupportedOperationException("not needed")

        override fun getCharactersByEpisodeId(episodeId: Int): Flow<List<Character>> =
            flowOf(listOf(character(1), character(2)))

        override fun getCharactersByLocationId(locationId: Int): Flow<List<Character>> =
            throw UnsupportedOperationException("not needed")
    }

    @Test
    fun invoke_delegates_to_repository_getCharactersByEpisodeId() = runTest {
        val useCase = LoadCharactersByEpisodeIdUseCaseImpl(repository)

        val result = useCase(episodeId = 42).first()

        assertEquals(listOf(1, 2), result.map { it.id })
    }
}
```

> Before saving, open `sources/api/data_api/src/commonMain/kotlin/pl/mankevich/dataapi/repository/CharacterRepository.kt` and confirm the four method signatures match the `object : CharacterRepository` overrides above (names + return types). Adjust the stub if the interface differs. Also confirm the `Character`/`LocationShort` constructor fields against `model` (they were verified in Plan 01's `CharacterTest`).

- [ ] **Step 8: Run the test on desktop**

Run: `./gradlew.bat :domain:desktopTest`
Expected: BUILD SUCCESSFUL; 1 test passes.

- [ ] **Step 9: Verify the android variant compiles and the legacy app assembles**

Run, expecting BUILD SUCCESSFUL for both:

```
./gradlew.bat :domain:compileDebugKotlinAndroid
./gradlew.bat :app:assembleDebug
```

(`compileDebugKotlinAndroid` runs Dagger over `DomainModule`/`DomainComponent`; `:app:assembleDebug` confirms `DomainComponent.init(dataProvider)` in `AppComponent.init()` still resolves.) Allow a generous timeout for the app build.

- [ ] **Step 10: Commit**

```bash
git add sources/base/domain
git commit -m "refactor(domain): migrate to KMP — plain use cases in common, Dagger @Provides in androidMain"
```

---

## Task 5: Final coexistence gate

Confirm all three migrated modules build cross-platform and the legacy app is fully intact end-to-end.

**Files:** none (verification only).

- [ ] **Step 1: All three modules compile common + desktop**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :core:compileKotlinDesktop
./gradlew.bat :data:compileKotlinDesktop
./gradlew.bat :domain:compileKotlinDesktop
```

- [ ] **Step 2: All three modules' android variants compile**

```
./gradlew.bat :core:compileDebugKotlinAndroid
./gradlew.bat :data:compileDebugKotlinAndroid
./gradlew.bat :domain:compileDebugKotlinAndroid
```

- [ ] **Step 3: Common tests pass**

```
./gradlew.bat :core:desktopTest
./gradlew.bat :domain:desktopTest
```

Expected: `core` 3 tests, `domain` 1 test, all passing.

- [ ] **Step 4: Legacy app assembles**

Run: `./gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL; APK at `app/build/outputs/apk/debug/app-debug.apk`.

- [ ] **Step 5: Confirm no DI framework leaked into `commonMain`**

Run (PowerShell — should print nothing):

```powershell
Get-ChildItem -Recurse -Filter *.kt sources/base/core/src/commonMain, sources/base/data/src/commonMain, sources/base/domain/src/commonMain |
  Select-String -Pattern "import (javax\.inject|dagger|android\.|java\.net|java\.io)" |
  ForEach-Object { $_.Path + ": " + $_.Line }
```

Expected: no output. (Every `javax.inject`/`dagger`/`android.*`/`java.net`/`java.io` import now lives only in `androidMain`/`desktopMain`.)

---

## Done criteria for Plan 04

- [ ] `./gradlew.bat :app:assembleDebug` → BUILD SUCCESSFUL (legacy app intact).
- [ ] `./gradlew.bat :core:compileKotlinDesktop`, `:data:compileKotlinDesktop`, `:domain:compileKotlinDesktop` → all BUILD SUCCESSFUL.
- [ ] `./gradlew.bat :core:compileDebugKotlinAndroid`, `:data:compileDebugKotlinAndroid`, `:domain:compileDebugKotlinAndroid` → all BUILD SUCCESSFUL (KSP/Dagger over androidMain).
- [ ] `./gradlew.bat :core:desktopTest` (3 tests) and `:domain:desktopTest` (1 test) → pass.
- [ ] `core`/`data`/`domain` impls live in `commonMain` as plain classes — no `javax.inject`/`dagger`/`android.*`/`java.*` imports there (Task 5 Step 5 prints nothing).
- [ ] Connectivity (`checkConnection` + `isNoConnectionError`) and logging (`Logger`) are `expect/actual` seams in `core`.
- [ ] Assisted-inject paging factories are now plain factory classes; `DataModule`/`DomainModule` are `@Provides` objects in `androidMain`; `DataComponent`/`DomainComponent` moved to `androidMain` unchanged.
- [ ] `remote_retrofit`, `database_room`, features, and `app` are untouched and still wire through the relocated Dagger components.

Next: **Plan 05** migrates `database_room` to Room-KMP (`BundledSQLiteDriver`, `expect fun dbFilePath()`), the last non-UI module before the CMP UI work. The temporary `androidMain` Dagger shims added here (`core`/`data`/`domain` `di/` packages + the `kmp-dagger-android-convention` plugin) are removed in **Plan 07** when the graph is relocated into `di_dagger`/`di_kotlininject`. After `core` is KMP, `remote_ktorfit`'s local `Endpoints.kt` copy can optionally delegate to `core`'s shared `API_URL`/`*_RELATIVE_PATH` constants (Plan 03 follow-up).
```
