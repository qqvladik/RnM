# KMP Migration — Plan 07b: navigation SPI → `commonMain` on multiplatform navigation

> **⛔ BLOCKED / PAUSED (2026-06-28) — pending a CMP 1.8 matrix bump.** Task 1 (catalog entry) landed (commit `4974dc5`). Task 2 cannot proceed as written: this plan pins `navigationMultiplatform = 2.8.0-alpha10`, which **predates the non-reified `composable(route: KClass<T>, …)` overload** that `TypesafeComposableFeatureEntry` depends on (a virtual override can't be `inline`/`reified`, so the reified `composable<T>()` form is not an option). That API first shipped in androidx nav **2.9.0-alpha04**. A controller spike (catalog-version-only, reverted) found: nav **2.9.0/2.9.1** has the API and is ABI-compatible with the project's Kotlin 2.1.10, **but transitively requires Compose 1.8** (it breaks the SharedTransition `state` → `sharedContentState` rename in `core_ui/.../CharacterCard.kt` + `LocationCard.kt`); nav **2.9.2** needs Kotlin 2.2 and **2.10.0-alphaXX** needs Kotlin 2.3 (both ABI-incompatible with 2.1.10). **There is no multiplatform-nav version that provides the required type-safe API while staying on CMP 1.7.3.**
> **Decision (user):** do the **CMP 1.7.3 → 1.8.x** (Kotlin / lifecycle / Compose) matrix bump as a **separate plan first**, then re-run 07b with `navigationMultiplatform` re-pinned to **2.9.0/2.9.1** (it becomes a clean drop-in). When re-running, **update Task 1's already-committed catalog entry** from `2.8.0-alpha10` to the chosen 2.9.x. See [TECH-DEBT #5](../TECH-DEBT.md) / ADR [007](../decisions/007-kmp-migration.md).

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace Google `androidx.navigation` with the JetBrains multiplatform `org.jetbrains.androidx.navigation` everywhere in one atomic commit; move the `core_ui` navigation SPI (`FeatureEntry`/entries/`NavHostControllerExt`) and the ViewModel-factory SPI (`ViewModelFactory`/`rememberFeatureViewModel`) from the `androidMain` shim into `commonMain`; flip `FeatureEntries` from `Class`- to `KClass`-keyed; move the six `*Entry` classes (the 06c `androidMain` shim) into `commonMain`; and rename `daggerViewModel` → `rememberFeatureViewModel`. The legacy Android app must assemble unchanged at the end, and `:core_ui:compileCommonMainKotlinMetadata` must prove the relocated SPI is Android-free.

**Architecture:** Second of four Plan-07 sub-plans (07a `di_dagger` ✅ → **07b navigation → `commonMain`** → 07c feature de-annotation → 07d `di_kotlininject`). Plan 06b deliberately parked the navigation SPI and the ViewModel factory in an `androidMain` shim because both were coupled to `java.lang.Class` (the `FeatureEntries` map key, `find()`/`findOrNull()` via `T::class.java`, `ViewModelFactory.create(Class<VM>)`) and to **Google** `androidx.navigation`; 06b's Global Constraint was *"navigation stays on Google `androidx.navigation` in the androidMain shim … the multiplatform-navigation swap is deferred to the coordinated Plan 07."* This sub-plan executes that swap. It is genuinely **atomic**: Google `androidx.navigation:navigation-compose` and JetBrains `org.jetbrains.androidx.navigation:navigation-compose` publish the *same* `androidx.navigation.*` package, so a module cannot link both — every consumer (`core_ui`, the six `*_api`, the six features, the `app`) must switch in the same commit. The `Class`→`KClass` flip travels with the move because `commonMain` has no `java.lang.Class`. On the Dagger side (legacy `di_dagger`), the internal multibindings stay `Class`-keyed (Dagger cannot produce `KClass` map keys), and a one-line bridge `@Provides` adapts them to the `commonMain` `KClass`-keyed `FeatureEntries`; `DaggerViewModelFactory.create` takes a `KClass` and converts to `.java` internally. This resolves [TECH-DEBT #5](../TECH-DEBT.md) (drops the pinned pre-release Google Navigation, per ADR [007](../decisions/007-kmp-migration.md)) and clears the "Plan 07 must account for this seam" warnings on TECH-DEBT #10/#11.

**Tech Stack:** Gradle 8.12, Kotlin 2.1.10 (multiplatform), AGP 8.8.2, JVM toolchain 21, Compose Multiplatform 1.7.3, `org.jetbrains.androidx.lifecycle` 2.8.4, **`org.jetbrains.androidx.navigation` 2.8.0-alpha10** (the navigation-compose version pinned to the CMP 1.7.3 matrix). Dagger 2.53.1 (KSP1) in `di_dagger` only. No `-Pstack` flip; `core_ui`/`*_api` are shared by both stacks. The legacy build (`./gradlew.bat :app:assembleDebug`) is the primary regression gate.

## Global Constraints

- **Legacy app stays green at every commit.** `./gradlew.bat :app:assembleDebug` is the primary gate.
- **The metadata compile is a required gate.** Every task that touches `core_ui` runs `./gradlew.bat :core_ui:compileCommonMainKotlinMetadata` — the only non-CI gate that proves the relocated SPI references no Android/JVM-only symbol (`java.lang.Class`, Google-only nav APIs).
- **The navigation swap is atomic.** No commit may have one module on Google `androidx.navigation` and another on `org.jetbrains.androidx.navigation`. After Task 2, **zero** modules reference `libs.androidx.navigation.compose`.
- **`commonMain` is free of `java.lang.Class` and Android.** The relocated SPI uses `kotlin.reflect.KClass`, multiplatform-lifecycle, and `org.jetbrains.androidx.navigation` only. `Class`/`.java`/`dagger.*` survive **only** inside `di_dagger` (androidMain).
- **Package names (FQNs) are unchanged for relocated files.** The nav-SPI and `*Entry` files keep their `package` lines; only their source-set/module location changes (the Plan 06b rule). The only renamed symbol is `daggerViewModel` → `rememberFeatureViewModel`.
- **No de-annotation, no feature `commonMain` move.** The six features stay legacy `src/main/java` with `@Inject`/`@AssistedInject` and `dagger-convention` — that is Plan 07c. 07b only renames their `daggerViewModel` call.
- **`di_dagger`'s internal multibindings stay `Class`-keyed.** Dagger cannot emit `KClass` map keys; do not try to make it. The `KClass`-keyed `FeatureEntries` is produced by a bridge `@Provides`; `DaggerViewModelFactory` keeps `Class`-keyed maps and converts the incoming `KClass` with `.java`.

---

## What moves and what changes (07b)

**`core_ui` — `androidMain` shim → `commonMain` (FQNs preserved):**
- `navigation/FeatureEntry.kt` **[edit: `Class`→`KClass`]** — the `FeatureEntries` typealias, `find()`/`findOrNull()`.
- `navigation/NavHostControllerExt.kt`, `navigation/typesafe/TypesafeComposableFeatureEntry.kt`, `navigation/string/StringComposableFeatureEntry.kt` — byte-identical moves.
- `di/NavigationProvider.kt` — byte-identical move (plain interface).
- `viewmodel/ViewModelFactory.kt` **[edit: `Class`→`KClass`]**, `viewmodel/ViewModelAssistedFactory.kt` (byte-identical), `viewmodel/ViewModelComposeExt.kt` **[edit: rename `daggerViewModel`→`rememberFeatureViewModel`, `Class`→`KClass`]**.

> `core_ui`'s `ui/filter/ScreenWidthDp.*` (TECH-DEBT #11) and `design_system`'s `utils/Composable.*` `isLandscape()` (TECH-DEBT #10) are **not** navigation and do **not** move — they remain `expect/actual` shims (CMP 1.7.3 has no common `WindowInfo.containerSize`). 07b only verifies they still compile and updates their TECH-DEBT notes.

**The six `*_api` — `androidMain` `*Entry` shim → `commonMain` (byte-identical moves):**
- `characters_list_api/.../CharactersListEntry.kt`, `character_detail_api/.../CharacterDetailEntry.kt`, `episodes_list_api/.../EpisodesListEntry.kt`, `episode_detail_api/.../EpisodeDetailEntry.kt`, `locations_list_api/.../LocationsListEntry.kt`, `location_detail_api/.../LocationDetailEntry.kt`.

**`di_dagger` (androidMain) — edits:**
- `coreui/viewmodel/di/DaggerViewModelFactory.kt` **[edit: `create(KClass…)` + `.java`]**.
- New: `coreui/navigation/FeatureEntriesModule.kt` — the `Class`→`KClass` bridge `@Provides`; added to `AppComponent.modules`.
- `coreui/viewmodel/di/ViewModelKey.kt`, `ViewModelAssistedFactoryKey.kt`, `coreui/di/FeatureEntryKey.kt` — **unchanged** (their `KClass` `@MapKey` value still yields a `Class` Dagger key, exactly as today).

**The six features (legacy) — one rename each:**
- `<F>EntryImpl.kt`: `daggerViewModel<…>` → `rememberFeatureViewModel<…>`.

**Build wiring:**
- Catalog: add `navigationMultiplatform` + `navigation-compose-mp`; remove `navigation` + `androidx-navigation-compose` (Task 3, resolving TECH-DEBT #5).
- `core_ui`, the six `*_api`, `app`: swap `libs.androidx.navigation.compose` → `libs.navigation.compose.mp` (and move it to the correct source set).

---

## File structure (Plan 07b)

**Catalog:**
- Modify: `gradle/libs.versions.toml`

**`core_ui`:**
- Modify: `sources/base/core_ui/build.gradle.kts`
- Move: `androidMain/.../{navigation,di/NavigationProvider.kt,viewmodel/{ViewModelFactory,ViewModelAssistedFactory,ViewModelComposeExt}.kt}` → `commonMain`
- Edit: `commonMain/.../navigation/FeatureEntry.kt`, `commonMain/.../viewmodel/ViewModelFactory.kt`, `commonMain/.../viewmodel/ViewModelComposeExt.kt`

**`*_api` (×6):**
- Modify: each `sources/api/<f>_api/build.gradle.kts`
- Move: each `androidMain/.../<F>Entry.kt` → `commonMain`

**`di_dagger`:**
- Edit: `sources/base/di_dagger/src/main/java/pl/mankevich/coreui/viewmodel/di/DaggerViewModelFactory.kt`
- Create: `sources/base/di_dagger/src/main/java/pl/mankevich/coreui/navigation/FeatureEntriesModule.kt`
- Edit: `sources/base/di_dagger/src/main/java/pl/mankevich/didagger/AppComponent.kt` (add `FeatureEntriesModule`)

**Features (×6) + app:**
- Edit: each `sources/feature/<f>/.../<F>EntryImpl.kt` (rename), `app/build.gradle.kts` (nav dep swap)

**TECH-DEBT:**
- Modify: `docs/TECH-DEBT.md` (#5 resolved; #10/#11 de-warned)

---

## Task 1: Add the multiplatform-navigation catalog entry

Additive only — declaring the JetBrains navigation artifact alongside the still-present Google one. Nothing consumes it yet.

**Files:**
- Modify: `gradle/libs.versions.toml`

**Interfaces:**
- Produces: catalog accessor `libs.navigation.compose.mp` (`org.jetbrains.androidx.navigation:navigation-compose:2.8.0-alpha10`).

- [ ] **Step 1: Add the version + library**

In `gradle/libs.versions.toml`, under `[versions]` add next to `lifecycleMultiplatform`:

```toml
navigationMultiplatform = "2.8.0-alpha10"   # org.jetbrains.androidx.navigation — pinned to the CMP 1.7.3 / lifecycle 2.8.4 matrix
```

Under `[libraries]` add next to the `lifecycle-*-mp` entries:

```toml
# Multiplatform navigation (JetBrains). Same androidx.navigation.* package as Google's navigation-compose,
# so it is a drop-in on the Android target and adds iOS/desktop. Replaces androidx-navigation-compose
# (the pinned 2.9.0-rc01, TECH-DEBT #5) in Plan 07b. Version must track the CMP matrix.
navigation-compose-mp = { group = "org.jetbrains.androidx.navigation", name = "navigation-compose", version.ref = "navigationMultiplatform" }
```

- [ ] **Step 2: Verify the catalog resolves**

Run: `./gradlew.bat help -q`
Expected: BUILD SUCCESSFUL. (A typo in the coordinate or `version.ref` fails here.)

- [ ] **Step 3: Commit**

```bash
git add gradle/libs.versions.toml
git commit -m "build: add org.jetbrains.androidx.navigation (navigation-compose-mp) catalog entry"
```

---

## Task 2: The atomic swap — nav SPI + ViewModel SPI → `commonMain`, `Class`→`KClass`, Google→JetBrains nav

One commit. The navigation library, the `FeatureEntries` key type, and the `*Entry` source-set all flip together; the legacy app re-greens at the end.

**Files:** as listed in "File structure" (excluding the catalog removal + TECH-DEBT, which are Task 3).

**Interfaces:**
- Consumes: `org.jetbrains.androidx.navigation` (`NavGraphBuilder`/`NavHostController`/`composable`/`navDeepLink`/`toRoute`); multiplatform-lifecycle `viewModel{}`/`createSavedStateHandle`.
- Produces: `commonMain` SPI — `FeatureEntries = Map<KClass<out FeatureEntry<*>>, FeatureEntry<*>>`, `find()`/`findOrNull()` (KClass), `ViewModelFactory.create(modelClass: KClass<VM>, handle)`, `rememberFeatureViewModel<VM>(factory)`; `di_dagger` — `FeatureEntriesModule.provideFeatureEntries(...)` and `DaggerViewModelFactory.create(KClass…)`.

- [ ] **Step 1: Move the `core_ui` navigation + ViewModel SPI into `commonMain`**

Run (PowerShell, from repo root):

```powershell
$cm = "sources/base/core_ui/src/commonMain/kotlin/pl/mankevich/coreui"
$am = "sources/base/core_ui/src/androidMain/kotlin/pl/mankevich/coreui"

git mv "$am/navigation" "$cm/navigation"
New-Item -ItemType Directory -Force "$cm/di" | Out-Null
git mv "$am/di/NavigationProvider.kt" "$cm/di/NavigationProvider.kt"
New-Item -ItemType Directory -Force "$cm/viewmodel" | Out-Null
git mv "$am/viewmodel/ViewModelFactory.kt"        "$cm/viewmodel/ViewModelFactory.kt"
git mv "$am/viewmodel/ViewModelAssistedFactory.kt" "$cm/viewmodel/ViewModelAssistedFactory.kt"
git mv "$am/viewmodel/ViewModelComposeExt.kt"     "$cm/viewmodel/ViewModelComposeExt.kt"
```

After this, `core_ui/androidMain` retains only `ui/filter/ScreenWidthDp.android.kt` (the TECH-DEBT #11 actual) and `res/values/strings.xml`. (`di/FeatureEntryKey.kt` and `viewmodel/di/*` already moved to `di_dagger` in Plan 07a.)

- [ ] **Step 2: Flip `FeatureEntries` to `KClass` in `FeatureEntry.kt`**

In `sources/base/core_ui/src/commonMain/kotlin/pl/mankevich/coreui/navigation/FeatureEntry.kt`, change the typealias and the two lookups (everything else in the file is unchanged):

- Add `import kotlin.reflect.KClass`.
- Typealias:
  ```kotlin
  typealias FeatureEntries = Map<KClass<out FeatureEntry<*>>, @JvmSuppressWildcards FeatureEntry<*>>
  ```
  (`kotlin.jvm.JvmSuppressWildcards` is available in `commonMain` — a no-op off-JVM.)
- `find()`/`findOrNull()`:
  ```kotlin
  inline fun <reified T : FeatureEntry<*>> FeatureEntries.find(): T =
      findOrNull() ?: error("Unable to find '${T::class}' in feature entries map.")

  inline fun <reified T : FeatureEntry<*>> FeatureEntries.findOrNull(): T? =
      this[T::class] as? T
  ```
  (was `T::class.java` / `this[T::class.java]`.)

- [ ] **Step 3: Flip `ViewModelFactory` to `KClass` and rename `daggerViewModel`**

Overwrite `sources/base/core_ui/src/commonMain/kotlin/pl/mankevich/coreui/viewmodel/ViewModelFactory.kt`:

```kotlin
package pl.mankevich.coreui.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import kotlin.reflect.KClass

interface ViewModelFactory {

    fun <VM : ViewModel> create(modelClass: KClass<VM>, handle: SavedStateHandle): VM
}
```

Overwrite `sources/base/core_ui/src/commonMain/kotlin/pl/mankevich/coreui/viewmodel/ViewModelComposeExt.kt`:

```kotlin
package pl.mankevich.coreui.viewmodel

import androidx.compose.runtime.Composable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
inline fun <reified VM : ViewModel> rememberFeatureViewModel(
    factory: ViewModelFactory
): VM = viewModel {
    factory.create(VM::class, createSavedStateHandle())
}
```

(`androidx.lifecycle.viewmodel.compose.viewModel` + `createSavedStateHandle` come from the multiplatform `lifecycle-viewmodel-compose`; passing `VM::class` (a `KClass`) keeps `commonMain` free of `java.lang.Class`. `ViewModelAssistedFactory.kt` is unchanged — it already takes only a `SavedStateHandle`.)

- [ ] **Step 4: Repoint `core_ui`'s build at multiplatform navigation**

Overwrite `sources/base/core_ui/build.gradle.kts` (moves `navigation` + `lifecycle-viewmodel-compose` from `androidMain` to `commonMain`, drops Google nav; the plugin list already lost `kmp-dagger-android-convention` in Plan 07a):

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-compose-convention")
    alias(libs.plugins.atomicfu)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":design_system"))
            implementation(project(":core"))                   // Logger seam
            implementation(libs.lifecycle.viewmodel.mp)        // MviViewModel: ViewModel + viewModelScope
            implementation(libs.lifecycle.runtime.compose.mp)  // MviContainer: collectAsStateWithLifecycle
            implementation(libs.lifecycle.viewmodel.compose.mp) // rememberFeatureViewModel: viewModel{} + createSavedStateHandle
            implementation(libs.navigation.compose.mp)         // navigation SPI: FeatureEntry / entries / NavHostControllerExt
            implementation(libs.coil.kt.compose)               // coil3 AsyncImage (multiplatform)
            implementation(libs.atomicfu)                      // SideEffects
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            implementation(libs.coil.kt.network.okhttp)        // legacy Android image fetcher (was applyCoil())
        }
    }
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.animation.ExperimentalSharedTransitionApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.ui.ExperimentalComposeUiApi",
        )
    }
}
```

- [ ] **Step 5: `core_ui` metadata + leaf compile gate**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :core_ui:compileCommonMainKotlinMetadata
./gradlew.bat :core_ui:compileKotlinDesktop
./gradlew.bat :core_ui:compileDebugKotlinAndroid
```

