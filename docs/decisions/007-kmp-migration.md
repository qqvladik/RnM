# 007 — Kotlin Multiplatform + Compose Multiplatform migration (dual-stack)

**Status:** Proposed

## Context

The app is Android-only: Compose UI, Dagger 2 DI, Retrofit/OkHttp/Gson networking, Room
(Android builder), and Android resources. We want to reach **Compose Multiplatform on
Android + iOS + Desktop** without a big-bang rewrite and **without deleting the working
Android stack** while the new one is proven.

The codebase is already well-shaped for this: `api/model` is pure Kotlin, the `api/base/feature`
split (see [002](002-module-architecture.md)) maps onto KMP source sets, the MVI layer
(see [003](003-mvi.md)) uses atomicfu + `androidx.lifecycle.ViewModel` (now multiplatform),
Paging is built on `paging-common` (see [004](004-offline-paging.md)), Navigation uses type-safe
`@Serializable` routes (see [005](005-navigation.md)), and the UI is Compose-only
(see [006](006-ui-design-system.md)). The blockers are framework-bound: **Dagger, Retrofit,
the Room Android builder, and `res/` resources have no iOS support.**

## Decision

Migrate incrementally to KMP/CMP using a **dual-stack** layout selected at configuration time.

### 1. Target platforms

`androidTarget`, `iosArm64` / `iosSimulatorArm64`, and `jvm("desktop")`.
iosX64 (Intel iOS simulator) was removed in Plan CMP-1.11 — Kotlin/CMP 1.11.0 dropped the `iosX64` target upstream. Apple-silicon simulators use `iosSimulatorArm64`; real devices use `iosArm64`.
Web (wasm) is **out of scope** (it would force `expect/actual` around `Dispatchers.IO`,
SQLite/Room, and the OkHttp engine).

> iOS can only be **built on macOS/CI** — development happens on Windows, so the iOS target
> compiles in CI (`macos-latest`) only.

### 2. Two stacks, one switch: `-Pstack`

A Gradle property selects which implementations are wired into the app:

| | `-Pstack=legacy` (default, transitional) | `-Pstack=kmp` |
|---|---|---|
| Targets | Android only | Android + iOS + Desktop |
| DI | Dagger 2 (`di_dagger`) | kotlin-inject + anvil (`di_kotlininject`) |
| HTTP | Retrofit + OkHttp + Gson (`remote_retrofit`) | Ktorfit + Ktor + kotlinx.serialization (`remote_ktorfit`) |
| DB | Room-KMP (Android driver path) | Room-KMP (`BundledSQLiteDriver`) |
| Resources | Compose Multiplatform resources | Compose Multiplatform resources |

The legacy stack stays buildable and CI-tested for the whole migration; we flip the default to
`kmp` only when iOS/Desktop are green. Dagger and Retrofit are JVM/Android-only, so
`stack=legacy` is intentionally Android-only — there is no "Dagger on iOS" to keep working.

### 3. DI-agnostic impls + relocated wiring

Implementation classes (repositories, use cases, mappers, paging sources, **ViewModels**,
`*EntryImpl`s) lose all framework DI annotations (`@Inject`, `@Module`, `@AssistedInject`,
`javax.inject.*`) and expose **plain constructors**. They live in shared `commonMain`.

The DI graph itself — every `@Component`/`@Module`/multibinding/assisted-factory — **moves into
the two wiring modules** `di_dagger` (legacy, androidMain-only) and `di_kotlininject` (KMP).
These are the *only* modules that know a DI framework exists. Each depends on all impl + api +
feature modules and on its stack's HTTP module, and builds the full graph:

- the layer chain currently in `AppComponent.init()` (Android deps → network → storage → data →
  domain → app);
- the `FeatureEntries` multibinding map (binding each `*EntryImpl`);
- the ViewModel map / assisted factories consumed by `ViewModelFactory`.

