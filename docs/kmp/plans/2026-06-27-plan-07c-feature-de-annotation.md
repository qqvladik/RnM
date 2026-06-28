# KMP Migration — Plan 07c: feature modules → `commonMain` + de-annotation

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Strip every Dagger/`javax.inject` annotation from the six feature modules (`@AssistedInject`/`@Assisted`/`@AssistedFactory` on the ViewModels, `@Inject` on the `*EntryImpl`s), recreate their bindings as plain `@Provides` inside `di_dagger`, and move the six features from legacy `src/main/java` to KMP `commonMain` (and migrate the `dependencies` module to KMP so `commonMain` can reach `LocalDependenciesProvider`). The legacy Android app must assemble unchanged at the end, and each migrated feature's `commonMain` must metadata-compile Android-free.

**Architecture:** Third of four Plan-07 sub-plans (07a `di_dagger` ✅ → 07b navigation→`commonMain` ✅ → **07c feature de-annotation** → 07d `di_kotlininject`). ADR [007](../decisions/007-kmp-migration.md) §3: implementation/feature classes "lose all framework DI annotations and expose **plain constructors**; the DI graph itself moves into the two wiring modules." Plans 04/05 already did this for repositories/use-cases/mappers; this sub-plan finishes the job for the **feature** ViewModels and `*EntryImpl`s — the last annotated impls. Two unblocking facts make it possible now: (1) 07b moved the `core_ui` navigation + ViewModel SPI (and the six `*Entry`) into `commonMain` on multiplatform navigation, so every type a feature references is now multiplatform; (2) `provideContext()` is used **only** by Dagger plumbing (`StorageRoomComponent`/`NetworkRetrofitComponent`/`AppComponent` component-dependencies) — no UI code calls it — so `DependenciesProvider` can drop its `AndroidDependenciesProvider` supertype and become a pure `commonMain` interface, letting `:dependencies` and the features compile in `commonMain` **without** the full `PlatformProvider` refactor (that stays Plan 07d/08). The de-annotated ViewModels keep plain constructors `(savedStateHandle, useCase…)`; `di_dagger`'s `*ViewModelModule` provides an anonymous `ViewModelAssistedFactory` that calls that constructor; the nested `@AssistedFactory Factory` interface is deleted.

**Tech Stack:** Gradle 8.12, Kotlin 2.1.10 (multiplatform), AGP 8.8.2, JVM toolchain 21, Compose Multiplatform 1.7.3, `org.jetbrains.androidx.lifecycle` 2.8.4, `org.jetbrains.androidx.navigation` 2.8.0-alpha10 (07b), **`androidx.paging` 3.3.6** (`paging-common` + `paging-compose`, the KMP artifacts the `data` layer already uses in `commonMain`), coil3. Dagger 2.53.1 in `di_dagger` only. Legacy build (`:app:assembleDebug`) is the primary gate.

## Global Constraints

- **Legacy app stays green at every commit.** `./gradlew.bat :app:assembleDebug` is the primary gate.
- **Metadata compile is required for every migrated feature.** `./gradlew.bat :<feature>:compileCommonMainKotlinMetadata` proves the moved code references no Android/JVM-only symbol.
- **`commonMain` is free of Android, `java.lang.Class`, and DI frameworks.** No `dagger.*`, no `javax.inject.*`, no `dagger.assisted.*` anywhere in `sources/feature/**` or `sources/base/dependencies/**` after this plan. Those survive only in `di_dagger` (androidMain).
- **Package names (FQNs) are unchanged for relocated files.** The feature packages keep their `package` lines; only the source set changes (the 06b rule). The de-annotation removes annotations + the nested `Factory`; it renames nothing.
- **No new navigation/DI behaviour.** This plan only de-annotates + relocates. The Dagger graph wiring (07a) and the navigation swap (07b) are unchanged; `di_dagger`'s `*EntryModule`/`*ViewModelModule` change binding *style* (`@Binds` interface → `@Provides` object) but produce the identical `FeatureEntries`/VM maps.
- **`di_kotlininject` is Plan 07d.** Do not create the kmp DI graph here.

---

## What changes (07c)

**`:dependencies` → KMP (Task 1):**
- `DependenciesProvider.kt` **[edit]** → `commonMain`, drop the `AndroidDependenciesProvider` supertype; `LocalDependenciesProvider` travels with it.
- `App.kt` → `androidMain` (uses `android.app.Application`).
- `build.gradle.kts` **[edit]** → `kmp-module-convention` + `kmp-compose-convention`.

