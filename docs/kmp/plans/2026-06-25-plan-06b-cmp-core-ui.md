# KMP Migration — Plan 06b: core_ui → Compose Multiplatform

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Convert `core_ui` to Kotlin Multiplatform + Compose Multiplatform: move the MVI framework, the shared UI (cards, `Detail`, `SearchFilterAppBar`, filters), and the icon resolvers into `commonMain`; relocate the `Class<>`-keyed + Dagger-coupled navigation SPI and the whole ViewModel-factory machinery into an `androidMain` **shim** (the Plan 04/05 pattern); and keep the legacy Android app — plus the still-legacy `dependencies` and feature modules that consume `core_ui` — assembling at every commit.

**Architecture:** Second of three CMP UI sub-plans (06a `design_system` ✅ → **06b `core_ui`** → 06c the six `*_api` entries). The split point inside `core_ui` is **JVM-only types**: the navigation SPI keys entries by `java.lang.Class` (`FeatureEntries = Map<Class<out FeatureEntry<*>>, …>`, `find()`/`findOrNull()` use `T::class.java`) and the ViewModel factory uses `Class<VM>` + `.java` + Dagger multibindings — none of which exist in `commonMain`, and all of which are wired into the legacy Dagger graph + legacy feature `*EntryImpl`s. Per your chosen approach these stay put in an `androidMain` shim, exactly as Plans 04/05 relocated `core`/`data`/`domain`/`database_room` Dagger; the `Class`→`KClass` conversion, the `daggerViewModel`→`rememberFeatureViewModel` rename, and the navigation-multiplatform swap all happen **atomically in Plan 07** (di centralization) alongside the feature migration, so this plan never runs two navigation libraries at once. Everything genuinely portable — the MVI core (all pure Kotlin / coroutines) and the presentational UI (Compose + coil3, no navigation/viewmodel references, verified) — moves to `commonMain`. The single Android API in common code, `android.util.Log` in `MviViewModel`, is swapped to the existing multiplatform `Logger` seam that Plan 04 added to `core`.