The **metadata** compile is the decisive gate: it proves the relocated nav + ViewModel SPI references no `java.lang.Class` and no Google-only navigation API. **If it fails with "unresolved reference" on `composable(route = …)`, `navDeepLink(route = …, basePath = …)`, or `toRoute`,** the JetBrains `navigation 2.8.0-alpha10` does not expose the type-safe non-reified overloads the SPI needs — **STOP and report**: this means the navigationMultiplatform version is off the CMP 1.7.3 matrix and must be re-pinned (do not downgrade individual modules). If it fails on `java.lang.Class` in `FeatureEntry`/`ViewModelFactory`, a Step 2/3 edit was missed.

- [ ] **Step 6: Move the six `*Entry` classes into `commonMain` and swap their build files**

Run (PowerShell):

```powershell
function Move-Entry($mod, $pkg, $file) {
  $base = "sources/api/$mod/src"
  New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich/$pkg" | Out-Null
  git mv "$base/androidMain/kotlin/pl/mankevich/$pkg/$file" "$base/commonMain/kotlin/pl/mankevich/$pkg/$file"
}
Move-Entry "characters_list_api" "characterslistapi" "CharactersListEntry.kt"
Move-Entry "character_detail_api" "characterdetailapi" "CharacterDetailEntry.kt"
Move-Entry "episodes_list_api"    "episodeslistapi"    "EpisodesListEntry.kt"
Move-Entry "episode_detail_api"   "episodedetailapi"   "EpisodeDetailEntry.kt"
Move-Entry "locations_list_api"   "locationslistapi"   "LocationsListEntry.kt"
Move-Entry "location_detail_api"  "locationdetailapi"  "LocationDetailEntry.kt"
```