**Each feature (×6) — de-annotate (Task 2, features still legacy Android):**
- `<F>ViewModel.kt` **[edit]**: remove `@AssistedInject`/`@Assisted`/`@AssistedFactory` + the three `dagger.assisted.*` imports + the `ViewModelAssistedFactory` import + the nested `Factory` interface → plain constructor.
- `<F>EntryImpl.kt` **[edit]**: remove `@Inject` + the `javax.inject.Inject` import.
- `di_dagger`'s `<F>ViewModelModule.kt` **[rewrite]**: `@Module interface` (`@Binds`) → `@Module object` (`@Provides` building an anonymous `ViewModelAssistedFactory`).
- `di_dagger`'s `<F>EntryModule.kt` **[rewrite]**: `@Module interface` (`@Binds`) → `@Module object` (`@Provides` constructing `<F>EntryImpl()`).

**Each feature (×6) — relocate (Task 3):**
- `src/main/java/**` → `src/commonMain/kotlin/**`; delete `src/main/AndroidManifest.xml`.
- `build.gradle.kts` **[rewrite]**: `android-module-convention`+`compose-ui-convention`+`dagger-convention` → `kmp-module-convention`+`kmp-compose-convention`; KMP lifecycle/paging/coil deps.

---

## File structure (Plan 07c)

**`:dependencies`:**
- Modify: `sources/base/dependencies/build.gradle.kts`
- Move + edit: `.../DependenciesProvider.kt` → `commonMain`; `.../App.kt` → `androidMain`

**Per feature `<f>` ∈ {characters_list, character_detail, episodes_list, episode_detail, locations_list, location_detail}:**
- Edit: `sources/feature/<f>/.../<F>ViewModel.kt`, `.../<F>EntryImpl.kt`
- Rewrite: `sources/base/di_dagger/src/main/java/pl/mankevich/<f-pkg>/di/<F>ViewModelModule.kt`, `<F>EntryModule.kt`
- Rewrite: `sources/feature/<f>/build.gradle.kts`
- Move: `sources/feature/<f>/src/main/java/**` → `src/commonMain/kotlin/**`; delete `src/main/AndroidManifest.xml`

**TECH-DEBT:**
- Modify: `docs/TECH-DEBT.md` (#7 note)

---

## Task 1: Migrate `:dependencies` to KMP

`DependenciesProvider` drops `AndroidDependenciesProvider` (only DI plumbing used `provideContext()`, never UI), becoming a pure `commonMain` interface so features can reach it from `commonMain`. The legacy `AppComponent` keeps its separate `@Component(dependencies = [AndroidDependenciesProvider, …])` component-dependency for `Context`, so the graph is unaffected.

**Files:**
- Modify: `sources/base/dependencies/build.gradle.kts`
- Move + edit: `DependenciesProvider.kt` → `commonMain`; `App.kt` → `androidMain`

**Interfaces:**
- Produces: `commonMain` `DependenciesProvider : NavigationProvider, DomainProvider { fun getViewModelFactory(): ViewModelFactory }` + `LocalDependenciesProvider`.

- [ ] **Step 1: Move the two files into the KMP source sets**

Run (PowerShell, from repo root):

```powershell
$base = "sources/base/dependencies/src"
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich/dependencies" | Out-Null
New-Item -ItemType Directory -Force "$base/androidMain/kotlin/pl/mankevich/dependencies" | Out-Null
git mv "$base/main/java/pl/mankevich/dependencies/DependenciesProvider.kt" "$base/commonMain/kotlin/pl/mankevich/dependencies/DependenciesProvider.kt"
git mv "$base/main/java/pl/mankevich/dependencies/App.kt"                  "$base/androidMain/kotlin/pl/mankevich/dependencies/App.kt"
if (Test-Path "$base/main/AndroidManifest.xml") { git rm "$base/main/AndroidManifest.xml" }
if (Test-Path "$base/main") { Remove-Item -Recurse -Force "$base/main" }
```

- [ ] **Step 2: Drop `AndroidDependenciesProvider` from `DependenciesProvider`**

Overwrite `sources/base/dependencies/src/commonMain/kotlin/pl/mankevich/dependencies/DependenciesProvider.kt`:

```kotlin
package pl.mankevich.dependencies

import androidx.compose.runtime.staticCompositionLocalOf
import pl.mankevich.coreui.di.NavigationProvider
import pl.mankevich.coreui.viewmodel.ViewModelFactory
import pl.mankevich.domainapi.di.DomainProvider

interface DependenciesProvider :
    NavigationProvider,
    DomainProvider {

    fun getViewModelFactory(): ViewModelFactory
}

val LocalDependenciesProvider = staticCompositionLocalOf<DependenciesProvider> {
    error("No dependencies provider found!")
}
```

(`NavigationProvider` + `ViewModelFactory` are `commonMain` in `core_ui` after 07b; `DomainProvider` is `commonMain` in `domain_api`. `provideContext()` is gone from this interface — verified unused by UI in 07c's analysis. `App.kt` is unchanged; it already lives in `androidMain` now.)

- [ ] **Step 3: Swap the build file to KMP**

Overwrite `sources/base/dependencies/build.gradle.kts`:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-compose-convention")   // staticCompositionLocalOf (compose.runtime)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core"))         // re-exported util/Constants used by features
            api(project(":core_ui"))      // NavigationProvider + ViewModelFactory
            api(project(":domain_api"))   // DomainProvider + use-case interfaces
        }
    }
}
```

- [ ] **Step 4: Metadata + regression gate**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :dependencies:compileCommonMainKotlinMetadata
./gradlew.bat :app:assembleDebug
```