This **centralises** wiring that ADR [005](005-navigation.md) deliberately decentralised
(each feature spun up its own `@FeatureScope` component). That trade is accepted **for the
coexistence period**: it is the only way to support two DI frameworks without duplicating every
feature's component. Once `stack=legacy` is retired, kotlin-inject-anvil's
`@ContributesBinding`/`@ContributesTo` can push wiring back into the feature modules and restore
the decentralised shape.

### 4. Platform seams (`expect`/`actual`)

`AndroidDependenciesProvider.provideContext(): Context` is removed from common code. A
platform-neutral `PlatformProvider` exposes only what shared code actually needs after migration
(database file path, HTTP engine). `Context` is confined to `androidMain` inside `di_dagger` and
the Android Room driver. Other seams: `android.util.Log` (→ Kermit/Napier), the
`java.net.Socket` connectivity check in `core` (→ per-platform), splash/edge-to-edge and deep-link
`Intent`/`Uri` handling (→ each app entry point), and secrets/base-URL (`secrets-gradle-plugin` →
BuildKonfig).

### 5. Resources

`design_system` (Inter font, ~35 `ic_*` vector XMLs) and shared strings move to
`commonMain/composeResources/`. CMP renders Android vector XML directly, so drawables move
without re-authoring. `RnmIcons`/`RnmIconsRes` change from `Int` ids to `DrawableResource`.
Launcher icons, `themes.xml`, splash stay per-platform.

## Why (over alternatives)

- **Dual-stack over branch-or-replace:** keeps a shippable Android app at every commit and lets us
  A/B Retrofit↔Ktorfit and Dagger↔kotlin-inject on the same tree, which is the stated goal.
- **kotlin-inject + anvil over Koin/Metro:** it is the only KMP option that preserves all four
  Dagger features this codebase actually uses — scopes, multibindings (`FeatureEntries`, the VM
  map), assisted injection (ViewModels, paging factories), and compile-time graph validation.
  Koin would drop compile-time safety and turn the multibinding registry into manual DSL; Metro is
  promising but the least battle-tested.
- **Ktorfit over plain Ktor:** `RnmApi`'s annotated-interface shape (`@GET/@Query/@Path`) survives
  almost verbatim, minimising churn in the parallel remote module.
- **Config-time `-Pstack` over flavors/runtime flags:** flavors don't generalise to the iOS/Desktop
  entry points, and a runtime flag is impossible because the legacy stack can't link on iOS.
- **Migrate Room rather than duplicate it:** Room 2.7 is already KMP-capable and runs on Android
  identically, so a second Android-only Room module would be pure duplication. Only the
  genuinely-incompatible concerns (HTTP, DI) get parallel modules.

## Consequences / notes

- The `app` module becomes a shared `composeApp` (root `@Composable App()`) plus thin per-platform
  launchers (Android `MainActivity`, iOS `MainViewController`, Desktop `main`), and an `iosApp`
  Xcode project.