Then overwrite **each** `sources/api/<f>_api/build.gradle.kts` to move navigation + `core_ui` from `androidMain` to `commonMain`. The shape is identical for all six; the `characters_list_api` version:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
            implementation(project(":core"))
            api(libs.navigation.compose.mp)       // *Entry: NavDeepLink/navDeepLink + extends core_ui's TypesafeComposableFeatureEntry
            implementation(project(":core_ui"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
```

Apply the identical edit to `character_detail_api`, `episodes_list_api`, `episode_detail_api`, `locations_list_api`, and `location_detail_api` (only the module directory differs; every one had the same `androidMain { api(libs.androidx.navigation.compose); implementation(project(":core_ui")) }` block and the same `commonMain` `serialization.json` + `:core` deps). The `androidMain.dependencies { … }` block is deleted from each. (`navigation-compose-mp` is `api` so the feature modules still receive `androidx.navigation` transitively; `*_api` needs no Compose compiler — the `*Entry` declares no `@Composable` body, exactly as the 06c androidMain version did.)

- [ ] **Step 7: Bridge Dagger's `Class`-keyed multibinding to the `KClass`-keyed `FeatureEntries`**

Create `sources/base/di_dagger/src/main/java/pl/mankevich/coreui/navigation/FeatureEntriesModule.kt`:

```kotlin
package pl.mankevich.coreui.navigation

import dagger.Module
import dagger.Provides
import pl.mankevich.core.di.FeatureScope

// Dagger emits Class-keyed multibindings (a @MapKey KClass value is unwrapped to java.lang.Class), but
// the commonMain FeatureEntries typealias is now KClass-keyed. This bridge adapts the internal
// Class-keyed map to the public KClass-keyed type. Lives in di_dagger (androidMain) where Class exists.
@Module
object FeatureEntriesModule {

    @Provides
    @FeatureScope
    fun provideFeatureEntries(
        entries: Map<Class<out FeatureEntry<*>>, @JvmSuppressWildcards FeatureEntry<*>>
    ): FeatureEntries = entries.mapKeys { (clazz, _) -> clazz.kotlin }
}
```

(`@FeatureEntryKey(XEntry::class)` still produces `Class<out FeatureEntry<*>>` keys — unchanged — so the six `@IntoMap` bindings in the `*EntryModule`s feed `entries` directly. `clazz.kotlin` converts each to `KClass`.)

- [ ] **Step 8: Add `FeatureEntriesModule` to `AppComponent`**

In `sources/base/di_dagger/src/main/java/pl/mankevich/didagger/AppComponent.kt`, add the import and the module entry:

- Add `import pl.mankevich.coreui.navigation.FeatureEntriesModule`.
- In the `@Component(modules = [ … ])` list, add `FeatureEntriesModule::class` directly after `NavigationModule::class`:

```kotlin
    modules = [
        NavigationModule::class,
        FeatureEntriesModule::class,
        ViewModelFactoryModule::class,
        CharactersListViewModelModule::class,
        CharacterDetailViewModelModule::class,
        EpisodesListViewModelModule::class,
        EpisodeDetailViewModelModule::class,
        LocationsListViewModelModule::class,
        LocationDetailViewModelModule::class,
    ]
```

(Now `AppComponent.featureEntries`, inherited from `NavigationProvider`, is satisfied by `provideFeatureEntries` instead of the raw multibinding, matching the new `KClass`-keyed `FeatureEntries` type.)

- [ ] **Step 9: Flip `DaggerViewModelFactory.create` to `KClass`**

Overwrite `sources/base/di_dagger/src/main/java/pl/mankevich/coreui/viewmodel/di/DaggerViewModelFactory.kt` (the internal maps stay `Class`-keyed; only `create` changes signature and converts with `.java`):

```kotlin
package pl.mankevich.coreui.viewmodel.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.ViewModelFactory
import javax.inject.Inject
import javax.inject.Provider
import kotlin.reflect.KClass

class DaggerViewModelFactory @Inject constructor(
    private val assistedFactoryMap: Map<Class<out ViewModel>, @JvmSuppressWildcards Provider<ViewModelAssistedFactory<out ViewModel>>>,
    private val viewModelProviders: Map<Class<out ViewModel>, @JvmSuppressWildcards Provider<ViewModel>>
) : ViewModelFactory {

    override fun <VM : ViewModel> create(modelClass: KClass<VM>, handle: SavedStateHandle): VM {
        val javaClass = modelClass.java
        val viewModel =
            createAssistedInjectViewModel(javaClass, handle)
                ?: createInjectViewModel(javaClass)
                ?: throw IllegalArgumentException("Unknown model class $modelClass")

        try {
            @Suppress("UNCHECKED_CAST")
            return viewModel as VM
        } catch (e: Exception) {
            throw RuntimeException(e)
        }
    }

    /**
     * Creates ViewModel based on @AssistedInject constructor and its factory
     */
    private fun <T : ViewModel?> createAssistedInjectViewModel(
        modelClass: Class<T>,
        handle: SavedStateHandle
    ): ViewModel? {
        val creator =
            assistedFactoryMap[modelClass] ?: assistedFactoryMap.asIterable().firstOrNull {
                modelClass.isAssignableFrom(it.key)
            }?.value ?: return null

        return creator.get().create(handle)
    }

    /**
     * Creates ViewModel based on regular Dagger @Inject constructor
     */
    private fun <T : ViewModel?> createInjectViewModel(modelClass: Class<T>): ViewModel? {
        val creator = viewModelProviders[modelClass]
            ?: viewModelProviders.asIterable()
                .firstOrNull { modelClass.isAssignableFrom(it.key) }?.value
            ?: return null

        return creator.get()
    }
}
```

(Only the `override fun create` signature + the `val javaClass = modelClass.java` line changed; the two private `Class`-based helpers are untouched. `ViewModelKey`/`ViewModelAssistedFactoryKey` keep emitting `Class` keys, so `assistedFactoryMap`/`viewModelProviders` stay `Class`-keyed.)

- [ ] **Step 10: Rename `daggerViewModel` → `rememberFeatureViewModel` in the six `*EntryImpl`**

In each of the six `*EntryImpl.kt`, change the import `import pl.mankevich.coreui.viewmodel.daggerViewModel` → `import pl.mankevich.coreui.viewmodel.rememberFeatureViewModel`, and change the call `daggerViewModel<XViewModel>(...)` → `rememberFeatureViewModel<XViewModel>(...)`. The argument (`factory = dependenciesProvider.getViewModelFactory()`, from Plan 07a) is unchanged. Files:

- `sources/feature/characters_list/src/main/java/pl/mankevich/characterslist/CharactersListEntryImpl.kt` — `rememberFeatureViewModel<CharactersListViewModel>`
- `sources/feature/character_detail/src/main/java/pl/mankevich/characterdetail/CharacterDetailEntryImpl.kt` — `rememberFeatureViewModel<CharacterDetailViewModel>`
- `sources/feature/episodes_list/src/main/java/pl/mankevich/episodeslist/EpisodesListEntryImpl.kt` — `rememberFeatureViewModel<EpisodesListViewModel>`
- `sources/feature/episode_detail/src/main/java/pl/mankevich/episodedetail/EpisodeDetailEntryImpl.kt` — `rememberFeatureViewModel<EpisodeDetailViewModel>`
- `sources/feature/locations_list/src/main/java/pl/mankevich/locationslist/LocationsListEntryImpl.kt` — `rememberFeatureViewModel<LocationsListViewModel>`
- `sources/feature/location_detail/src/main/java/pl/mankevich/locationdetail/LocationDetailEntryImpl.kt` — `rememberFeatureViewModel<LocationDetailViewModel>`

- [ ] **Step 11: Swap the app's navigation dependency**

In `app/build.gradle.kts`, change the navigation line:

```kotlin
    implementation(libs.navigation.compose.mp)
```

(was `implementation(libs.androidx.navigation.compose)`). The app's `Navigation.kt`/`TopLevelDestination.kt` keep their `androidx.navigation.*` imports — they now resolve against the JetBrains artifact's Android target. No source change in `app`.

- [ ] **Step 12: Verify no module still references Google navigation**

Run (expects **no** matches):

```
git grep -n "androidx.navigation.compose" -- "**/build.gradle.kts"
```

A match means a `*_api`/`core_ui`/`app` build file still points at `libs.androidx.navigation.compose` — fix before the gate. (Source `import androidx.navigation.*` lines are expected and correct — they resolve to the multiplatform artifact.)

- [ ] **Step 13: Metadata + regression gate**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :core_ui:compileCommonMainKotlinMetadata
./gradlew.bat :characters_list_api:compileCommonMainKotlinMetadata
./gradlew.bat :app:assembleDebug
```

The two metadata compiles prove `core_ui` and a representative `*_api` host their SPI/`*Entry` in `commonMain` with no Android/JVM-only symbol. `:app:assembleDebug` proves the whole atomic swap holds end-to-end: Dagger still builds `DaggerAppComponent` (now with the `FeatureEntriesModule` bridge + `KClass`-based `DaggerViewModelFactory`), the six features compile against the relocated `commonMain` SPI + `rememberFeatureViewModel`, and the app links a single navigation artifact. **If `:app:assembleDebug` fails with a duplicate-class error for `androidx.navigation.*`,** a build file still pulls Google nav (re-run Step 12). **If it fails with `unresolved reference: daggerViewModel`,** a Step 10 rename was missed. Allow a generous timeout (e.g. 600000 ms).

- [ ] **Step 14: Commit**

```bash
git add -A
git commit -m "refactor(navigation): move the core_ui nav + ViewModel SPI and the six *Entry into commonMain on org.jetbrains.androidx.navigation; FeatureEntries Class->KClass; daggerViewModel->rememberFeatureViewModel"
```

---

## Task 3: Retire Google navigation from the catalog (TECH-DEBT #5) and de-warn #10/#11

After Task 2 nothing uses `libs.androidx.navigation.compose`. Remove it + the pinned `navigation = "2.9.0-rc01"` version to resolve TECH-DEBT #5, and drop the now-handled "Plan 07 must account for this seam" warnings on #10/#11.

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `docs/TECH-DEBT.md`

- [ ] **Step 1: Confirm Google nav is unreferenced, then remove it from the catalog**

Run (expects **no** matches):

```
git grep -n "androidx-navigation-compose\|libs.androidx.navigation.compose"
```

If empty, in `gradle/libs.versions.toml` delete the `navigation = "2.9.0-rc01"` line from `[versions]` and the `androidx-navigation-compose = { … }` line from `[libraries]`.

- [ ] **Step 2: Resolve TECH-DEBT #5 and de-warn #10/#11**

In `docs/TECH-DEBT.md`:

- **#5 (Navigation Compose pinned to a pre-release version):** prepend `**RESOLVED (Plan 07b, 2026-06-27):** migrated to `org.jetbrains.androidx.navigation` 2.8.0-alpha10 (CMP 1.7.3 matrix); the Google `androidx.navigation` 2.9.0-rc01 pin is removed. ` to the item body. (Keep the historical note for context.)
- **#10 (`design_system` `isLandscape()` shim)** and **#11 (`core_ui` `screenWidthDp()` shim):** delete the sentence "**Plan 07's androidMain-shim-deletion pass currently lists only the 04/05/06b shims — it must also account for this `design_system` shim** so it is not orphaned." (and the analogous sentence in #11). Replace each with: "Plan 07a/07b left this `expect/actual` seam in place (it is UI, not DI/navigation); it remains the active mechanism at CMP 1.7.3 and is a recheck candidate at Plan 10's iOS QA."

- [ ] **Step 3: Verify the seams still compile and the app is green**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :design_system:compileCommonMainKotlinMetadata
./gradlew.bat :core_ui:compileCommonMainKotlinMetadata
./gradlew.bat :app:assembleDebug
```

(The two metadata compiles confirm the `isLandscape()`/`screenWidthDp()` `expect/actual` shims are intact after the navigation move; `:app:assembleDebug` confirms the catalog removal broke nothing.)

- [ ] **Step 4: Commit**

```bash
git add gradle/libs.versions.toml docs/TECH-DEBT.md
git commit -m "build: drop the pinned Google androidx.navigation from the catalog (resolves TECH-DEBT #5); de-warn #10/#11"
```

---

## Self-review notes (for the executor)

- **Spec coverage:** the 06b/06c "deferred to Plan 07" navigation items are all here — `FeatureEntries` `Class`→`KClass` (Task 2 Step 2), nav SPI + `*Entry` → `commonMain` (Steps 1, 6), Google→JetBrains nav swap (Steps 4, 6, 11), `daggerViewModel`→`rememberFeatureViewModel` (Steps 3, 10), `ViewModelFactory.create(KClass)` (Steps 3, 9). TECH-DEBT #5 is resolved (Task 3); #10/#11 are de-warned (the seams are UI, untouched by the nav move). Feature `commonMain` move + de-annotation remain Plan 07c; `di_kotlininject` remains Plan 07d.
- **Atomicity honoured:** the navigation-library flip is a single commit (Task 2); Step 12 + the Step 13 duplicate-class check guard against a mixed state. No commit links two `androidx.navigation.*` artifacts.
- **Dagger reality respected:** the internal multibindings stay `Class`-keyed (Dagger cannot emit `KClass` keys); the `KClass` boundary is produced by `FeatureEntriesModule.provideFeatureEntries` and consumed by `DaggerViewModelFactory.create(KClass).java`. `FeatureEntryKey`/`ViewModelKey`/`ViewModelAssistedFactoryKey` are unchanged — their `KClass` `@MapKey` value already unwraps to a `Class` key (proven by the working pre-07b graph).
- **Metadata gate first:** `:core_ui:compileCommonMainKotlinMetadata` runs at Steps 5 and 13 — the carry-over Plan 05/06b rule and the only local proof that the relocated SPI is `Class`-free and uses only multiplatform-nav APIs. The explicit "STOP and report" on a missing type-safe-nav overload flags the one real external risk (navigationMultiplatform version drift off the CMP 1.7.3 matrix).
- **Type consistency:** `FeatureEntries = Map<KClass<out FeatureEntry<*>>, FeatureEntry<*>>` matches `find()`/`findOrNull()`'s `this[T::class]` and `FeatureEntriesModule`'s `mapKeys { it.key.kotlin }` output; `ViewModelFactory.create(modelClass: KClass<VM>, handle)` matches `rememberFeatureViewModel`'s `factory.create(VM::class, createSavedStateHandle())` and `DaggerViewModelFactory`'s `override`; the six `*EntryImpl` call `rememberFeatureViewModel<XViewModel>(factory = dependenciesProvider.getViewModelFactory())` (07a's centralised factory).
- **No placeholders:** every changed file is shown in full or as exact line edits; the six `*_api` build swaps and six `*EntryImpl` renames are enumerated individually.