The metadata compile proves `DependenciesProvider` is Android-free. `:app:assembleDebug` proves the still-legacy features + `di_dagger` (whose `AppComponent : DependenciesProvider`) compile against the KMP `:dependencies` — `AppComponent` now satisfies only `NavigationProvider`/`DomainProvider`/`getViewModelFactory()` (it already did), and reaches `Context` via its untouched `AndroidDependenciesProvider` component-dependency. If `:app:assembleDebug` fails with "object is not abstract … does not implement provideContext", a stale reference to `DependenciesProvider.provideContext()` exists — find it with `git grep -n "\.provideContext()"` (expected: only `di_dagger`/`remote_retrofit` internal DI, which use the `AndroidDependenciesProvider` type directly, not `DependenciesProvider`).

- [ ] **Step 5: Commit**

```bash
git add -A
git commit -m "refactor(dependencies): migrate to KMP — DependenciesProvider -> commonMain (drop AndroidDependenciesProvider), App.kt -> androidMain"
```

---

## Task 2: De-annotate the six ViewModels + `*EntryImpl`s and rebind them in `di_dagger`

Features stay legacy Android here — this task only removes annotations and flips the `di_dagger` binding style. Doing it before the `commonMain` move keeps the two concerns (DI vs. source-set) independently reviewable. All four edits per feature land together because Dagger validates the graph at compile time.

**Files:** the six `<F>ViewModel.kt`, six `<F>EntryImpl.kt`, and the twelve `di_dagger` `<F>{ViewModel,Entry}Module.kt`.

**Interfaces:**
- Produces: plain `<F>ViewModel(savedStateHandle, useCase…)` constructors; `di_dagger` `@Provides` factories that build them.

- [ ] **Step 1: De-annotate the six ViewModels**

Apply the **identical transformation** to each `<F>ViewModel.kt`: (a) delete the imports `dagger.assisted.Assisted`, `dagger.assisted.AssistedFactory`, `dagger.assisted.AssistedInject`, and `pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory`; (b) delete the `@AssistedInject` modifier before `constructor` and the `@Assisted` before `savedStateHandle`; (c) delete the nested `@AssistedFactory interface Factory : ViewModelAssistedFactory<<F>ViewModel>` block. The constructor parameters and body are unchanged. After the edit each class header reads:

- `characters_list/.../CharactersListViewModel.kt`:
  ```kotlin
  class CharactersListViewModel(
      private val savedStateHandle: SavedStateHandle,
      private val loadCharactersListUseCase: LoadCharactersListUseCase,
  ) : CharactersListMviViewModel(
      initialStateWithEffects = CharactersListStateWithEffects(
          state = CharactersListState()
      )
  ) {
  ```
- `character_detail/.../CharacterDetailViewModel.kt`:
  ```kotlin
  class CharacterDetailViewModel(
      private val savedStateHandle: SavedStateHandle,
      private val loadCharacterDetailUseCase: LoadCharacterDetailUseCase,
      private val loadEpisodesByCharacterIdUseCase: LoadEpisodesByCharacterIdUseCase,
  ) : CharacterDetailMviViewModel(
      initialStateWithEffects = CharacterDetailStateWithEffects(
          state = CharacterDetailState()
      )
  ) {
  ```