**Tech Stack:** Gradle 8.12, Kotlin 2.1.10 (multiplatform), AGP 8.8.2, JVM toolchain 21, **Compose Multiplatform 1.7.3** (from Plan 06a's `kmp-compose-convention`), **`org.jetbrains.androidx.lifecycle` 2.8.4** (multiplatform `ViewModel`/`viewModelScope` + `collectAsStateWithLifecycle`), **coil3** `coil-compose` (KMP) in common + `coil-network-okhttp` in androidMain, **atomicfu** (KMP) for `SideEffects`, Dagger 2.53.1 (KSP, androidMain only, via `kmp-dagger-android-convention`), `androidx.navigation:navigation-compose` 2.9.0-rc01 (Google, **androidMain shim only** — multiplatform navigation is deferred to Plan 07). No `-Pstack` — `core_ui` is shared by both stacks. The legacy build (`./gradlew.bat :app:assembleDebug`) must stay green throughout.

## Global Constraints

- **Legacy app stays green at every commit.** `./gradlew.bat :app:assembleDebug` is the primary regression gate after the migration. No `-Pstack` is used in this plan.
- **The metadata compile is a required gate (Plan 05 lesson).** Every task that compiles `core_ui` must run `./gradlew.bat :core_ui:compileCommonMainKotlinMetadata` **in addition to** the desktop + Android leaf compiles — it is the only non-CI gate that proves `commonMain` references no jvm/Android-only symbol. See `docs/kmp/per-module-checklist.md`.
- **`commonMain` is framework-free of Android + JVM-reflection-by-`Class`.** No `android.*`, no `java.lang.Class` (`T::class.java`, `Class<…>`), no `dagger.*`, no `javax.inject.*`, no `androidx.navigation.*` in any `commonMain` file. Use `kotlin.reflect.KClass`, the `Logger` seam, and CMP/multiplatform-lifecycle APIs only.
- **Dagger + the `Class`/navigation SPI live only in `androidMain` for now** (the shim). The `kmp-dagger-android-convention` adds Dagger to `androidMain`/`kspAndroid` only; the shim is deleted/reworked in Plan 07.
- **Public surface consumed by still-legacy modules is preserved.** `dependencies` (legacy, references `pl.mankevich.coreui.di.NavigationProvider`) and the six feature modules (legacy, use `FeatureEntry`/`ComposableFeatureEntry`/`StringComposableFeatureEntry`/`TypesafeComposableFeatureEntry`/`AggregateFeatureEntry`/`FeatureEntries`/`find`/`findOrNull`/`toComposableFeatureEntries`/`navigateToTopLevelDestination`/`FeatureEntryKey`, `daggerViewModel`/`ViewModelFactory`/`ViewModelAssistedFactory`/`ViewModelKey`/`ViewModelAssistedFactoryKey`, and `coreui.R.string.offline_mode_warning`) must compile unchanged. All of these end up in `androidMain`/`androidMain/res`, which is part of the Android variant the legacy modules consume.
- **Behaviour is preserved.** This is a refactor: the only code edit in `commonMain` is `MviViewModel`'s `Log.d` → `Logger.warn`; every other file moves byte-for-byte. The shim files move source-set without edits.
- **Package names are unchanged.** Files keep `pl.mankevich.coreui.*`; only the source set changes.

---

## Plan series (Plan 06 split into 06a / 06b / 06c)

| # | Plan | Delivers |
|---|---|---|
| 06a | CMP `design_system` ✅ | composeResources, CMP fonts/icons/theme, adaptive-nav-suite CMP variant |
| **06b** | **CMP `core_ui`** (this doc) | MVI + UI + resolvers → `commonMain` (lifecycle-mp, coil3, atomicfu); navigation SPI + ViewModel-factory Dagger → `androidMain` shim; `Log` → `Logger` seam; desktop MVI runtime test |
| 06c | CMP feature `*_api` | The six nav-entry interface modules → KMP |
| 07 | DI wiring modules | `di_kotlininject` graph + relocate Dagger into `di_dagger`; **converts `FeatureEntries` `Class`→`KClass`, moves the nav SPI + entries + `daggerViewModel`→`rememberFeatureViewModel` into `commonMain` on multiplatform navigation, deletes the 04/05/06b androidMain shims** |
| 08 | `composeApp` + Desktop/Android entry | shared `App()`, `-Pstack`, per-platform coil network engine + nav |
| 09 | iOS entry + Xcode project | CI/macOS only |
| 10 | Hardening | R8, CI matrix, deep links, material3-adaptive iOS re-QA |

---

## What goes where

**`commonMain`** (the portable win — all move byte-for-byte except `MviViewModel`):
- `mvi/` — `Multimap`, `MultimapEntry`, `SideEffects` (atomicfu), `StateWithEffects`, `Transform`, `UniqueIntent`, `TerminatedIntentException` (all pure Kotlin/coroutines — verified: `hashMapOf`/`KClass.isInstance`/`CancellationException`, no `java.util.concurrent`); `MviViewModel` (lifecycle-mp `ViewModel`/`viewModelScope`; `Log`→`Logger`); `mvi/compose/MviContainer` (lifecycle-mp `collectAsStateWithLifecycle`).
- `ui/` — `CharacterCard`, `EpisodeCard`, `LocationCard`, `CharacterSharedElementKey`, `EpisodeSharedElementKey`, `LocationSharedElementKey`, `Constants`, `Detail`, `SearchFilterAppBar` (Compose + coil3 `AsyncImage` + `design_system`; verified: zero references to `coreui.navigation`/`coreui.viewmodel`/`androidx.navigation`).
- `ui/filter/` — `Filter`, `FilterDialog`, `ListOfLabelsExt`.
- `utils/` — `CharacterIconResolvers`, `EpisodeIconResolvers`, `LocationIconResolvers` (only use `RnmIcons`).

**`androidMain` shim** (deleted/reworked in Plan 07 — `Class`/Dagger/Google-navigation coupled):
- `navigation/` — `FeatureEntry` (+ `ComposableFeatureEntry`/`AnimatedFeatureEntry`/`AggregateFeatureEntry`/`FeatureEntries`/`find`/`findOrNull`/`toComposableFeatureEntries`), `NavHostControllerExt`, `string/StringComposableFeatureEntry`, `typesafe/TypesafeComposableFeatureEntry`.
- `di/` — `FeatureEntryKey` (Dagger `@MapKey`), `NavigationProvider`.
- `viewmodel/` — `ViewModelFactory`, `ViewModelAssistedFactory`, `ViewModelComposeExt` (`daggerViewModel`).
- `viewmodel/di/` — `DaggerViewModelFactory`, `ViewModelFactoryModule`, `ViewModelKey`, `ViewModelAssistedFactoryKey`.
- `res/values/strings.xml` (`offline_mode_warning`, consumed by all six legacy feature screens via `coreui.R.string`).

---

## File structure (Plan 06b)

**Build wiring:**
- Modify: `gradle/libs.versions.toml` — add the `org.jetbrains.androidx.lifecycle` multiplatform version + three lifecycle libraries + `kotlinx-coroutines-test`.

**`core_ui` (→ KMP/CMP):**
- Modify: `sources/base/core_ui/build.gradle.kts`
- Move: `src/main/java/pl/mankevich/coreui/` → `src/commonMain/kotlin/pl/mankevich/coreui/`, then relocate the shim packages (`navigation/`, `di/`, `viewmodel/`) to `src/androidMain/kotlin/pl/mankevich/coreui/`
- Move: `src/main/res/values/strings.xml` → `src/androidMain/res/values/strings.xml`
- Delete: `src/main/AndroidManifest.xml`
- Edit (commonMain): `mvi/MviViewModel.kt` (`Log` → `Logger`)

**Tests:**
- Create: `sources/base/core_ui/src/desktopTest/kotlin/pl/mankevich/coreui/mvi/MviViewModelTest.kt`

---

## Task 1: Add the multiplatform-lifecycle + coroutines-test catalog entries

No new convention plugin is needed — `core_ui` reuses `kmp-compose-convention` (Plan 06a) and `kmp-dagger-android-convention` (Plan 04). This task only adds the `org.jetbrains.androidx.lifecycle` multiplatform artifacts (the spike-proven multiplatform `ViewModel`) and `kotlinx-coroutines-test` for the desktop MVI test.

**Files:**
- Modify: `gradle/libs.versions.toml`

**Interfaces:**
- Produces: catalog accessors `libs.lifecycle.viewmodel.mp`, `libs.lifecycle.viewmodel.compose.mp`, `libs.lifecycle.runtime.compose.mp`, `libs.kotlinx.coroutines.test`.

- [ ] **Step 1: Add the catalog entries**

In `gradle/libs.versions.toml`, under `[versions]` add (next to `composeMultiplatform`):

```toml
lifecycleMultiplatform = "2.8.4"   # org.jetbrains.androidx.lifecycle — pinned to the CMP 1.7.3 matrix
```

Under `[libraries]` add:

```toml
# Multiplatform lifecycle (JetBrains) — the common ViewModel/viewModelScope + collectAsStateWithLifecycle.
# On Android these resolve to / align with androidx.lifecycle, so they coexist with the legacy app's
# androidx.lifecycle (proven by the :app:assembleDebug gate). Versions must track the CMP matrix.
lifecycle-viewmodel-mp = { group = "org.jetbrains.androidx.lifecycle", name = "lifecycle-viewmodel", version.ref = "lifecycleMultiplatform" }
lifecycle-viewmodel-compose-mp = { group = "org.jetbrains.androidx.lifecycle", name = "lifecycle-viewmodel-compose", version.ref = "lifecycleMultiplatform" }
lifecycle-runtime-compose-mp = { group = "org.jetbrains.androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycleMultiplatform" }

kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }
```

- [ ] **Step 2: Verify the catalog resolves**

Run: `./gradlew.bat help -q`
Expected: BUILD SUCCESSFUL. (Forces the included build + catalog to parse; a typo in a coordinate or version ref fails here.)

- [ ] **Step 3: Commit**

```bash
git add gradle/libs.versions.toml
git commit -m "build: add multiplatform lifecycle + coroutines-test catalog entries (core_ui KMP)"
```

---

## Task 2: Migrate `core_ui` to KMP/CMP (MVI + UI in commonMain, navigation + ViewModel-factory Dagger in androidMain shim)

Swap the build file to the KMP conventions, move the whole package to `commonMain`, relocate the three shim packages and the string resource to `androidMain`, swap the one `Log` call to the `Logger` seam, then run the full gate set.

**Files:**
- Modify: `sources/base/core_ui/build.gradle.kts`
- Move: package to `commonMain`; `navigation/`,`di/`,`viewmodel/` to `androidMain`; `strings.xml` to `androidMain/res`
- Delete: `src/main/AndroidManifest.xml`
- Edit: `commonMain/.../mvi/MviViewModel.kt`

**Interfaces:**
- Consumes: `pl.mankevich.core.util.Logger.warn(tag, message)` (from `core` commonMain, Plan 04); multiplatform `androidx.lifecycle.{ViewModel, viewModelScope}` + `androidx.lifecycle.compose.collectAsStateWithLifecycle`; `coil3.compose.AsyncImage`.
- Produces (unchanged public surface): `commonMain` — the `mvi` framework, the `ui` composables (`CharacterCard(...)` etc.), the icon resolvers; `androidMain` — the navigation SPI, `NavigationProvider`, `FeatureEntryKey`, `ViewModelFactory`/`daggerViewModel`/`DaggerViewModelFactory`/`ViewModelFactoryModule`/`ViewModelKey`/`ViewModelAssistedFactoryKey`, and `coreui.R.string.offline_mode_warning`.

- [ ] **Step 1: Replace the build file**

Overwrite `sources/base/core_ui/build.gradle.kts`:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-compose-convention")
    id("scripts.kmp-dagger-android-convention") // TEMPORARY: androidMain Dagger shim, removed in Plan 07
    alias(libs.plugins.atomicfu)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":design_system"))
            implementation(project(":core"))               // Logger seam
            implementation(libs.lifecycle.viewmodel.mp)        // MviViewModel: ViewModel + viewModelScope
            implementation(libs.lifecycle.runtime.compose.mp)  // MviContainer: collectAsStateWithLifecycle
            implementation(libs.coil.kt.compose)               // coil3 AsyncImage (multiplatform)
            implementation(libs.atomicfu)                      // SideEffects
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            // TEMPORARY shim (removed Plan 07): navigation SPI + Dagger ViewModel factory + image fetcher.
            implementation(libs.androidx.navigation.compose)       // FeatureEntry / entries / NavHostControllerExt
            implementation(libs.lifecycle.viewmodel.compose.mp)    // daggerViewModel: viewModel{} + createSavedStateHandle
            implementation(libs.coil.kt.network.okhttp)            // legacy Android image fetcher (was applyCoil())
        }
    }
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.animation.ExperimentalSharedTransitionApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
        )
    }
}
```

(The dead `androidx.paging.runtime` dependency is dropped — verified: nothing in `core_ui` references paging. `applyCoil()` is replaced by the explicit `coil-compose` (common) + `coil-network-okhttp` (androidMain) split. `compose.animation` (SharedTransition) arrives transitively via `compose.foundation`, as proven by Plan 06a's `design_system`; if a `commonMain` compile reports an unresolved `androidx.compose.animation.*`, add `implementation(compose.animation)` to `kmp-compose-convention` and re-run.)

- [ ] **Step 2: Move the package into `commonMain`, then split out the shim into `androidMain`**

Run (PowerShell, from repo root):

```powershell
$base = "sources/base/core_ui/src"

