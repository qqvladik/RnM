# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Why the project is the way it is

Before changing architecture, read the decision records — they capture *why*, not just *what*:
- `docs/decisions/` — Architecture Decision Records (build system, modules, MVI, paging, navigation, UI), one short file per theme.
- `docs/TECH-DEBT.md` — known suboptimal choices and the reason each is unresolved. **Don't "fix" these blindly; read the reason first.**

## Build Commands

```bash
# Build
./gradlew app:assembleDebug
./gradlew app:assembleRelease
./gradlew app:build

# Tests
./gradlew app:test                    # unit tests
./gradlew connectedAndroidTest        # instrumented tests
./gradlew :<module>:test              # tests for a specific module
```

## Module Structure

All source modules live under `sources/` and are auto-discovered by `settings.gradle.kts`. Module names are flat (no nesting in Gradle), matching the directory name.

```
app/               — App entry point: MainActivity, AppComponent, Navigation host
build-logic/       — Precompiled convention plugins for Gradle
sources/
  api/             — Interface-only modules (no implementations)
    model/         — Shared domain models (Character, Episode, Location + filters)
    domain_api/    — UseCase interfaces + DomainProvider
    data_api/      — Repository interfaces + DataProvider
    database_api/  — DAO interfaces, Room entities, StorageProvider
    remote_api/    — Retrofit API interfaces, response DTOs, NetworkProvider
    *_api/         — Feature navigation entry interfaces (e.g. CharactersListEntry)
  base/            — Implementation modules
    core/          — Coroutine dispatchers, DI scope, PagingSource base, utilities
    core_ui/       — MVI framework, FeatureEntry/navigation system, shared UI composables
    data/          — Repository impls, paging (RemoteMediators + PagingSources), mappers
    domain/        — UseCase implementations
    database_room/ — Room database implementation
    remote_retrofit/ — Retrofit network implementation
    design_system/ — Theme, colors, typography, shared Compose components, icons
    dependencies/  — DependenciesProvider interface (aggregates all providers for features)
  feature/         — Feature modules (characters_list, character_detail, episodes_list, etc.)
```

## Convention Plugins (build-logic)

Apply to module `build.gradle.kts` files via:
- `scripts.android-module-convention` — Android library defaults (compileSdk 35, JVM 21); legacy-only modules
- `scripts.dagger-convention` — adds Dagger 2 + KSP processing
- `scripts.kmp-module-convention` — KMP library defaults (android + desktop + iOS targets, JVM 21)
- `scripts.kmp-compose-convention` — Compose Multiplatform compiler + runtime deps
- `scripts.kmp-application-convention` — the `app` composeApp; auto-adds all non-api base modules as deps
- `scripts.room-kmp-convention` — Room KMP + per-target KSP + schema export
- `scripts.kotlininject-convention` — kotlin-inject + per-target KSP

## MVI Architecture

The custom MVI is in `core_ui`. The flow is:

```
UI → sendIntent() → executeIntent() → Flow<Transform> → reduce() → StateWithEffects
                                                                      ├── state (rendered by UI)
                                                                      └── sideEffects (one-shot navigation/actions)
```

Key types:
- `MviViewModel<TIntent, TStateWithEffects>` — base ViewModel; `initialize()` is called on first `stateWithEffects` subscription (lazy start)
- `Transform<TStateWithEffects>` — internal reducer: `fun reduce(current): TStateWithEffects`
- `StateWithEffects<TState, TSideEffect>` — pairs state with a thread-safe `SideEffects` collection
- `UniqueIntent` — marker interface; sending a new instance cancels any in-flight job of the same type
- `SideEffects` — atomic, consume-once iterable; iterate to consume and clear effects

Each feature has a `*Contract.kt` defining `Intent`, `SideEffect`, and `State` sealed types, a `*Transforms.kt` with `Transform` implementations, and a `*ViewModel.kt`.

## Navigation System

Three nested `NavHost` levels:
1. **Root NavHost** — routes to `MainRoute` (tab UI) or `deeplinkGraph`
2. **Main NavHost** — renders `RnmNavigationSuiteScaffold` with bottom nav tabs (`TopLevelDestination` enum)
3. **Per-tab NavHost** — each tab has its own backstack; tab re-click clears to root, second re-click scrolls to top (via `CurrentTabClickDispatcher`)

Feature screens are registered as `FeatureEntry` implementations using Dagger multibindings, collected into `FeatureEntries: Map<Class<out FeatureEntry<*>>, FeatureEntry<*>>` and injected via `LocalDependenciesProvider`.

To add a new screen:
1. Create `*Entry` interface in `sources/api/<feature>_api/` extending `ComposableFeatureEntry`
2. Implement `*EntryImpl` in `sources/feature/<feature>/` with `@Inject constructor`
3. Bind in the feature's `*EntryModule` with `@Binds @IntoMap @FeatureEntryKey`
4. Add the module to the feature's Dagger component

Navigation uses type-safe routes via `@Serializable` data classes/objects with `NavController.navigate(route)` and `SavedStateHandle.toRoute<RouteType>()`.

## Dagger 2 DI

Component initialization chain (in `AppComponent.init()`):
```
AndroidDependenciesComponent → NetworkRetrofitComponent + StorageRoomComponent → DataComponent → DomainComponent → AppComponent
```

Feature components depend on `DependenciesProvider` (provided by `AppComponent`), which exposes `FeatureEntries` and `DomainProvider`. Each feature creates its own `@FeatureScope` Dagger component on the fly inside its `*EntryImpl.AnimatedComposable` composable.

## Offline-First Paging

Each entity type has:
- `*RemoteMediator` — fetches from network, inserts into Room with `*PageKeyEntity` records keyed by `*FilterEntity`
- `*PagingSourceOffline` — reads from Room only (used when offline)
- `*PagingSourceOnline` — reads from Room backed by the RemoteMediator (used when online)
- `*PagingSourceCreator` / `*RemoteMediatorCreator` — assisted-inject factories for filter-parameterized creation

`PageKey` entities store `previousPageKey`/`nextPageKey` alongside `filter` and `characterId`, enabling filter-aware pagination from cache.