- `episodes_list/.../EpisodesListViewModel.kt`:
  ```kotlin
  class EpisodesListViewModel(
      private val savedStateHandle: SavedStateHandle,
      private val loadEpisodesListUseCase: LoadEpisodesListUseCase,
  ) : EpisodesListMviViewModel(
      initialStateWithEffects = EpisodesListStateWithEffects(
          state = EpisodesListState(),
      )
  ) {
  ```
- `episode_detail/.../EpisodeDetailViewModel.kt`:
  ```kotlin
  class EpisodeDetailViewModel(
      private val savedStateHandle: SavedStateHandle,
      private val loadEpisodeDetailUseCase: LoadEpisodeDetailUseCase,
      private val loadCharactersByEpisodeIdUseCase: LoadCharactersByEpisodeIdUseCase,
  ) : EpisodeDetailMviViewModel(
      initialStateWithEffects = EpisodeDetailStateWithEffects(
          state = EpisodeDetailState(),
      )
  ) {
  ```
- `locations_list/.../LocationsListViewModel.kt`:
  ```kotlin
  class LocationsListViewModel(
      private val savedStateHandle: SavedStateHandle,
      private val loadLocationsListUseCase: LoadLocationsListUseCase,
  ) : LocationsListMviViewModel(
      initialStateWithEffects = LocationsListStateWithEffects(
          state = LocationsListState(),
      )
  ) {
  ```
- `location_detail/.../LocationDetailViewModel.kt`:
  ```kotlin
  class LocationDetailViewModel(
      private val savedStateHandle: SavedStateHandle,
      private val loadLocationDetailUseCase: LoadLocationDetailUseCase,
      private val loadCharactersByLocationIdUseCase: LoadCharactersByLocationIdUseCase,
  ) : LocationDetailMviViewModel(
      initialStateWithEffects = LocationDetailStateWithEffects(
          state = LocationDetailState(),
      )
  ) {
  ```

- [ ] **Step 2: De-annotate the six `*EntryImpl`s**

In each `<F>EntryImpl.kt`: delete `import javax.inject.Inject` and change the class header `class <F>EntryImpl @Inject constructor() : <F>Entry()` → `class <F>EntryImpl : <F>Entry()`. (The `AnimatedComposable` body — `rememberFeatureViewModel<<F>ViewModel>(factory = dependenciesProvider.getViewModelFactory())` from 07a/07b — is unchanged.) Files: `CharactersListEntryImpl.kt`, `CharacterDetailEntryImpl.kt`, `EpisodesListEntryImpl.kt`, `EpisodeDetailEntryImpl.kt`, `LocationsListEntryImpl.kt`, `LocationDetailEntryImpl.kt`.

- [ ] **Step 3: Rewrite the six `di_dagger` `*ViewModelModule`s (`@Binds` → `@Provides`)**

Overwrite each file under `sources/base/di_dagger/src/main/java/pl/mankevich/<f-pkg>/di/`. Each provides an anonymous `ViewModelAssistedFactory` that injects the use case(s) and calls the plain constructor with the assisted `SavedStateHandle`:

`characterslist/di/CharactersListViewModelModule.kt`:
```kotlin
package pl.mankevich.characterslist.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.characterslist.presentation.viewmodel.CharactersListViewModel
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.di.ViewModelAssistedFactoryKey
import pl.mankevich.domainapi.usecase.LoadCharactersListUseCase

@Module
object CharactersListViewModelModule {

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(CharactersListViewModel::class)
    fun provideCharactersListViewModelFactory(
        loadCharactersListUseCase: LoadCharactersListUseCase,
    ): ViewModelAssistedFactory<out ViewModel> =
        object : ViewModelAssistedFactory<CharactersListViewModel> {
            override fun create(handle: SavedStateHandle): CharactersListViewModel =
                CharactersListViewModel(handle, loadCharactersListUseCase)
        }
}
```

`characterdetail/di/CharacterDetailViewModelModule.kt`:
```kotlin
package pl.mankevich.characterdetail.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.characterdetail.presentation.viewmodel.CharacterDetailViewModel
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.di.ViewModelAssistedFactoryKey
import pl.mankevich.domainapi.usecase.LoadCharacterDetailUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodesByCharacterIdUseCase

@Module
object CharacterDetailViewModelModule {

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(CharacterDetailViewModel::class)
    fun provideCharacterDetailViewModelFactory(
        loadCharacterDetailUseCase: LoadCharacterDetailUseCase,
        loadEpisodesByCharacterIdUseCase: LoadEpisodesByCharacterIdUseCase,
    ): ViewModelAssistedFactory<out ViewModel> =
        object : ViewModelAssistedFactory<CharacterDetailViewModel> {
            override fun create(handle: SavedStateHandle): CharacterDetailViewModel =
                CharacterDetailViewModel(handle, loadCharacterDetailUseCase, loadEpisodesByCharacterIdUseCase)
        }
}
```

