# KMP Migration — Plan 07a: legacy DI centralization (`di_dagger`) + androidMain Dagger-shim deletion

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Create one new androidMain-only module `di_dagger` and relocate the **entire** legacy Dagger graph into it — the layer-chain components (`AndroidDependencies`/`Storage`/`Data`/`Domain`/`App`), their `@Module`s (`Dispatchers`/`Room`/`Data`/`Domain`/`Navigation`), the ViewModel-factory machinery, the Dagger `@Scope`/`@Qualifier`/`@MapKey` annotations, and all six feature `*EntryModule`/`*ViewModelModule` — then **delete every `// removed in Plan 07` androidMain Dagger shim**, the six per-feature `*Component`s, and `app/di`. The legacy Android app (`-Pstack=legacy`) must assemble unchanged at the end.

**Architecture:** First of four Plan-07 sub-plans (07a DI centralization → 07b navigation→`commonMain` → 07c feature de-annotation → 07d `di_kotlininject`). ADR [007](../decisions/007-kmp-migration.md) §3 mandates that *the DI graph itself* — every `@Component`/`@Module`/multibinding/assisted-factory — moves into the two wiring modules `di_dagger` (legacy) and `di_kotlininject` (kmp), so impl/feature modules stop knowing a DI framework exists. This sub-plan does the **legacy half only**, and does it as a pure *relocation*: the implementation classes were already de-annotated to plain constructors in Plan 04, and the Dagger `@Module`s that construct them already exist in each module's `androidMain` "shim". 07a gathers those shims into `di_dagger`, deletes the now-empty shims, and **centralises** the per-feature `@FeatureScope` components (each spun up its own `*Component` to fetch a `ViewModelFactory`) into a single root `ViewModelFactory` exposed by `DependenciesProvider`. Navigation stays exactly as today (Google `androidx.navigation`, `Class`-keyed `FeatureEntries`, `daggerViewModel`) — the `Class`→`KClass` + multiplatform-navigation swap is **Plan 07b**. Feature modules keep their `@Inject`/`@AssistedInject` annotations and `dagger-convention` — de-annotation is **Plan 07c**. `remote_retrofit` is **not touched**: per the per-module checklist and `convention-plugins.md` §10 it is the designated legacy network module that retains its own Dagger and `NetworkRetrofitComponent.init(...)` is still called from `AppComponent.init`.

**Tech Stack:** Gradle 8.12, Kotlin 2.1.10, AGP 8.8.2, JVM toolchain 21, Dagger 2.53.1 (KSP1), `com.android.library`. No `-Pstack` flip, no Compose Multiplatform changes, no new catalog entries. `di_dagger` reuses the existing `android-module-convention` + `dagger-convention` plugins.

## Global Constraints

- **Legacy app stays green at every commit.** `./gradlew.bat :app:assembleDebug -Pstack=legacy` (legacy is the default, so `-Pstack` may be omitted) is the primary regression gate. Because Dagger validates the whole object graph at compile time, a successful `:app:assembleDebug` *is* the proof that every binding still resolves after relocation.
- **Package names (FQNs) are unchanged for relocated files.** Following the Plan 06b rule, every moved file keeps its `package` line and fully-qualified name; only its source-set/module location changes. The single exceptions are `AppComponent` and `NavigationModule`, which move from `pl.mankevich.rnm.di` (the `app` package) to `pl.mankevich.didagger` (a one-line import change in `MainApp`).
- **Behaviour is preserved.** This is a mechanical refactor. The only *content* edits are: `AppComponent` gains the ViewModel modules + `package`; `DependenciesProvider` gains one method; the six `*EntryImpl` swap their factory source; `MainApp` swaps one import; five build files drop a plugin. Everything else is a `git mv`.
- **`remote_retrofit` is out of scope.** It keeps `com.android.library` + `scripts.dagger-convention` + its `di/` package unchanged. It is the A/B control arm.
- **No navigation, no de-annotation, no `dbFilePath()`.** Those are 07b / 07c / 07d. Do not introduce `org.jetbrains.androidx.navigation`, do not touch `KClass`, do not rename `daggerViewModel`, do not strip `@AssistedInject` from feature ViewModels, do not add `expect fun dbFilePath()`.
- **Split packages across modules are accepted** for the transitional legacy stack. After relocation, `pl.mankevich.core.di` exists in both `:core` (`RnmDispatchers`, `AndroidDependenciesProvider`) and `:di_dagger` (`FeatureScope`, `Dispatcher`, `DispatchersModule`, `AndroidDependenciesComponent`); likewise `pl.mankevich.coreui.di` is split (`NavigationProvider` stays in `:core_ui`, `FeatureEntryKey` moves). This is legal on the JVM/Android toolchain (distinct class names, all `public`) and is the lowest-churn path; it disappears when `stack=legacy` is retired.

---

## Plan 07 series (Plan 07 split into 07a / 07b / 07c / 07d)

Every prior plan's forward-reference to "Plan 07" (the `// removed in Plan 07` comments in `core`/`data`/`domain`/`database_room`/`core_ui` build files and shims, and TECH-DEBT #7/#8/#10/#11) is satisfied across this series. The split keeps `:app:assembleDebug` green at every commit — the Dagger relocation, the atomic navigation-library swap, the feature de-annotation, and the new kmp DI graph are genuinely independent subsystems with separate failure modes.