# 1) Everything to commonMain
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich" | Out-Null
git mv "$base/main/java/pl/mankevich/coreui" "$base/commonMain/kotlin/pl/mankevich/coreui"

# 2) Relocate the three shim packages to androidMain
$cm = "$base/commonMain/kotlin/pl/mankevich/coreui"
$am = "$base/androidMain/kotlin/pl/mankevich/coreui"
New-Item -ItemType Directory -Force $am | Out-Null
git mv "$cm/navigation" "$am/navigation"
git mv "$cm/di"         "$am/di"
git mv "$cm/viewmodel"  "$am/viewmodel"

# 3) The string resource stays an Android resource (legacy features read coreui.R.string)
New-Item -ItemType Directory -Force "$base/androidMain/res/values" | Out-Null
git mv "$base/main/res/values/strings.xml" "$base/androidMain/res/values/strings.xml"

# 4) Drop the manifest
git rm "$base/main/AndroidManifest.xml"
Remove-Item -Recurse -Force "$base/main"
```

Confirm: `$cm` now holds only `mvi/`, `ui/`, `utils/`; `$am` holds `navigation/`, `di/`, `viewmodel/`; `$base/androidMain/res/values/strings.xml` exists; nothing remains under `$base/main`.

- [ ] **Step 3: Swap the `android.util.Log` seam in `MviViewModel`**

In `commonMain/.../mvi/MviViewModel.kt`:

1. Remove `import android.util.Log`; add `import pl.mankevich.core.util.Logger`.
2. Change the two log calls:
   - `Log.d("MVI", "Error while executing intent $intent: $throwable")` → `Logger.warn("MVI", "Error while executing intent $intent: $throwable")`
   - `Log.d("MVI", "Failed to reduce state with effects: $throwable")` → `Logger.warn("MVI", "Failed to reduce state with effects: $throwable")`

(The `core` `Logger` exposes only `warn(tag, message)` — Android → `Log.w`, desktop/iOS → stdout. These two sites are error/failure logs, so `warn` is behaviourally appropriate. No other file in `commonMain` references an Android or JVM-only API.)

- [ ] **Step 4: Compile gate — common metadata (REQUIRED), then desktop and Android leaves**

Run all three, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :core_ui:compileCommonMainKotlinMetadata
./gradlew.bat :core_ui:compileKotlinDesktop
./gradlew.bat :core_ui:compileDebugKotlinAndroid
```