`episodeslist/di/EpisodesListViewModelModule.kt`:
```kotlin
package pl.mankevich.episodeslist.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.di.ViewModelAssistedFactoryKey
import pl.mankevich.episodeslist.presentation.viewmodel.EpisodesListViewModel
import pl.mankevich.domainapi.usecase.LoadEpisodesListUseCase

@Module
object EpisodesListViewModelModule {

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(EpisodesListViewModel::class)
    fun provideEpisodesListViewModelFactory(
        loadEpisodesListUseCase: LoadEpisodesListUseCase,
    ): ViewModelAssistedFactory<out ViewModel> =
        object : ViewModelAssistedFactory<EpisodesListViewModel> {
            override fun create(handle: SavedStateHandle): EpisodesListViewModel =
                EpisodesListViewModel(handle, loadEpisodesListUseCase)
        }
}
```

`episodedetail/di/EpisodeDetailViewModelModule.kt`:
```kotlin
package pl.mankevich.episodedetail.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.di.ViewModelAssistedFactoryKey
import pl.mankevich.episodedetail.presentation.viewmodel.EpisodeDetailViewModel
import pl.mankevich.domainapi.usecase.LoadCharactersByEpisodeIdUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodeDetailUseCase

@Module
object EpisodeDetailViewModelModule {

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(EpisodeDetailViewModel::class)
    fun provideEpisodeDetailViewModelFactory(
        loadEpisodeDetailUseCase: LoadEpisodeDetailUseCase,
        loadCharactersByEpisodeIdUseCase: LoadCharactersByEpisodeIdUseCase,
    ): ViewModelAssistedFactory<out ViewModel> =
        object : ViewModelAssistedFactory<EpisodeDetailViewModel> {
            override fun create(handle: SavedStateHandle): EpisodeDetailViewModel =
                EpisodeDetailViewModel(handle, loadEpisodeDetailUseCase, loadCharactersByEpisodeIdUseCase)
        }
}
```

`locationslist/di/LocationsListViewModelModule.kt`:
```kotlin
package pl.mankevich.locationslist.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.di.ViewModelAssistedFactoryKey
import pl.mankevich.locationslist.presentation.viewmodel.LocationsListViewModel
import pl.mankevich.domainapi.usecase.LoadLocationsListUseCase

@Module
object LocationsListViewModelModule {

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(LocationsListViewModel::class)
    fun provideLocationsListViewModelFactory(
        loadLocationsListUseCase: LoadLocationsListUseCase,
    ): ViewModelAssistedFactory<out ViewModel> =
        object : ViewModelAssistedFactory<LocationsListViewModel> {
            override fun create(handle: SavedStateHandle): LocationsListViewModel =
                LocationsListViewModel(handle, loadLocationsListUseCase)
        }
}
```

`locationdetail/di/LocationDetailViewModelModule.kt`:
```kotlin
package pl.mankevich.locationdetail.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.di.ViewModelAssistedFactoryKey
import pl.mankevich.locationdetail.presentation.viewmodel.LocationDetailViewModel
import pl.mankevich.domainapi.usecase.LoadCharactersByLocationIdUseCase
import pl.mankevich.domainapi.usecase.LoadLocationDetailUseCase

@Module
object LocationDetailViewModelModule {

    @Provides
    @IntoMap
    @ViewModelAssistedFactoryKey(LocationDetailViewModel::class)
    fun provideLocationDetailViewModelFactory(
        loadLocationDetailUseCase: LoadLocationDetailUseCase,
        loadCharactersByLocationIdUseCase: LoadCharactersByLocationIdUseCase,
    ): ViewModelAssistedFactory<out ViewModel> =
        object : ViewModelAssistedFactory<LocationDetailViewModel> {
            override fun create(handle: SavedStateHandle): LocationDetailViewModel =
                LocationDetailViewModel(handle, loadLocationDetailUseCase, loadCharactersByLocationIdUseCase)
        }
}
```