- **Toolchain baseline raised (CMP-1.11 plan, 2026-06-28):** Kotlin 2.1.10→2.2.20 (KSP2), Compose Multiplatform 1.7.3→1.11.1, Dagger 2.53.1→2.60, Room 2.7.1→2.8.4, lifecycle/nav on the 2.9.x line, **minSdk 21→23** (CMP 1.11.1 requires it). AGP stays 8.8.2 / compileSdk 35 (lifecycle 2.11.x — the exact CMP-1.11.1 pairing — was declined as it forces AGP 9.1.0 + compileSdk 37).
- Every existing convention plugin is Android-bound and is **supplemented** (not replaced) by KMP
  conventions so legacy modules keep compiling. See the companion docs:
  - `docs/kmp/per-module-checklist.md` — per-module source-set & seam checklist.
  - `docs/kmp/convention-plugins.md` — draft KMP convention plugins, catalog and `settings.gradle.kts` changes.
  - `spike/` — isolated, **compiling** end-to-end proof of the new stack (KMP + Compose Multiplatform
    + Ktor + kotlinx.serialization + kotlin-inject cross-module DI + multiplatform `ViewModel`) for the
    `characters_list` vertical on Desktop. See `spike/README.md` for the four concrete findings (notably:
    Ktorfit needs KSP2 on Kotlin 2.1.10 → the spike uses plain Ktor; kotlin-inject child components
    can't repeat the parent scope).
- **No tests exist today** (`src/test`/`src/androidTest` are empty). Characterization tests around
  `domain`/`data`/`core` paging are a **prerequisite**, not a follow-up — they are the only
  regression net for a refactor this wide.
- Interactions with existing tech debt: this resolves [TECH-DEBT #5](../TECH-DEBT.md) (drops the
  pinned pre-release Navigation by moving to CMP Navigation). It does **not** fix #2
  (`Flow<PagingData>` `@Unstable` state) or #3 (`RemoteMediator` pinned to page 1) — those travel
  unchanged — and #6 (lazy-grid animation glitches) may behave differently on iOS and needs
  re-QA. #1 (release minify off) and #4 (catalog-in-plugin hack) are unaffected.
- The `removal of Dagger annotations from impls` (flagged for later discussion) is **decided here**
  as the DI-agnostic-impls direction (§3); revisit only the relocation granularity (centralised
  `di_*` modules now vs. anvil-decentralised later).
- Plan 07 (a–d, 2026-06-27) delivered both wiring modules: `di_dagger` (legacy, centralised) and `di_kotlininject` (kmp, single `@AppScope` component — anvil decentralisation deferred to post-legacy-retirement per §3). The kmp DI graph desktop-compiles and passes a runtime smoke; it is wired into an app entry at Plan 08.

### Plan 08 (2026-07-22) — composeApp shipped, first real run of the kmp graph

- **The `app` module is now a composeApp.** `App()`, the three nested NavHosts, `TopLevelDestination`
  and `MainRoute` live in `commonMain`; `MainActivity` is `androidMain`, the Desktop `main` is
  `desktopMain`, and `MainViewController` is written in `iosMain`. The DI bootstrap is a
  stack-selected seam, so the Android entry builds either `AppComponent` (`di_dagger`) or
  `RnmKmpComponent` (`di_kotlininject`) from the same source. The Gradle module keeps the name `app`
  (renaming the directory bought nothing and would churn every path).
- **Both stacks produce working Android APKs**, A/B'd screen-by-screen for behavioural parity, and
  `-Pstack=kmp` additionally produces a working Desktop app. **`-Pstack=legacy` is still the
  default**; flipping it needs iOS green and is out of scope until Plan 10+.
- **iOS is written, not compiled.** `iosMain`'s entry point exists and the iOS *metadata* gate is
  green under both stacks, but no `linkDebugFrameworkIos*` has ever run — the `iosApp/` Xcode project
  and the first real iOS compile/link belong to Plan 09.
- **Desktop is a CI smoke target, not a product** — see the resolved question below.
- **Scoping (07d risk #5) closed.** `provideFeatureEntries` / `provideViewModelFactory` are now
  `@AppScope`; they were rebuilt on every recomposition of `Navigation()` and of every screen.
  This is *parity* with `di_dagger`, where both live on the app-lifetime `AppComponent`. The kmp
  graph collapses Dagger's `@FeatureScope` layer into the single `@AppScope` component, which is
  effective parity because `di_dagger`'s `AppComponent`/`DomainComponent` are themselves constructed
  exactly once inside `AppComponent.init()`. Per-nav-entry ViewModel lifetime is supplied by
  `NavBackStackEntry`'s `ViewModelStore` via `rememberFeatureViewModel`, **not** by DI, so scoping
  the factory cannot leak a ViewModel across destinations (verified statically and by navigating
  between two detail entries at runtime).
- **CI now gates the kmp stack too** (`.github/workflows/continuous-integration.yml`, `kmp-stack`
  job). The pre-existing metadata gate ran without `-Pstack`, i.e. with `di_kotlininject` and
  `remote_ktorfit` outside the build graph entirely — which is why a Kotlin/Native `Dispatchers.IO`
  break sat latent from Plan 07d until Plan 08 found it.
- Resolves [TECH-DEBT #9](../TECH-DEBT.md) (bundled-driver upgrade-install over a framework-driver
  build is non-destructive, QA'd on both stacks). Adds one new debt item: `remote_ktorfit`'s
  `fetchMultiple*` decodes a list where the API returns a bare object for a single id.

## Resolved questions

- **Does Desktop ship as a product, or stay a CI smoke target? — CI smoke target (Plan 08).**
  Desktop is kept because it is the cheapest end-to-end *runtime* check of the KMP stack on a
  non-Apple CI host, and running it immediately paid for itself: it caught two defects no compile
  gate could see — a missing `kotlinx-coroutines-swing` artifact (no Main dispatcher → hard crash at
  startup) and a Coil `coil-network-okhttp` fetcher that was wired in `androidMain` only, so every
  image on desktop was blank. It is explicitly **not** productised: no packaging or installer, no
  menu bar, no window-state persistence, no deep-link handling, and no layout tuning for wide
  windows. Treat desktop regressions as build-health signals, not user-facing bugs.

## Open questions

- CMP parity for `material3-adaptive` + `navigation-suite-scaffold` (used by
  `RnmNavigationSuiteScaffold`) on iOS — verify early; may need a custom scaffold on iOS.
  *(Partially answered by Plan 08: the adaptive scaffold works on **desktop**, correctly rendering
  the navigation rail for an expanded window class with no crash. iOS remains unverified.)*
- ViewModel-factory ownership after centralisation (one root `ViewModelFactory` vs. per-feature) —
  see checklist `core_ui` row.
- **Re-decentralising DI wiring into the feature modules (restore the ADR [005](005-navigation.md)
  shape).** §3 centralised all wiring into `di_dagger`/`di_kotlininject` *only* for the
  coexistence period, and commits to pushing it back per-feature once `stack=legacy` retires. The
  open decisions on *how/when*:
  - **kmp stack — do it via anvil at Plan 07d, not after.** kotlin-inject-anvil's
    `@ContributesBinding`/`@ContributesTo`/(`@ContributesSubcomponent`) let each feature module
    declare its own bindings and a root `@MergeComponent(AppScope::class)` auto-collect them at
    compile time — no central module enumerating features, so a feature dev touches only their own
    module. **Design `di_kotlininject` decentralised from day one** rather than mirroring
    `di_dagger`'s centralised shape; building centralised then refactoring is the wasteful path.
  - **legacy stack — leave `di_dagger` centralised.** Plain Dagger 2 has no cross-module
    contribution mechanism, so decentralising it means re-introducing the per-feature
    `@Subcomponent`s Plan 07a deleted, on a module slated for deletion at legacy retirement —
    throwaway work. Do not.
  - **Module shape (kmp end-state):** 2 modules/feature — `:<f>_api` (commonMain SPI) +
    `:<f>` (impl with anvil annotations). A 3rd per-feature `:<f>_di` module is only justified if
    we want to preserve §3's "impls don't know DI exists" principle (see tension below). A
    4-module-per-feature split is not worth the module-proliferation cost (config time +
    convention-plugin boilerplate × every module). Gradle names stay flat (see
    [002](002-module-architecture.md)); group by directory under `sources/feature/<f>/{api,impl}`.
  - **Tension to resolve at 07d:** anvil's `@ContributesBinding` is a DI annotation living *in the
    impl module*, which trades away §3's "impl modules don't know a DI framework exists" rule.
    Either accept that for the kmp stack (annotations in `:<f>`), or pay for a per-feature `:<f>_di`
    module to keep impls annotation-free. Decide explicitly when writing the 07d plan.
  - **Timing:** the live graph is only fully decentralised *after* the default flips to `kmp` and
    `di_dagger` is deleted (post-Plan 08+); until then both stacks coexist and decentralising now
    would force maintaining it across two DI frameworks at once.