| # | Plan | Delivers | Green gate |
|---|---|---|---|
| **07a** | **legacy DI centralization (`di_dagger`)** (this doc) | the whole Dagger graph → `di_dagger`; delete the 04/05/06b androidMain Dagger shims + 6 per-feature `*Component`s + `app/di`; centralise `ViewModelFactory` onto `DependenciesProvider`; remove `kmp-dagger-android-convention` | `:app:assembleDebug` |
| 07b | navigation → `commonMain` | `FeatureEntries` `Class`→`KClass`; move the `core_ui` nav SPI + the six `*Entry` classes (06c androidMain shim) into `commonMain`; swap Google `androidx.navigation` → `org.jetbrains.androidx.navigation`; `daggerViewModel`→`rememberFeatureViewModel`; `ViewModelFactory.create(KClass…)`; update `di_dagger`'s `FeatureEntryKey`/`ViewModelKey`/`DaggerViewModelFactory` to `KClass`. Re-confirm TECH-DEBT #10/#11 (`isLandscape()`/`screenWidthDp()` stay `expect/actual` shims at CMP 1.7.3 — documented, not orphaned). | `:app:assembleDebug` + `:core_ui:compileCommonMainKotlinMetadata` |
| 07c | feature modules → `commonMain` + de-annotate | move the six features `src/main/java`→`commonMain`; strip `@AssistedInject`/`@Assisted`/`@AssistedFactory`/`@Inject`; nested `Factory`→plain functional factory; `*EntryImpl` annotation-free; recreate the feature `@Provides`/`@Binds` bindings inside `di_dagger`; drop `dagger-convention` from the feature modules | `:app:assembleDebug` + per-feature metadata compile |
| 07d | `di_kotlininject` (kmp DI graph) | new KMP module mirroring `di_dagger` with kotlin-inject + anvil; `expect fun dbFilePath()` actuals + Room construction (TECH-DEBT #9 follow-through); `createKtorNetworkProvider` wiring. Compiles (`compileCommonMainKotlinMetadata` + desktop) but is exercised end-to-end only at Plan 08 (`composeApp`). | `:di_kotlininject:compileCommonMainKotlinMetadata` + `:di_kotlininject:compileKotlinDesktop` |

---

## What moves into `di_dagger` (07a)

Every file below is relocated **byte-for-byte** (same `package`, same FQN) unless marked **[edit]**. Source paths are the current locations; targets all land under `sources/base/di_dagger/src/main/java/<package-path>/`.

**Dagger `@Scope` / `@Qualifier` (from `core/androidMain/di/`):**
- `Dispatcher.kt` (`@Qualifier annotation class Dispatcher`)
- `FeatureScope.kt` (`@Scope annotation class FeatureScope`)

> `core`'s `RnmDispatchers` enum (`commonMain`) and `AndroidDependenciesProvider` interface (`androidMain`) **stay in `:core`** — they are not Dagger and are consumed by non-DI code (`AndroidDependenciesProvider` is a `DependenciesProvider` supertype). `Logger.kt` and `ConnectionCheckUtil.kt` in `core/androidMain/util/` are platform `actual`s, **not** shims — they stay.

**Layer-chain components + modules:**
- `core/androidMain/di/AndroidDependenciesComponent.kt`, `DispatchersModule.kt`
- `database_room/androidMain/di/RoomModule.kt`, `StorageRoomComponent.kt`
- `data/androidMain/di/DataModule.kt`, `DataComponent.kt`
- `domain/androidMain/di/DomainModule.kt`, `DomainComponent.kt`

**ViewModel-factory machinery + the feature-entry `@MapKey` (from `core_ui/androidMain/`):**
- `viewmodel/di/DaggerViewModelFactory.kt`, `ViewModelFactoryModule.kt`, `ViewModelKey.kt`, `ViewModelAssistedFactoryKey.kt`
- `di/FeatureEntryKey.kt`

> `core_ui`'s `viewmodel/ViewModelFactory.kt`, `viewmodel/ViewModelAssistedFactory.kt`, `viewmodel/ViewModelComposeExt.kt` (`daggerViewModel`), `di/NavigationProvider.kt`, the whole `navigation/` SPI, and `ui/filter/ScreenWidthDp.android.kt` **stay in `:core_ui`** — they are not Dagger. (`ViewModelFactory`/`ViewModelAssistedFactory` are plain interfaces; `daggerViewModel` uses lifecycle only.)

**The six feature DI bindings (from `feature/<f>/src/main/java/pl/mankevich/<f>/di/`):**
- `CharactersListEntryModule.kt` + `CharactersListViewModelModule.kt`
- `CharacterDetailEntryModule.kt` + `CharacterDetailViewModelModule.kt`
- `EpisodesListEntryModule.kt` + `EpisodesListViewModelModule.kt`
- `EpisodeDetailEntryModule.kt` + `EpisodeDetailViewModelModule.kt`
- `LocationsListEntryModule.kt` + `LocationsListViewModelModule.kt`
- `LocationDetailEntryModule.kt` + `LocationDetailViewModelModule.kt`

**App graph root (from `app/src/main/java/pl/mankevich/rnm/di/`):**
- `AppComponent.kt` **[edit]** — repackage to `pl.mankevich.didagger`; add `ViewModelFactoryModule` + the six `*ViewModelModule`s to `modules`.
- `NavigationModule.kt` **[edit]** — repackage to `pl.mankevich.didagger` (includes list unchanged).

## What is deleted (not moved)

- The six per-feature components `feature/<f>/.../di/<F>Component.kt` — replaced by the centralised `AppComponent` + `DependenciesProvider.getViewModelFactory()`.
- The now-empty `androidMain/di` (or `main/java/.../di`) source directories in `core`, `data`, `domain`, `database_room`, `core_ui`, the six features, and `app`.
- The convention plugin `build-logic/.../scripts/kmp-dagger-android-convention.gradle.kts` — after 07a no module applies it (Task 3).

## What is edited in place

- `sources/base/dependencies/.../DependenciesProvider.kt` — add `fun getViewModelFactory(): ViewModelFactory`.
- The six `feature/<f>/.../<F>EntryImpl.kt` — swap `\<F>Component.init(dependenciesProvider).getViewModelFactory()` → `dependenciesProvider.getViewModelFactory()`.
- `app/.../MainApp.kt` — `import pl.mankevich.rnm.di.AppComponent` → `import pl.mankevich.didagger.AppComponent`.
- Build files (drop `kmp-dagger-android-convention`): `core`, `data`, `domain`, `database_room`, `core_ui`. `database_room` also drops its `androidMain` `room.ktx` dep (the `withTransaction` shim moves with `RoomModule`).
- `build-logic/.../extensions/Stack.kt` and `settings.gradle.kts` — register `di_dagger` as a legacy-only module.

---

## File structure (Plan 07a)

**New module:**
- Create: `sources/base/di_dagger/build.gradle.kts`
- Create (via `git mv`): `sources/base/di_dagger/src/main/java/pl/mankevich/**` (the relocated graph, ~28 files)

**Build wiring:**
- Modify: `build-logic/src/main/java/extensions/Stack.kt`
- Modify: `settings.gradle.kts`
- Modify: `sources/base/core/build.gradle.kts`, `sources/base/data/build.gradle.kts`, `sources/base/domain/build.gradle.kts`, `sources/base/database_room/build.gradle.kts`, `sources/base/core_ui/build.gradle.kts`
- Delete: `build-logic/src/main/java/scripts/kmp-dagger-android-convention.gradle.kts`

**Edited source:**
- Modify: `sources/base/dependencies/src/main/java/pl/mankevich/dependencies/DependenciesProvider.kt`
- Modify: the six `sources/feature/<f>/src/main/java/pl/mankevich/<f>/<F>EntryImpl.kt`
- Modify: `app/src/main/java/pl/mankevich/rnm/MainApp.kt`

---

## Task 1: Scaffold the empty `di_dagger` module and register it (legacy-only)

Create the module shell with its full dependency surface and register it so the legacy build auto-includes it and the kmp build skips it. The module is empty, so this task changes no wiring — it only proves the module configures and the legacy app still assembles with an extra (empty) dependency.

**Files:**
- Create: `sources/base/di_dagger/build.gradle.kts`
- Create: `sources/base/di_dagger/src/main/AndroidManifest.xml`
- Modify: `build-logic/src/main/java/extensions/Stack.kt`
- Modify: `settings.gradle.kts`

**Interfaces:**
- Produces: a Gradle project `:di_dagger` (namespace `pl.mankevich.didagger`) that the `application-convention` auto-include picks up for `stack=legacy` and skips for `stack=kmp`.

- [ ] **Step 1: Create the `di_dagger` build file**

Create `sources/base/di_dagger/build.gradle.kts`:

```kotlin
plugins {
    id("scripts.android-module-convention")
    id("scripts.dagger-convention")
}

// di_dagger is the ONLY legacy module (besides remote_retrofit) that knows Dagger exists. It holds
// the entire @Component/@Module/multibinding graph relocated out of every impl/feature module's
// androidMain shim (ADR 007 §3). androidMain-only, com.android.library — legacy stack is Android-only.
dependencies {
    implementation(project(":core"))
    implementation(project(":core_ui"))
    implementation(project(":dependencies"))

    implementation(project(":data"))
    implementation(project(":data_api"))
    implementation(project(":domain"))
    implementation(project(":domain_api"))
    implementation(project(":database_room"))
    implementation(project(":database_api"))
    implementation(project(":remote_api"))
    implementation(project(":remote_retrofit"))

    implementation(project(":characters_list"))
    implementation(project(":character_detail"))
    implementation(project(":episodes_list"))
    implementation(project(":episode_detail"))
    implementation(project(":locations_list"))
    implementation(project(":location_detail"))

    implementation(libs.lifecycle.viewmodel.mp)   // DaggerViewModelFactory: ViewModel + SavedStateHandle
    implementation(libs.androidx.room.ktx)         // RoomModule: Room.databaseBuilder + withTransaction
}
```

(`data_api`/`database_api`/`remote_api` are declared explicitly because `:data` exposes only `data_api` via `api`; the DAO/Api/`Transaction` types `DataModule`/`RoomModule` reference come from `database_api`/`remote_api` which are `implementation` deps of `:data`/`:database_room` and thus not transitively visible. The six `*_api` modules are **not** listed — each feature exposes its own `*_api` via `api`, so `:di_dagger`→`:characters_list` already sees `CharactersListEntry`.)

- [ ] **Step 2: Create the bare manifest**

`android-module-convention` sets the namespace in the Android DSL, but every legacy android-library module in this repo (e.g. `remote_retrofit`) still ships an empty manifest; match the pattern to avoid an AGP variant-resolution edge case. Create `sources/base/di_dagger/src/main/AndroidManifest.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

</manifest>
```

- [ ] **Step 3: Register `di_dagger` as a legacy-only module**

In `build-logic/src/main/java/extensions/Stack.kt`, change the `LEGACY_ONLY_MODULES` line:

```kotlin
/** Module names that exist only in one stack, so the other stack must not configure them. */
val LEGACY_ONLY_MODULES = setOf("remote_retrofit", "di_dagger")
val KMP_ONLY_MODULES = setOf("remote_ktorfit")
```

(`KMP_ONLY_MODULES` gains `di_kotlininject` in Plan 07d, when that module exists.) This makes `application-convention`'s auto-include add `di_dagger` to the app for `stack=legacy` (skip set = `KMP_ONLY_MODULES`, which does not contain it) and exclude it for `stack=kmp` (skip set = `LEGACY_ONLY_MODULES`).

- [ ] **Step 4: Skip `di_dagger` in `settings.gradle.kts` for the kmp stack**

In `settings.gradle.kts`, change the `skipModules` line so a `stack=kmp` configuration never even includes the Dagger module:

```kotlin
val stack = providers.gradleProperty("stack").orNull?.lowercase() ?: "legacy"
val skipModules = if (stack == "kmp") setOf("remote_retrofit", "di_dagger") else setOf("remote_ktorfit")
```

(The legacy branch is unchanged, so `di_dagger` is included by default.)

- [ ] **Step 5: Configure-and-assemble gate — empty module + app still green**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :di_dagger:assembleDebug
./gradlew.bat :app:assembleDebug
```

The first proves `:di_dagger` configures with its full dependency list (a typo'd `project(":…")` or a missing `libs.*` accessor fails here). The second proves the still-empty `di_dagger`, now auto-added to the app by `application-convention`, does not break the legacy build. Allow a generous timeout (e.g. 600000 ms). If `:di_dagger` reports "Project ':di_dagger' not found", the `sources/base/di_dagger/build.gradle.kts` file is missing or `settings.gradle.kts`'s `isModule()` scan didn't pick it up — confirm the file exists and is named `build.gradle.kts`.

- [ ] **Step 6: Commit**

```bash
git add sources/base/di_dagger/build.gradle.kts sources/base/di_dagger/src/main/AndroidManifest.xml build-logic/src/main/java/extensions/Stack.kt settings.gradle.kts
git commit -m "build(di_dagger): scaffold the empty androidMain-only legacy DI module + register it legacy-only"
```

---

## Task 2: Relocate the entire Dagger graph into `di_dagger`, delete the shims, rewire the app

The legacy object graph is atomic — half-moved, neither `app/di/AppComponent` (referencing classes that no longer exist) nor a partial `di_dagger` compiles. So this task performs the whole relocation and re-greens on `:app:assembleDebug` at the end. The relocations are byte-identical `git mv`s (FQNs preserved); only `AppComponent`, `NavigationModule`, `DependenciesProvider`, the six `*EntryImpl`, `MainApp`, and five build files have content edits.

**Files:**
- Move: the ~26 byte-identical graph files listed in "What moves into `di_dagger`"
- Edit: `AppComponent.kt`, `NavigationModule.kt` (repackage + AppComponent modules), `DependenciesProvider.kt`, six `*EntryImpl.kt`, `MainApp.kt`, five build files
- Delete: six `*Component.kt`, the emptied `di` source dirs

**Interfaces:**
- Consumes: the de-annotated impls (Plan 04) + `RnmDatabase`/`buildRnmDatabase` (Plan 05) + the `core_ui` `ViewModelFactory`/`FeatureEntry` SPI (Plan 06b) + the six `*Entry` (Plan 06c).
- Produces: `pl.mankevich.didagger.AppComponent.init(context): AppComponent` (implements `DependenciesProvider`, exposes `featureEntries` + `getViewModelFactory()`); `DependenciesProvider.getViewModelFactory(): ViewModelFactory`.

- [ ] **Step 1: Move the Dagger `@Scope`/`@Qualifier` + layer-chain components & modules**

Run (PowerShell, from repo root):

```powershell
$dd = "sources/base/di_dagger/src/main/java/pl/mankevich"

# core: scope/qualifier + AndroidDependencies component + Dispatchers module (RnmDispatchers & AndroidDependenciesProvider STAY in :core)
New-Item -ItemType Directory -Force "$dd/core/di" | Out-Null
git mv sources/base/core/src/androidMain/kotlin/pl/mankevich/core/di/Dispatcher.kt                "$dd/core/di/Dispatcher.kt"
git mv sources/base/core/src/androidMain/kotlin/pl/mankevich/core/di/FeatureScope.kt              "$dd/core/di/FeatureScope.kt"
git mv sources/base/core/src/androidMain/kotlin/pl/mankevich/core/di/DispatchersModule.kt         "$dd/core/di/DispatchersModule.kt"
git mv sources/base/core/src/androidMain/kotlin/pl/mankevich/core/di/AndroidDependenciesComponent.kt "$dd/core/di/AndroidDependenciesComponent.kt"

# database_room: RoomModule + StorageRoomComponent
New-Item -ItemType Directory -Force "$dd/databaseroom/di" | Out-Null
git mv sources/base/database_room/src/androidMain/kotlin/pl/mankevich/databaseroom/di/RoomModule.kt           "$dd/databaseroom/di/RoomModule.kt"
git mv sources/base/database_room/src/androidMain/kotlin/pl/mankevich/databaseroom/di/StorageRoomComponent.kt "$dd/databaseroom/di/StorageRoomComponent.kt"

# data: DataModule + DataComponent
New-Item -ItemType Directory -Force "$dd/data/di" | Out-Null
git mv sources/base/data/src/androidMain/kotlin/pl/mankevich/data/di/DataModule.kt    "$dd/data/di/DataModule.kt"
git mv sources/base/data/src/androidMain/kotlin/pl/mankevich/data/di/DataComponent.kt "$dd/data/di/DataComponent.kt"

# domain: DomainModule + DomainComponent
New-Item -ItemType Directory -Force "$dd/domain/di" | Out-Null
git mv sources/base/domain/src/androidMain/kotlin/pl/mankevich/domain/di/DomainModule.kt    "$dd/domain/di/DomainModule.kt"
git mv sources/base/domain/src/androidMain/kotlin/pl/mankevich/domain/di/DomainComponent.kt "$dd/domain/di/DomainComponent.kt"
```

These files are unchanged: their `package` lines (`pl.mankevich.core.di`, `pl.mankevich.databaseroom.di`, `pl.mankevich.data.di`, `pl.mankevich.domain.di`) and every import still resolve — `RnmDispatchers`/`AndroidDependenciesProvider` from `:core`, the `@Qualifier`/`@Scope` now co-located in `di_dagger`.

- [ ] **Step 2: Move the ViewModel-factory machinery + the feature-entry `@MapKey`**

```powershell
$dd = "sources/base/di_dagger/src/main/java/pl/mankevich"
$cuam = "sources/base/core_ui/src/androidMain/kotlin/pl/mankevich/coreui"

New-Item -ItemType Directory -Force "$dd/coreui/viewmodel/di" | Out-Null
git mv "$cuam/viewmodel/di/DaggerViewModelFactory.kt"        "$dd/coreui/viewmodel/di/DaggerViewModelFactory.kt"
git mv "$cuam/viewmodel/di/ViewModelFactoryModule.kt"        "$dd/coreui/viewmodel/di/ViewModelFactoryModule.kt"
git mv "$cuam/viewmodel/di/ViewModelKey.kt"                  "$dd/coreui/viewmodel/di/ViewModelKey.kt"
git mv "$cuam/viewmodel/di/ViewModelAssistedFactoryKey.kt"   "$dd/coreui/viewmodel/di/ViewModelAssistedFactoryKey.kt"

New-Item -ItemType Directory -Force "$dd/coreui/di" | Out-Null
git mv "$cuam/di/FeatureEntryKey.kt"                          "$dd/coreui/di/FeatureEntryKey.kt"
```

`core_ui/androidMain` now retains only the non-Dagger SPI: `navigation/`, `di/NavigationProvider.kt`, `viewmodel/{ViewModelFactory,ViewModelAssistedFactory,ViewModelComposeExt}.kt`, `ui/filter/ScreenWidthDp.android.kt`, `res/values/strings.xml`.

- [ ] **Step 3: Move the six feature `*EntryModule` + `*ViewModelModule`; delete the six `*Component`**

```powershell
$dd = "sources/base/di_dagger/src/main/java/pl/mankevich"

# characters_list
New-Item -ItemType Directory -Force "$dd/characterslist/di" | Out-Null
git mv sources/feature/characters_list/src/main/java/pl/mankevich/characterslist/di/CharactersListEntryModule.kt     "$dd/characterslist/di/CharactersListEntryModule.kt"
git mv sources/feature/characters_list/src/main/java/pl/mankevich/characterslist/di/CharactersListViewModelModule.kt "$dd/characterslist/di/CharactersListViewModelModule.kt"
git rm sources/feature/characters_list/src/main/java/pl/mankevich/characterslist/di/CharactersListComponent.kt

# character_detail
New-Item -ItemType Directory -Force "$dd/characterdetail/di" | Out-Null
git mv sources/feature/character_detail/src/main/java/pl/mankevich/characterdetail/di/CharacterDetailEntryModule.kt     "$dd/characterdetail/di/CharacterDetailEntryModule.kt"
git mv sources/feature/character_detail/src/main/java/pl/mankevich/characterdetail/di/CharacterDetailViewModelModule.kt "$dd/characterdetail/di/CharacterDetailViewModelModule.kt"
git rm sources/feature/character_detail/src/main/java/pl/mankevich/characterdetail/di/CharacterDetailComponent.kt

# episodes_list
New-Item -ItemType Directory -Force "$dd/episodeslist/di" | Out-Null
git mv sources/feature/episodes_list/src/main/java/pl/mankevich/episodeslist/di/EpisodesListEntryModule.kt     "$dd/episodeslist/di/EpisodesListEntryModule.kt"
git mv sources/feature/episodes_list/src/main/java/pl/mankevich/episodeslist/di/EpisodesListViewModelModule.kt "$dd/episodeslist/di/EpisodesListViewModelModule.kt"
git rm sources/feature/episodes_list/src/main/java/pl/mankevich/episodeslist/di/EpisodesListComponent.kt

# episode_detail
New-Item -ItemType Directory -Force "$dd/episodedetail/di" | Out-Null
git mv sources/feature/episode_detail/src/main/java/pl/mankevich/episodedetail/di/EpisodeDetailEntryModule.kt     "$dd/episodedetail/di/EpisodeDetailEntryModule.kt"
git mv sources/feature/episode_detail/src/main/java/pl/mankevich/episodedetail/di/EpisodeDetailViewModelModule.kt "$dd/episodedetail/di/EpisodeDetailViewModelModule.kt"
git rm sources/feature/episode_detail/src/main/java/pl/mankevich/episodedetail/di/EpisodeDetailComponent.kt

# locations_list
New-Item -ItemType Directory -Force "$dd/locationslist/di" | Out-Null
git mv sources/feature/locations_list/src/main/java/pl/mankevich/locationslist/di/LocationsListEntryModule.kt     "$dd/locationslist/di/LocationsListEntryModule.kt"
git mv sources/feature/locations_list/src/main/java/pl/mankevich/locationslist/di/LocationsListViewModelModule.kt "$dd/locationslist/di/LocationsListViewModelModule.kt"
git rm sources/feature/locations_list/src/main/java/pl/mankevich/locationslist/di/LocationsListComponent.kt

# location_detail
New-Item -ItemType Directory -Force "$dd/locationdetail/di" | Out-Null
git mv sources/feature/location_detail/src/main/java/pl/mankevich/locationdetail/di/LocationDetailEntryModule.kt     "$dd/locationdetail/di/LocationDetailEntryModule.kt"
git mv sources/feature/location_detail/src/main/java/pl/mankevich/locationdetail/di/LocationDetailViewModelModule.kt "$dd/locationdetail/di/LocationDetailViewModelModule.kt"
git rm sources/feature/location_detail/src/main/java/pl/mankevich/locationdetail/di/LocationDetailComponent.kt
```

The moved `*EntryModule`/`*ViewModelModule` are unchanged: their imports (`FeatureEntryKey`, `FeatureScope`, `ViewModelAssistedFactoryKey`, the `*Entry`/`*EntryImpl`/`*ViewModel.Factory` types) all resolve inside `di_dagger` or via its dependency on the `*_api`/feature modules.

- [ ] **Step 4: Move `NavigationModule` into `di_dagger` (repackaged)**

```powershell
$dd = "sources/base/di_dagger/src/main/java/pl/mankevich/didagger"
New-Item -ItemType Directory -Force $dd | Out-Null
git mv app/src/main/java/pl/mankevich/rnm/di/NavigationModule.kt "$dd/NavigationModule.kt"
```

Then overwrite `sources/base/di_dagger/src/main/java/pl/mankevich/didagger/NavigationModule.kt` with the repackaged version (only the `package` line changes; the `includes` list is identical):

```kotlin
package pl.mankevich.didagger

import dagger.Module
import pl.mankevich.characterdetail.di.CharacterDetailEntryModule
import pl.mankevich.characterslist.di.CharactersListEntryModule
import pl.mankevich.episodedetail.di.EpisodeDetailEntryModule
import pl.mankevich.episodeslist.di.EpisodesListEntryModule
import pl.mankevich.locationdetail.di.LocationDetailEntryModule
import pl.mankevich.locationslist.di.LocationsListEntryModule

@Module(
    includes = [
        CharactersListEntryModule::class,
        LocationsListEntryModule::class,
        EpisodesListEntryModule::class,
        CharacterDetailEntryModule::class,
        LocationDetailEntryModule::class,
        EpisodeDetailEntryModule::class,
    ]
)
interface NavigationModule
```

- [ ] **Step 5: Move `AppComponent` into `di_dagger`, repackage it, and centralise the ViewModel modules**

```powershell
$dd = "sources/base/di_dagger/src/main/java/pl/mankevich/didagger"
git mv app/src/main/java/pl/mankevich/rnm/di/AppComponent.kt "$dd/AppComponent.kt"
```

Then overwrite `sources/base/di_dagger/src/main/java/pl/mankevich/didagger/AppComponent.kt`:

```kotlin
package pl.mankevich.didagger

import android.app.Application
import android.content.Context
import dagger.Component
import pl.mankevich.characterdetail.di.CharacterDetailViewModelModule
import pl.mankevich.characterslist.di.CharactersListViewModelModule
import pl.mankevich.core.di.AndroidDependenciesComponent
import pl.mankevich.core.di.AndroidDependenciesProvider
import pl.mankevich.core.di.FeatureScope
import pl.mankevich.coreui.viewmodel.di.ViewModelFactoryModule
import pl.mankevich.data.di.DataComponent
import pl.mankevich.databaseroom.di.StorageRoomComponent
import pl.mankevich.dependencies.DependenciesProvider
import pl.mankevich.domain.di.DomainComponent
import pl.mankevich.domainapi.di.DomainProvider
import pl.mankevich.episodedetail.di.EpisodeDetailViewModelModule
import pl.mankevich.episodeslist.di.EpisodesListViewModelModule
import pl.mankevich.locationdetail.di.LocationDetailViewModelModule
import pl.mankevich.locationslist.di.LocationsListViewModelModule
import pl.mankevich.remoteretrofit.di.NetworkRetrofitComponent

@FeatureScope
@Component(
    dependencies = [
        AndroidDependenciesProvider::class,
        DomainProvider::class
    ],
    modules = [
        NavigationModule::class,
        ViewModelFactoryModule::class,
        CharactersListViewModelModule::class,
        CharacterDetailViewModelModule::class,
        EpisodesListViewModelModule::class,
        EpisodeDetailViewModelModule::class,
        LocationsListViewModelModule::class,
        LocationDetailViewModelModule::class,
    ]
)
interface AppComponent : DependenciesProvider {

    companion object {

        fun init(
            context: Context
        ): AppComponent {
            val androidDependenciesProvider = AndroidDependenciesComponent.init(context)
            val networkProvider = NetworkRetrofitComponent.init(androidDependenciesProvider)
            val storageProvider = StorageRoomComponent.init(androidDependenciesProvider)
            val dataProvider = DataComponent.init(storageProvider, networkProvider)
            val domainProvider = DomainComponent.init(dataProvider)
            return DaggerAppComponent.factory()
                .create(
                    androidDependenciesProvider,
                    domainProvider
                )
        }
    }

    @Component.Factory
    interface Factory {

        fun create(
            androidDependenciesProvider: AndroidDependenciesProvider,
            domainProvider: DomainProvider
        ): AppComponent
    }

    fun inject(app: Application)
}
```

The only differences from the original `app/di/AppComponent.kt` are the `package` line, the eight `import`s for the centralised modules, and the seven added `modules` entries. `AppComponent` already implemented `DependenciesProvider`; with `ViewModelFactoryModule` (which `@Binds DaggerViewModelFactory : ViewModelFactory`) plus the six `*ViewModelModule`s now in the graph, Dagger satisfies the new `DependenciesProvider.getViewModelFactory()` (added in Step 6) and the full ViewModel/assisted-factory map. `featureEntries` is still satisfied by `NavigationModule`'s `@IntoMap @FeatureEntryKey` bindings.

- [ ] **Step 6: Add `getViewModelFactory()` to `DependenciesProvider`**

Overwrite `sources/base/dependencies/src/main/java/pl/mankevich/dependencies/DependenciesProvider.kt`:

```kotlin
package pl.mankevich.dependencies

import androidx.compose.runtime.staticCompositionLocalOf
import pl.mankevich.core.di.AndroidDependenciesProvider
import pl.mankevich.coreui.di.NavigationProvider
import pl.mankevich.coreui.viewmodel.ViewModelFactory
import pl.mankevich.domainapi.di.DomainProvider

interface DependenciesProvider :
    AndroidDependenciesProvider,
    NavigationProvider,
    DomainProvider {

    fun getViewModelFactory(): ViewModelFactory
}

val LocalDependenciesProvider = staticCompositionLocalOf<DependenciesProvider> {
    error("No dependencies provider found!")
}
```

(`:dependencies` already has `api(project(":core_ui"))`, so `pl.mankevich.coreui.viewmodel.ViewModelFactory` is on its compile classpath. This is the SPI that lets each `*EntryImpl` reach the single root factory instead of spinning up a per-feature component.)

- [ ] **Step 7: Repoint the six `*EntryImpl` at the centralised factory**

In each of the six `*EntryImpl.kt`, (a) delete the `import pl.mankevich.<f>.di.<F>Component` line, and (b) replace the `factory = …` argument. The edits, file by file:

`sources/feature/characters_list/src/main/java/pl/mankevich/characterslist/CharactersListEntryImpl.kt` — remove `import pl.mankevich.characterslist.di.CharactersListComponent`; change:
```kotlin
        val viewModel = daggerViewModel<CharactersListViewModel>(
            factory = CharactersListComponent.init(dependenciesProvider).getViewModelFactory()
        )
```
to:
```kotlin
        val viewModel = daggerViewModel<CharactersListViewModel>(
            factory = dependenciesProvider.getViewModelFactory()
        )
```

`sources/feature/character_detail/src/main/java/pl/mankevich/characterdetail/CharacterDetailEntryImpl.kt` — remove `import pl.mankevich.characterdetail.di.CharacterDetailComponent`; change `factory = CharacterDetailComponent.init(dependenciesProvider).getViewModelFactory()` → `factory = dependenciesProvider.getViewModelFactory()`.

`sources/feature/episodes_list/src/main/java/pl/mankevich/episodeslist/EpisodesListEntryImpl.kt` — remove `import pl.mankevich.episodeslist.di.EpisodesListComponent`; change `factory = EpisodesListComponent.init(dependenciesProvider).getViewModelFactory()` → `factory = dependenciesProvider.getViewModelFactory()`.

`sources/feature/episode_detail/src/main/java/pl/mankevich/episodedetail/EpisodeDetailEntryImpl.kt` — remove `import pl.mankevich.episodedetail.di.EpisodeDetailComponent`; change `factory = EpisodeDetailComponent.init(dependenciesProvider).getViewModelFactory()` → `factory = dependenciesProvider.getViewModelFactory()`.

`sources/feature/locations_list/src/main/java/pl/mankevich/locationslist/LocationsListEntryImpl.kt` — remove `import pl.mankevich.locationslist.di.LocationsListComponent`; change `factory = LocationsListComponent.init(dependenciesProvider).getViewModelFactory()` → `factory = dependenciesProvider.getViewModelFactory()`.

`sources/feature/location_detail/src/main/java/pl/mankevich/locationdetail/LocationDetailEntryImpl.kt` — remove `import pl.mankevich.locationdetail.di.LocationDetailComponent`; change `factory = LocationDetailComponent.init(dependenciesProvider).getViewModelFactory()` → `factory = dependenciesProvider.getViewModelFactory()`.

(`dependenciesProvider` is the existing `val dependenciesProvider = LocalDependenciesProvider.current` already present at the top of every `AnimatedComposable`. `daggerViewModel` and the `<F>ViewModel` import are unchanged.)

- [ ] **Step 8: Repoint `MainApp` at the relocated `AppComponent`**

In `app/src/main/java/pl/mankevich/rnm/MainApp.kt`, change the import:

```kotlin
import pl.mankevich.didagger.AppComponent
```

(was `import pl.mankevich.rnm.di.AppComponent`). The rest of `MainApp` — `AppComponent.init(applicationContext)`, `inject(this)`, `getDependenciesProvider()` — is unchanged; `:app` reaches `:di_dagger` via `application-convention`'s auto-include.

- [ ] **Step 9: Drop `kmp-dagger-android-convention` from the five de-Daggered modules**

`core`, `data`, `domain`, `database_room`, and `core_ui` no longer contain any Dagger, so remove the plugin line from each. The line to delete from every file is:

```kotlin
    id("scripts.kmp-dagger-android-convention") // TEMPORARY: androidMain Dagger shim, removed in Plan 07
```

Edit, file by file:
- `sources/base/core/build.gradle.kts` — delete the plugin line.
- `sources/base/data/build.gradle.kts` — delete the plugin line.
- `sources/base/domain/build.gradle.kts` — delete the plugin line.
- `sources/base/core_ui/build.gradle.kts` — delete the plugin line. (Keep the `androidMain` deps block: `androidx.navigation.compose`, `lifecycle.viewmodel.compose.mp`, `coil.kt.network.okhttp` back the still-present nav SPI + `daggerViewModel` + image fetcher. Update its stale comment `// TEMPORARY shim (removed Plan 07): navigation SPI + Dagger ViewModel factory + image fetcher.` to `// androidMain shim (navigation SPI + image fetcher; Dagger moved to di_dagger in 07a, nav SPI moves to commonMain in 07b)`.)
- `sources/base/database_room/build.gradle.kts` — delete the plugin line **and** delete the now-unused `androidMain` dependency block (the `withTransaction` consumer moved to `di_dagger` with `RoomModule`):

  ```kotlin
          androidMain.dependencies {
              // TEMPORARY: withTransaction for the androidMain Transaction shim; removed in Plan 07.
              implementation(libs.androidx.room.ktx)
          }
  ```

  The resulting `sources/base/database_room/build.gradle.kts` is:

  ```kotlin
  plugins {
      id("scripts.kmp-module-convention")
      id("scripts.room-kmp-convention")
  }

  kotlin {
      sourceSets {
          commonMain.dependencies {
              api(project(":database_api"))
              implementation(project(":core"))
          }
          commonTest.dependencies {
              implementation(kotlin("test"))
          }
      }
  }
  ```

- [ ] **Step 10: Remove the now-empty `di` source directories**

Run, to clear the leftover empty package folders the moves vacated (Git tracks files, not dirs, so this is just filesystem hygiene):

```powershell
$dirs = @(
  "sources/base/core/src/androidMain/kotlin/pl/mankevich/core/di",
  "sources/base/data/src/androidMain/kotlin/pl/mankevich/data/di",
  "sources/base/domain/src/androidMain/kotlin/pl/mankevich/domain/di",
  "sources/base/database_room/src/androidMain/kotlin/pl/mankevich/databaseroom/di",
  "sources/base/core_ui/src/androidMain/kotlin/pl/mankevich/coreui/viewmodel/di",
  "sources/feature/characters_list/src/main/java/pl/mankevich/characterslist/di",
  "sources/feature/character_detail/src/main/java/pl/mankevich/characterdetail/di",
  "sources/feature/episodes_list/src/main/java/pl/mankevich/episodeslist/di",
  "sources/feature/episode_detail/src/main/java/pl/mankevich/episodedetail/di",
  "sources/feature/locations_list/src/main/java/pl/mankevich/locationslist/di",
  "sources/feature/location_detail/src/main/java/pl/mankevich/locationdetail/di",
  "app/src/main/java/pl/mankevich/rnm/di"
)
foreach ($d in $dirs) { if ((Test-Path $d) -and -not (Get-ChildItem $d -Recurse -File)) { Remove-Item -Recurse -Force $d } }
```

(`core/androidMain/.../core/di` is only removed if empty — but `AndroidDependenciesProvider.kt` lives in `pl/mankevich/core/di`, so that folder will NOT be empty and is correctly left in place. The guard `-not (Get-ChildItem … -File)` ensures we never delete a folder that still holds a kept file.)

- [ ] **Step 11: Compile gate — `di_dagger` builds the relocated graph**

Run, expecting BUILD SUCCESSFUL:

```
./gradlew.bat :di_dagger:assembleDebug
```

This runs `kspDebug` over `di_dagger`, which generates `DaggerAppComponent`, `DaggerDataComponent`, `DaggerDomainComponent`, `DaggerStorageRoomComponent`, `DaggerAndroidDependenciesComponent`, the `DaggerViewModelFactory` multibinding maps, and the `FeatureEntries` map. If KSP reports `[Dagger/MissingBinding]`, the most likely cause is a `*ViewModelModule` or `*EntryModule` that didn't get added to `AppComponent`'s `modules`/`NavigationModule.includes` — cross-check Step 5 against the six features. If it reports `kspDebug` "not found", apply the Plan 05 per-variant fallback (`kspDebug`/`kspRelease`) — but note `di_dagger` is a plain `com.android.library`, so the standard `dagger-convention` (`ksp`/`kspDebug`) configuration used by `remote_retrofit` applies unchanged.

- [ ] **Step 12: Verify no orphaned references to the moved Dagger symbols**

Run (expects **no** matches outside `di_dagger`):

```
git grep -n "\.di\.\(AndroidDependenciesComponent\|DispatchersModule\|StorageRoomComponent\|DataComponent\|DomainComponent\)\|CharactersListComponent\|CharacterDetailComponent\|EpisodesListComponent\|EpisodeDetailComponent\|LocationsListComponent\|LocationDetailComponent" -- sources app | grep -v "sources/base/di_dagger"
```

A match here means a consumer still references a relocated/deleted component — fix it before proceeding. (Expected: empty output. The `*Component.init(...)` call sites were the six `*EntryImpl`, edited in Step 7; the layer-chain `init(...)` calls live only in `AppComponent`, now in `di_dagger`.)

- [ ] **Step 13: Regression gate — legacy app assembles with the centralised graph**

Run, expecting BUILD SUCCESSFUL and an APK at `app/build/outputs/apk/debug/app-debug.apk`:

```
./gradlew.bat :app:assembleDebug
```

Allow a generous timeout (e.g. 600000 ms). Because Dagger fully validates `DaggerAppComponent` at compile time, a green `:app:assembleDebug` proves the entire relocated graph resolves end-to-end: the `AndroidDependencies → network → storage → data → domain → app` chain, the six `FeatureEntries` multibindings, and the centralised ViewModel/assisted-factory maps reachable through `DependenciesProvider.getViewModelFactory()`. If it fails with an unresolved `pl.mankevich.rnm.di.AppComponent`, Step 8's `MainApp` import wasn't updated. If it fails with a `core_ui` "unresolved reference: FeatureEntryKey/DaggerViewModelFactory", a Step 2 file didn't move — confirm `core_ui/androidMain` no longer holds `viewmodel/di` or `di/FeatureEntryKey.kt`.

- [ ] **Step 14: Commit**

```bash
git add -A
git commit -m "refactor(di): centralize the legacy Dagger graph into di_dagger; delete the per-module androidMain Dagger shims + per-feature components"
```

---

## Task 3: Delete the dead `kmp-dagger-android-convention` plugin and refresh the forward-references

After Task 2 no module applies `kmp-dagger-android-convention`. Remove it and update the stale `// removed in Plan 07` / TECH-DEBT pointers so the repo no longer advertises work that's done.

**Files:**
- Delete: `build-logic/src/main/java/scripts/kmp-dagger-android-convention.gradle.kts`
- Modify: `docs/TECH-DEBT.md`

**Interfaces:**
- Consumes: nothing (cleanup only).
- Produces: a build-logic with no unused Dagger-shim plugin.

- [ ] **Step 1: Confirm the plugin is unreferenced, then delete it**

Run (expects **no** matches):

```
git grep -n "kmp-dagger-android-convention" -- sources app build-logic
```

If empty, delete the plugin:

```bash
git rm build-logic/src/main/java/scripts/kmp-dagger-android-convention.gradle.kts
```

If `git grep` shows a match, a build file from Task 2 Step 9 still applies the plugin — remove that line first.

- [ ] **Step 2: Update the TECH-DEBT #7 precondition note**

In `docs/TECH-DEBT.md`, item **#7** ("KSP2 and a newer Ktor are deferred to the Kotlin 2.2 bump"), the phrase "done **after** the legacy Dagger arm is retired into `di_dagger` (≥ Plan 07; ideally the Plan 10 hardening pass)" now has its first half satisfied. Append to that sentence: " — *the Dagger graph was centralised into `di_dagger` in Plan 07a (2026-06-27); the KSP2/Ktor bump remains gated on the Kotlin 2.2 step.*"

(No other TECH-DEBT item changes in 07a: #9 — Android bundled-driver QA — is unaffected because `RoomModule` still constructs the DB with `Context` + `BundledSQLiteDriver`, just from `di_dagger` now; #10/#11 — the `isLandscape()`/`screenWidthDp()` CMP shims — are navigation/UI seams handled in 07b.)

- [ ] **Step 3: Build-logic + app gate**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat help -q
./gradlew.bat :app:assembleDebug
```

`help -q` forces the composite `build-logic` build to recompile without the deleted plugin (a lingering reference fails here). `:app:assembleDebug` confirms the legacy app is still green.

- [ ] **Step 4: Commit**

```bash
git add -A
git commit -m "chore(build-logic): delete the now-unused kmp-dagger-android-convention plugin; mark Plan 07a done in TECH-DEBT #7"
```

---

## Self-review notes (for the executor)

- **Spec coverage (the "Plan 07" forward-references this sub-plan closes):** the `// removed in Plan 07` Dagger shims in `core`/`data`/`domain`/`database_room` (Plan 04/05) and `core_ui` `viewmodel/di` + `di/FeatureEntryKey` (Plan 06b) are all relocated into `di_dagger` and deleted (Task 2 Steps 1–3, 9–10); the per-feature `*Component`s are deleted and replaced by the centralised `DependenciesProvider.getViewModelFactory()` (Steps 5–7); the `kmp-dagger-android-convention` plugin is removed (Task 3). The remaining "Plan 07" deferrals — `FeatureEntries` `Class`→`KClass` + multiplatform navigation + `daggerViewModel`→`rememberFeatureViewModel` (06b/06c), feature de-annotation + `commonMain` move (04 checklist), `dbFilePath()` + common `Transaction` (05), `di_kotlininject` (007 §3) — are explicitly scoped to 07b/07c/07d per the series table and are **not** touched here.
- **Green gate honoured:** every task ends on `:app:assembleDebug` (Tasks 1, 2, 3) — the strongest possible DI regression net, since Dagger validates the whole graph at compile time. Task 2 additionally gates `:di_dagger:assembleDebug` (Step 11) and a no-orphan `git grep` (Step 12) before the app gate.
- **Relocation is a move, not a rewrite:** only six file groups have content edits (`AppComponent` package+modules, `NavigationModule` package, `DependenciesProvider` +1 method, six `*EntryImpl` factory source, `MainApp` import, five build files). Everything else is a `git mv` preserving the FQN — consistent with the Plan 06b "package names are unchanged" rule. This minimises the diff a reviewer must verify and keeps the legacy bytecode behaviour identical.
- **`remote_retrofit` correctly untouched:** `NetworkRetrofitComponent.init(...)` is still called from `AppComponent.init` (Step 5), and `remote_retrofit` keeps `dagger-convention` per `convention-plugins.md` §10 — the one intentional second Dagger module. Verified against the checklist row ("Leave as-is").
- **Type consistency:** `DependenciesProvider.getViewModelFactory(): ViewModelFactory` matches the `core_ui` `ViewModelFactory` interface; `AppComponent : DependenciesProvider` satisfies it via `ViewModelFactoryModule`'s `@Binds DaggerViewModelFactory : ViewModelFactory`; the six `*EntryImpl` call `daggerViewModel<XViewModel>(factory = dependenciesProvider.getViewModelFactory())`, and `daggerViewModel`'s `factory.create(VM::class.java, …)` still routes through `DaggerViewModelFactory`'s `assistedFactoryMap`/`viewModelProviders` (the same `Class`-keyed maps, now built by `AppComponent` instead of the per-feature components). No signature changed — only the *owner* of the maps moved.
- **Split-package safety:** the only same-package-two-modules cases are `pl.mankevich.core.di` (`:core` keeps `RnmDispatchers`+`AndroidDependenciesProvider`; `di_dagger` gets `FeatureScope`/`Dispatcher`/`DispatchersModule`/`AndroidDependenciesComponent`) and `pl.mankevich.coreui.di` (`:core_ui` keeps `NavigationProvider`; `di_dagger` gets `FeatureEntryKey`). All members are `public`; distinct class names; JVM/Android only (no iOS/desktop in the legacy stack) — legal and transitional, gone when `stack=legacy` retires.
- **No placeholders:** every code step shows the full file or the exact before/after lines; the six near-identical `*EntryImpl` and `*ViewModelModule`/`*EntryModule` are enumerated individually rather than abbreviated.