The **metadata** compile proves the `commonMain` set (MVI + UI + resolvers) references no jvm/Android-only symbol — the gate the leaf compiles would miss. The Android compile proves the `androidMain` shim (Dagger + `Class`-keyed navigation + `androidx.navigation` + `coreui.R`) still builds and `kspAndroid` generates `DaggerViewModelFactory`'s map bindings. If the metadata compile reports an unresolved `androidx.lifecycle.*` in `MviViewModel`/`MviContainer`, confirm the `lifecycle-viewmodel-mp`/`lifecycle-runtime-compose-mp` deps from Step 1; if it reports a `Class<…>`/`dagger`/`androidx.navigation` symbol in a `commonMain` file, a shim file was not relocated in Step 2 — move it to `androidMain` and re-run. If `kspAndroid` is "not found", apply the Plan 05 per-variant `kspAndroidDebug`/`kspAndroidRelease` fallback in `kmp-dagger-android-convention`.

- [ ] **Step 5: Regression gate — legacy Android app + its legacy consumers still assemble**

Run: `./gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL; APK at `app/build/outputs/apk/debug/app-debug.apk`. This pulls the still-legacy `dependencies` module (which references `coreui.di.NavigationProvider`) and all six feature modules (which use the navigation SPI, `daggerViewModel`/`ViewModelFactory`, and `coreui.R.string.offline_mode_warning`) against the migrated `core_ui`, proving the `androidMain` shim surface holds. Allow a generous timeout (e.g. 600000 ms).

This is also the **coexistence canary** for `org.jetbrains.androidx.lifecycle` (common) alongside the app's `androidx.lifecycle` (Google). If Gradle reports a duplicate class for `androidx.lifecycle.*` or a lifecycle version conflict, pin both onto one line by adding a resolution strategy note and re-run; if it cannot be resolved, STOP and report (this would be the first sign the multiplatform-lifecycle coexistence needs the coordinated Plan 07/08 flip earlier than planned). If Gradle cannot choose a `:core_ui` variant for an Android consumer, add `publishLibraryVariants("release", "debug")` to `androidTarget { }` in `kmp-module-convention` (Plans 01–06a did not need this).

- [ ] **Step 6: Commit**

```bash
git add sources/base/core_ui gradle/libs.versions.toml
git commit -m "refactor(core_ui): migrate to Compose Multiplatform — MVI + UI + resolvers in commonMain, navigation SPI + ViewModel-factory Dagger in androidMain shim"
```

---

## Task 3: Desktop runtime test proving the MVI framework runs multiplatform

The compile gates prove the code builds; this proves the migrated `MviViewModel` actually **runs** on a non-Android target — exercising the multiplatform lifecycle `ViewModel` + `viewModelScope`, the `Transform`→`reduce` pipeline, the `SideEffects` atomicfu container, and the `stateWithEffects` `StateFlow`. It runs on Desktop (JVM); the test installs a test `Main` dispatcher because `viewModelScope` dispatches on `Main`. This mirrors Plan 05/06a's "prove it runs, not just builds" step.

**Files:**
- Create: `sources/base/core_ui/src/desktopTest/kotlin/pl/mankevich/coreui/mvi/MviViewModelTest.kt`

**Interfaces:**
- Consumes: `MviViewModel`, `Transform`, `StateWithEffects` (Task 2); `kotlinx.coroutines.test.{runTest, StandardTestDispatcher, setMain, resetMain, advanceUntilIdle}` (Task 1).

- [ ] **Step 1: Write the test**

Create `sources/base/core_ui/src/desktopTest/kotlin/pl/mankevich/coreui/mvi/MviViewModelTest.kt`:

```kotlin
package pl.mankevich.coreui.mvi

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalCoroutinesApi::class)
class MviViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest
    fun setUp() = Dispatchers.setMain(dispatcher)

    @AfterTest
    fun tearDown() = Dispatchers.resetMain()

    private data class CountState(val count: Int)
    private object Increment

    // Minimal MviViewModel: each intent emits one Transform that increments the count.
    private class CounterViewModel : MviViewModel<Any, StateWithEffects<CountState, Nothing>>(
        StateWithEffects(CountState(0))
    ) {
        override fun executeIntent(intent: Any): Flow<Transform<StateWithEffects<CountState, Nothing>>> =
            flowOf(
                object : Transform<StateWithEffects<CountState, Nothing>> {
                    override fun reduce(current: StateWithEffects<CountState, Nothing>) =
                        current.copy(state = current.state.copy(count = current.state.count + 1))
                }
            )
    }

    @Test
    fun intentReducesStateOnDesktop() = runTest(dispatcher) {
        val viewModel = CounterViewModel()
        // Subscribe so the lazy stateWithEffects starts (onSubscription → initialize → scan).
        val job = launch { viewModel.stateWithEffects.collect {} }
        advanceUntilIdle()
        assertEquals(0, viewModel.stateWithEffects.value.state.count)

        viewModel.sendIntent(Increment)
        advanceUntilIdle()
        assertEquals(1, viewModel.stateWithEffects.value.state.count)

        viewModel.sendIntent(Increment)
        advanceUntilIdle()
        assertEquals(2, viewModel.stateWithEffects.value.state.count)

        job.cancel()
    }
}
```

- [ ] **Step 2: Run the test on the desktop target**

Run: `./gradlew.bat :core_ui:desktopTest`
Expected: BUILD SUCCESSFUL; 1 test passes. This confirms the multiplatform lifecycle `ViewModel`/`viewModelScope`, the `transforms` `SharedFlow` → `scan` → `stateIn` pipeline, and `sendIntent`/`Transform.reduce` all run off-Android. If it fails with "Module with the Main dispatcher had failed to initialize", confirm `kotlinx-coroutines-test` is on `commonTest` (Task 1) and that `Dispatchers.setMain` runs in `@BeforeTest`. Do not delete or `@Ignore` the test — STOP and report.

- [ ] **Step 3: Commit**

```bash
git add sources/base/core_ui/src/desktopTest
git commit -m "test(core_ui): desktop runtime test for the multiplatform MVI framework (lifecycle ViewModel + reduce pipeline)"
```

---

## Self-review notes (for the executor)

- **Spec coverage:** lifecycle-mp + coroutines-test catalog (Task 1); `commonMain` migration (MVI + UI + resolvers) + `androidMain` shim relocation (navigation SPI + ViewModel-factory Dagger + `strings.xml`) + the `Log`→`Logger` seam + the four gates (Task 2); desktop MVI runtime proof (Task 3). The `Class`→`KClass` conversion, `daggerViewModel`→`rememberFeatureViewModel`, multiplatform-navigation swap, and `composeResources` string move are explicitly Plan 07.
- **Metadata gate honoured:** `:core_ui:compileCommonMainKotlinMetadata` is a Global Constraint and is the first gate in Task 2 Step 4 — the carry-over from Plan 05.
- **Split point justified by evidence, not taste:** `FeatureEntries`/`find`/`findOrNull` use `Class`/`.java`; `ViewModelFactory`/`DaggerViewModelFactory`/`daggerViewModel` use `Class<VM>`/`.java`+Dagger; `FeatureEntryKey`/`ViewModelKey`/`ViewModelAssistedFactoryKey`/`ViewModelFactoryModule` are Dagger. The `commonMain` UI/MVI set was grep-confirmed to reference none of `coreui.navigation`/`coreui.viewmodel`/`androidx.navigation`, and the MVI files are pure Kotlin/coroutines (no `java.util.concurrent`).
- **Downstream safety verified:** `dependencies` (legacy) reaches `NavigationProvider` via `core_ui` androidMain; the six legacy feature screens reach `coreui.R.string.offline_mode_warning` via `androidMain/res`; Task 2 Step 5 (`:app:assembleDebug`) is the cross-boundary + lifecycle-coexistence regression net.
- **No second navigation library:** navigation stays on Google `androidx.navigation` in the androidMain shim (no `org.jetbrains.androidx.navigation` introduced), so the Android target never links two same-package navigation artifacts; the multiplatform-navigation swap is deferred to the coordinated Plan 07/08.
- **Behaviour preserved:** the only `commonMain` edit is two `Log.d`→`Logger.warn` calls; all other files move source-set unchanged; dead `paging.runtime` dropped; `applyCoil()` reproduced as `coil-compose` (common) + `coil-network-okhttp` (androidMain).
- **Type consistency:** `Logger.warn(tag, message)` matches the `core` seam signature; the test's `CounterViewModel : MviViewModel<Any, StateWithEffects<CountState, Nothing>>` matches `MviViewModel`'s `<in TIntent, TStateWithEffects>` constructor and `executeIntent` return type `Flow<Transform<…>>`; `StateWithEffects.copy(state = …)` matches the `data class StateWithEffects(state, sideEffects)` shape.
```