(The use case(s) are provided by `AppComponent`'s `DomainProvider` component-dependency. The map value type `ViewModelAssistedFactory<out ViewModel>` and `@ViewModelAssistedFactoryKey(<F>ViewModel::class)` are identical to the old `@Binds` bindings, so `DaggerViewModelFactory`'s `assistedFactoryMap` is byte-for-byte the same map.)

- [ ] **Step 4: Rewrite the six `di_dagger` `*EntryModule`s (`@Binds` → `@Provides`)**

Overwrite each `sources/base/di_dagger/src/main/java/pl/mankevich/<f-pkg>/di/<F>EntryModule.kt`. The shape is identical across all six; the `characterslist` version:

```kotlin
package pl.mankevich.characterslist.di

import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import pl.mankevich.characterslist.CharactersListEntryImpl
import pl.mankevich.characterslistapi.CharactersListEntry
import pl.mankevich.core.di.FeatureScope
import pl.mankevich.coreui.di.FeatureEntryKey
import pl.mankevich.coreui.navigation.FeatureEntry

@Module
object CharactersListEntryModule {

    @Provides
    @FeatureScope
    @IntoMap
    @FeatureEntryKey(CharactersListEntry::class)
    fun provideCharactersListEntry(): FeatureEntry<*> = CharactersListEntryImpl()
}
```

Apply the same shape to the other five (substituting the package, `EntryImpl`, and `Entry`):

| File (`di_dagger/.../<pkg>/di/`) | `@FeatureEntryKey` | constructs |
|---|---|---|
| `characterdetail/di/CharacterDetailEntryModule.kt` | `CharacterDetailEntry::class` | `CharacterDetailEntryImpl()` |
| `episodeslist/di/EpisodesListEntryModule.kt` | `EpisodesListEntry::class` | `EpisodesListEntryImpl()` |
| `episodedetail/di/EpisodeDetailEntryModule.kt` | `EpisodeDetailEntry::class` | `EpisodeDetailEntryImpl()` |
| `locationslist/di/LocationsListEntryModule.kt` | `LocationsListEntry::class` | `LocationsListEntryImpl()` |
| `locationdetail/di/LocationDetailEntryModule.kt` | `LocationDetailEntry::class` | `LocationDetailEntryImpl()` |

Each imports its `<F>EntryImpl` (feature package, e.g. `pl.mankevich.characterdetail.CharacterDetailEntryImpl`) and its `<F>Entry` (api package, e.g. `pl.mankevich.characterdetailapi.CharacterDetailEntry`), plus the unchanged `FeatureScope`/`FeatureEntryKey`/`FeatureEntry` imports.

- [ ] **Step 5: Regression gate — graph still resolves with plain constructors**

Run, expecting BUILD SUCCESSFUL:

```
./gradlew.bat :app:assembleDebug
```

Dagger rebuilds `DaggerAppComponent` from the `@Provides` factories; a green assemble proves the de-annotated ViewModels/`EntryImpl`s are wired identically to before. If KSP reports `[Dagger/MissingBinding]` for a `Load…UseCase`, the use case isn't exposed by `DomainProvider` — re-check the constructor against the `provide…ViewModelFactory` parameters. If it reports "interface CharactersListViewModelModule … must be abstract", the module wasn't converted from `interface` to `object`.

- [ ] **Step 6: Commit**

```bash
git add -A
git commit -m "refactor(features): de-annotate the six ViewModels + EntryImpls; rebind them as @Provides in di_dagger"
```

---

## Task 3: Move the six features into `commonMain`

Now a pure source-set + build relocation — the classes are already annotation-free. Each feature can move independently; the legacy app re-greens after each. Do them one at a time, committing per feature, so a failure is isolated.

**Files:** per feature, the `build.gradle.kts` rewrite + the `src/main/java`→`commonMain` move.

**Interfaces:**
- Consumes: KMP `:dependencies` (Task 1), the `commonMain` `*Entry` (07b), `androidx.paging` 3.3.6 KMP, coil3.
- Produces: six `shared-compose` feature modules.

- [ ] **Step 1: Migrate the three list features (`characters_list`, `episodes_list`, `locations_list`)**

For **each** list feature, overwrite its `build.gradle.kts`, then move its sources. The `characters_list` build file:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-compose-convention")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.lifecycle.viewmodel.mp)         // SavedStateHandle, viewModelScope
            implementation(libs.lifecycle.runtime.compose.mp)   // collectAsStateWithLifecycle
            implementation(libs.androidx.paging.common)         // PagingData, cachedIn
            implementation(libs.androidx.paging.compose)        // collectAsLazyPagingItems, LazyPagingItems, itemKey

            api(project(":characters_list_api"))
            implementation(project(":character_detail_api"))
            implementation(project(":dependencies"))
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

`episodes_list/build.gradle.kts` is identical except the project deps: `api(project(":episodes_list_api"))`, `implementation(project(":episode_detail_api"))`, `implementation(project(":dependencies"))`. `locations_list/build.gradle.kts`: `api(project(":locations_list_api"))`, `implementation(project(":location_detail_api"))`, `implementation(project(":dependencies"))`. (`paging-runtime` — the Android RecyclerView adapter — is dropped; the screens use only `paging-compose` + `paging-common`. `:core`/`:domain_api`/`:model` arrive transitively via `:dependencies`' `api(...)`.)

Then move each list feature's sources (PowerShell, shown for `characters_list`; repeat with `episodes_list`/`episodeslist` and `locations_list`/`locationslist`):

```powershell
$base = "sources/feature/characters_list/src"
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich" | Out-Null
git mv "$base/main/java/pl/mankevich/characterslist" "$base/commonMain/kotlin/pl/mankevich/characterslist"
if (Test-Path "$base/main/AndroidManifest.xml") { git rm "$base/main/AndroidManifest.xml" }
if (Test-Path "$base/main") { Remove-Item -Recurse -Force "$base/main" }
```

- [ ] **Step 2: Metadata + assemble gate for the list features**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :characters_list:compileCommonMainKotlinMetadata
./gradlew.bat :episodes_list:compileCommonMainKotlinMetadata
./gradlew.bat :locations_list:compileCommonMainKotlinMetadata
./gradlew.bat :app:assembleDebug
```

The three metadata compiles prove the list screens (Paging Compose + MVI + cards) are Android-free in `commonMain`. **If a metadata compile fails to resolve `androidx.paging.compose.*` for a non-Android target,** Google's `androidx.paging:paging-compose:3.3.6` is not publishing the target's KMP artifact — **STOP and report**: the documented fallback is the Cash App `app.cash.paging:paging-compose-common` fork (per `convention-plugins.md`), which would need a catalog entry. (`paging-common` is already proven KMP by the `:data` module, so only `paging-compose` is at risk.)

- [ ] **Step 3: Commit the list features**

```bash
git add -A
git commit -m "refactor(features): move the three list features (characters/episodes/locations) to commonMain (KMP)"
```

- [ ] **Step 4: Migrate the three detail features (`character_detail`, `episode_detail`, `location_detail`)**

For **each** detail feature, overwrite its `build.gradle.kts` (detail screens use coil3 `AsyncImage`, not Paging). The `character_detail` build file:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-compose-convention")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.lifecycle.viewmodel.mp)         // SavedStateHandle
            implementation(libs.lifecycle.runtime.compose.mp)   // collectAsStateWithLifecycle
            implementation(libs.coil.kt.compose)                // coil3 AsyncImage (multiplatform)

            api(project(":character_detail_api"))
            implementation(project(":characters_list_api"))
            implementation(project(":location_detail_api"))
            implementation(project(":episode_detail_api"))
            implementation(project(":dependencies"))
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

`episode_detail/build.gradle.kts`: `api(project(":episode_detail_api"))`, `implementation(project(":episodes_list_api"))`, `implementation(project(":character_detail_api"))`, `implementation(project(":dependencies"))`. `location_detail/build.gradle.kts`: `api(project(":location_detail_api"))`, `implementation(project(":locations_list_api"))`, `implementation(project(":character_detail_api"))`, `implementation(project(":dependencies"))`. (The old `applyCoil()` helper added `coil-network-okhttp` too — that runtime fetcher is supplied by `core_ui`'s `androidMain` / the app, so the feature needs only the `coil-compose` API to compile.)

Then move each detail feature's sources (shown for `character_detail`; repeat with `episode_detail`/`episodedetail` and `location_detail`/`locationdetail`):

```powershell
$base = "sources/feature/character_detail/src"
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich" | Out-Null
git mv "$base/main/java/pl/mankevich/characterdetail" "$base/commonMain/kotlin/pl/mankevich/characterdetail"
if (Test-Path "$base/main/AndroidManifest.xml") { git rm "$base/main/AndroidManifest.xml" }
if (Test-Path "$base/main") { Remove-Item -Recurse -Force "$base/main" }
```

- [ ] **Step 5: Metadata + assemble gate for the detail features**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :character_detail:compileCommonMainKotlinMetadata
./gradlew.bat :episode_detail:compileCommonMainKotlinMetadata
./gradlew.bat :location_detail:compileCommonMainKotlinMetadata
./gradlew.bat :app:assembleDebug
```

- [ ] **Step 6: Commit the detail features**

```bash
git add -A
git commit -m "refactor(features): move the three detail features (character/episode/location) to commonMain (KMP)"
```

---

## Task 4: Verify the features are framework-free and update TECH-DEBT

**Files:**
- Modify: `docs/TECH-DEBT.md`

- [ ] **Step 1: Confirm no DI framework survives in features or `:dependencies`**

Run (expects **no** matches):

```
git grep -n "dagger\|javax.inject\|@Inject\|@AssistedInject\|@AssistedFactory" -- sources/feature sources/base/dependencies
```

A match means a feature still references a DI framework — fix it. (`di_dagger` is intentionally excluded; it is the one legacy module that keeps Dagger.)

- [ ] **Step 2: Note the feature de-annotation in TECH-DEBT #7**

In `docs/TECH-DEBT.md` item **#7**, extend the "the Dagger graph was centralised into `di_dagger` in Plan 07a" note (added in 07a) with: " The feature ViewModels/`*EntryImpl`s were de-annotated and moved to `commonMain` in Plan 07b/07c; Dagger now exists **only** in `di_dagger` + `remote_retrofit`." (This records that the legacy Dagger arm is now fully isolated — the precondition the KSP2/Ktor bump waits on.)

- [ ] **Step 3: Final gate**

Run, expecting BUILD SUCCESSFUL:

```
./gradlew.bat :app:assembleDebug
```

- [ ] **Step 4: Commit**

```bash
git add docs/TECH-DEBT.md
git commit -m "docs(tech-debt): record feature de-annotation; Dagger now isolated to di_dagger + remote_retrofit"
```

---

## Self-review notes (for the executor)

- **Spec coverage:** the per-module checklist's feature rows (strip `@AssistedInject`/`@Assisted`/`@AssistedFactory` → plain constructor; nested `Factory` → functional factory in `di_*`; `*EntryImpl` annotation-free; move `*Screen`/`*Contract`/`*Transforms`/`*ViewModel`/`*EntryImpl` to `commonMain`; delete the feature `di/` from the feature) are all covered: de-annotation (Task 2 Steps 1–2), the `di_*` factories (Task 2 Steps 3–4 — the feature `di/` already lives in `di_dagger` from 07a, so this rewrites rather than recreates), the `commonMain` move (Task 3). The `:dependencies` KMP migration (Task 1) is the prerequisite the checklist lists under the `dependencies` row (minus the `PlatformProvider` swap, which stays Plan 07d/08 — justified because no UI calls `provideContext()`).
- **Green at every commit:** Task 1, Task 2, each half of Task 3, and Task 4 all end on `:app:assembleDebug`; Task 3 adds a per-feature `compileCommonMainKotlinMetadata`. Dagger's compile-time graph validation makes the assemble a true DI regression net.
- **Binding equivalence:** the `@Provides` factories produce the exact same `@ViewModelAssistedFactoryKey(<F>ViewModel::class) → ViewModelAssistedFactory<out ViewModel>` and `@FeatureEntryKey(<F>Entry::class) → FeatureEntry<*>` map entries the old `@Binds` did, so `DaggerViewModelFactory` and the `FeatureEntries` bridge (07b) are unaffected. The nested `Factory` interface is deleted because nothing references it once `di_dagger` builds the factory directly.
- **Type consistency:** each `provide…ViewModelFactory` parameter list matches its `<F>ViewModel` constructor exactly (verified against all six constructors: list VMs take one use case, detail VMs take two); `create(handle)` calls `<F>ViewModel(handle, useCase…)` in declaration order; `DependenciesProvider.getViewModelFactory()` (Task 1) matches the 07a/07b SPI the `*EntryImpl`s already call.
- **The one external risk is isolated and gated:** `androidx.paging:paging-compose:3.3.6` as a KMP dependency (Task 3 Step 2) has an explicit STOP-and-report with the Cash App fork as the sanctioned fallback; `paging-common` is already proven KMP by `:data`.
- **No placeholders:** all twelve `di_dagger` modules are shown in full (the `*EntryModule`s via one full file + an exact substitution table); the six ViewModel headers and six build files are given explicitly; byte-identical screen/contract/transform files move via `git mv` without reprinting.
