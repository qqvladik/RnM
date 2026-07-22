# KMP migration — per-module source-set checklist

Companion to [decision 007](../decisions/007-kmp-migration.md). One row of work per module.
Read 007 first for the dual-stack model and the `-Pstack` switch.

## Legend

- **Kind**
  - `shared` — KMP module, code in `commonMain`, all targets (android/ios/desktop).
  - `shared-compose` — `shared` + Compose Multiplatform.
  - `legacy` — Android-only module, kept for `stack=legacy` (`com.android.library`, untouched plugins).
  - `new` — new KMP module added for `stack=kmp`.
  - `app` — application / entry points.
- **Source sets**: `c` = commonMain, `a` = androidMain, `i` = iosMain, `d` = desktopMain.
- DI annotations are **stripped from impls** and live only in `di_dagger` / `di_kotlininject` (007 §3).

Mechanical move for every `shared` module: `src/main/java/**` → `src/commonMain/kotlin/**`; swap
`scripts.android-module-convention` → `scripts.kmp-module-convention` (see
[convention-plugins.md](convention-plugins.md)).

---

## api/ — all become `shared`, pure (no Compose unless noted)

| Module | Kind | Work | Gotchas |
|---|---|---|---|
| `model` | shared | Move as-is to `commonMain`. **Already pure Kotlin** (verified: zero android/java imports). | None. The easy win — do it first to validate the KMP convention plugin. |
| `domain_api` | shared | UseCase interfaces + `DomainProvider`. Move to `commonMain`. Drop any `javax.inject` qualifiers; provider interfaces don't need them. | `DomainProvider` is consumed by `DependenciesProvider`; keep it framework-free. |
| `data_api` | shared | Repository interfaces + `DataProvider` + `*ResultDto`. `commonMain`. | Pure. |
| `database_api` | shared | DAO interfaces + `StorageProvider` + `Transaction`. `commonMain`. | `Transaction` abstraction already isolates Room's `withTransaction` — keep it; the Room-KMP impl supplies the `actual` behaviour. |
| `remote_api` | shared | Api interfaces + `*Response` DTOs + `*FilterQuery` + `NetworkProvider`. `commonMain`. **Add `@Serializable`/`@SerialName` to all DTOs.** | `@Serializable` is required by the Ktorfit stack and ignored by Gson, so it's safe for both stacks. |
| `characters_list_api`, `character_detail_api`, `episodes_list_api`, `episode_detail_api`, `locations_list_api`, `location_detail_api` | shared-compose¹ | Nav-entry interfaces (`*Entry`) + `@Serializable` `*Route`. `commonMain`. | ¹ These extend `ComposableFeatureEntry` and reference navigation types (`NavDeepLink`, `NamedNavArgument`) from `core_ui`, so they pull in CMP Navigation. Keep routes `@Serializable` (already are). |

---

## base/

### Shared business logic (annotation-free in `commonMain`)

| Module | Kind | Work | Gotchas |
|---|---|---|---|
| `core` | shared | Move `paging/PagingSource` (already `paging-common`), `Constants`, `SeasonEpisodeExt`, `KotlinExt`, dispatcher qualifiers. **Seams:** (1) `ConnectionCheckUtil.checkConnection` uses `java.net.Socket` → `expect fun checkConnection(): Boolean` with `a`/`i`/`d` actuals (Android/Desktop reuse the Socket version in `a`+`d`; iOS uses `NWPathMonitor` or attempt-request semantics). (2) `AndroidDependenciesProvider.provideContext(): Context` → delete from common; replace with `PlatformProvider` (see below). (3) `DispatchersModule` is Dagger → move to `di_*`; keep a plain `RnmDispatchers`/qualifier in common. | `Dispatchers.IO`/`Default` exist on android/ios/desktop — fine. `FeatureScope`/`Dispatcher` are `javax.inject` annotations → Dagger needs them (legacy), kotlin-inject needs its own; define both sets, used only from the respective `di_*` module. |
| `data` | shared | Repository impls, `paging/` (RemoteMediators + PagingSources + creators), mappers, `NetworkManager`. Move to `commonMain`; **strip `@Inject`/`@AssistedInject`** → plain constructors + plain factory classes. Keep `ExperimentalPagingApi`/`ExperimentalCoroutinesApi` opt-ins. | Assisted-inject paging factories (`*PagingSourceCreator`, `*RemoteMediatorCreator`) become hand-written factory classes; their construction moves to `di_*`. |
| `domain` | shared | UseCase impls. `commonMain`; strip `@Inject`. | Pure once de-annotated. |
| `dependencies` | shared | `DependenciesProvider` interface stays in `commonMain` but **drops `AndroidDependenciesProvider`**; compose it from `PlatformProvider` + `NavigationProvider` + `DomainProvider`. Move `App.kt` (the `Application.dependenciesProvider` extension) to **`androidMain`** (it's an Android bootstrap); add `i`/`d` equivalents. | `LocalDependenciesProvider` (staticCompositionLocalOf) is CMP-safe. |

### Persistence — migrate Room to KMP (shared by both stacks)

| Module | Kind | Work | Gotchas |
|---|---|---|---|
| `database_room` | shared | Keep entities, DAOs, converters, mappers in `commonMain`. **Builder/driver split:** `RoomModule.provideDataBase` (Android `databaseBuilder(context,…)`) → KMP `Room.databaseBuilder<RnmDatabase>(name = dbPath)` + `.setDriver(BundledSQLiteDriver())` + query coroutine context. Add the KMP `@ConstructedBy(RnmDatabaseConstructor::class)` + `expect object RnmDatabaseConstructor : RoomDatabaseConstructor<RnmDatabase>`. `expect fun dbFilePath(): String` (`a`: `context.getDatabasePath`; `i`: `NSDocumentDirectory`; `d`: user dir). Swap `scripts.room-convention` → `scripts.room-kmp-convention`. | `room.generateKotlin=true` already set ✅. `withTransaction` → KMP transaction API behind the existing `Transaction` interface, so call sites in `core/PagingSource` and `RoomModule` don't change. The actual DB *construction* (Context on Android) is wired in `di_*`, not here. |

### HTTP — parallel modules

| Module | Kind | Work | Gotchas |
|---|---|---|---|
| `remote_retrofit` | legacy | **Leave as-is.** Stays `com.android.library` + `scripts.dagger-convention`, included only when `stack=legacy`. Implements `remote_api`. | Don't migrate; it's the control arm of the A/B. Chucker stays here (Android-only). |
| `remote_ktorfit` | new | New KMP module implementing `remote_api`. `commonMain`: `HttpClient` + `ContentNegotiation(json)` + `Logging`. **Engines per source set:** `a` OkHttp, `i` Darwin, `d` OkHttp/CIO. Base URL via BuildKonfig. | **Ktorfit vs plain Ktor:** Ktorfit keeps the `@GET/@Query` interface style but on Kotlin 2.1.10 needs KSP2 (spike finding). The spike proved **plain Ktor** works with no KSP at all — `RnmApi` stays a hand-written interface + a Ktor impl, only the call site differs from Retrofit. Drop `ScalarsConverterFactory` (already `//TODO remove`). `IdFromUrlExt`/`InfoResponseMapperExt` are pure → move to `commonMain`. `HttpClient { }` needs no expect/actual (engine resolved per classpath). |

### DI — parallel wiring modules (the only modules that import a DI framework)

| Module | Kind | Work | Gotchas |
|---|---|---|---|
| `di_dagger` | new (legacy stack) | **androidMain-only.** Relocate every Dagger `@Component`/`@Module`/`@Component.Factory` here: today's `AndroidDependenciesComponent`, `NetworkRetrofitComponent`, `StorageRoomComponent`, `DataComponent`, `DomainComponent`, `AppComponent`, the `ViewModelFactoryModule`, **all six feature `*Component`/`*ViewModelModule`/`*EntryModule`**. Provide impls' plain constructors via `@Provides`. Build `FeatureEntries` multibinding + ViewModel map. | Depends on all impl/api/feature modules + `remote_retrofit` + `database_room`. Holds the `Context`. This is where the bulk of the relocation lands. |
| `di_kotlininject` | new (kmp stack) | **KMP.** kotlin-inject + anvil graph mirroring the layer chain + `FeatureEntries` + VM map. Scopes via `@SingleIn(AppScope)`; multibindings via `@IntoMap`; assisted ViewModels via kotlin-inject assisted. Engines/driver wired per platform source set. | Depends on all impl/api/feature modules + `remote_ktorfit` + `database_room`. Start by porting one feature end-to-end before doing all six. |

### UI infrastructure & design system

| Module | Kind | Work | Gotchas |
|---|---|---|---|
| `core_ui` | shared-compose | MVI (`MviViewModel`, `Transform`, `StateWithEffects`, `SideEffects`, `Multimap`, `UniqueIntent`) → `commonMain`; replace `android.util.Log` (Kermit/Napier or `expect`). `ViewModel`/`viewModelScope` from multiplatform lifecycle. Navigation scaffolding (`FeatureEntry`, `NavHostControllerExt`, typesafe/string entries) → CMP Navigation. `ViewModelFactory` SPI stays DI-agnostic; `daggerViewModel` → rename `rememberFeatureViewModel`, still backed by lifecycle `viewModel{}` + `createSavedStateHandle()`. Cards/filters/`Detail`/`SearchFilterAppBar` → `commonMain`. | **Decision:** centralise to one root `ViewModelFactory` (the existing `DaggerViewModelFactory` already takes full VM maps) exposed via `DependenciesProvider`; `*EntryImpl` pulls VM from `LocalDependenciesProvider` instead of `*Component.init(...)`. Coil3 is KMP; icon resolvers reference `design_system` `DrawableResource`s. |
| `design_system` | shared-compose | Move composables to `commonMain`. **Resources:** `res/font/inter_*` + `res/drawable/ic_*` → `commonMain/composeResources/{font,drawable}/`. `InterFontFamily`: `Font(R.font…)` → `Font(Res.font…)`. `RnmIcons`/`RnmIconsRes`: `Int` ids → `DrawableResource`; `vectorResource(...)`/`painterResource(...)` from CMP resources. `LikeButton` `ImageVector.vectorResource(R.drawable…)` → CMP. | **Verify `material3-adaptive` + `material3-adaptive-navigation-suite` on CMP/iOS** (`RnmNavigationSuiteScaffold`) — highest-risk dependency. Android vector XML is supported by CMP resources, no SVG re-authoring. |

### feature/ — all `shared-compose`, DI-agnostic

Same shape for all six (`characters_list`, `character_detail`, `episodes_list`, `episode_detail`,
`locations_list`, `location_detail`):

| Part | Work |
|---|---|
| `*Screen`, `*Contract`, `*Transforms` | Move to `commonMain` unchanged (Compose + MVI, already portable). |
| `*ViewModel` | **Strip `@AssistedInject`/`@Assisted`/`@AssistedFactory`** → plain constructor `(savedStateHandle, useCase…)`. Keep `viewModelScope`, `cachedIn` (paging-common). The nested `Factory` interface becomes a plain functional factory wired in `di_*`. |
| `*EntryImpl` | Stop calling `XComponent.init(provider).getViewModelFactory()`. Instead get the root `ViewModelFactory` from `LocalDependenciesProvider` and `rememberFeatureViewModel<XViewModel>()`. The class itself becomes annotation-free. |
| `di/` package (`*Component`, `*ViewModelModule`, `*EntryModule`) | **Delete from the feature**; recreate as bindings inside `di_dagger` (legacy) and `di_kotlininject` (kmp). |

---

## app/ → composeApp (+ entry points)

**✅ Done — Plan 08 (2026-07-22).** The Gradle module keeps the flat name `app`; "composeApp" is the
shape, not a rename. Both stacks build an Android APK (A/B'd for behavioural parity) and `-Pstack=kmp`
also runs on Desktop. `-Pstack=legacy` remains the **default**. iOS entry source is **written but
never compiled or linked** — Plan 09 owns `iosApp/` and the first `linkDebugFrameworkIos*`.
Per-row status in the last column.

| Concern | Source set | Work | Status |
|---|---|---|---|
| Root `App()` composable | `commonMain` | Lift `RnmTheme { Surface { CompositionLocalProvider(LocalDependenciesProvider …) { Navigation() } } }` out of `MainActivity` into a shared `App(dependenciesProvider)`. | ✅ |
| `Navigation.kt` (3 nested NavHosts), `TopLevelDestination`, `MainRoute` | `commonMain` | Port to CMP Navigation; `composable(KClass)`, `toRoute<>()`, type-safe routes carry over. | ✅ |
| `MainActivity` | `androidMain` | Keep `installSplashScreen`, `enableEdgeToEdge`, `setContent { App(...) }`; deep-link `Intent`/`Uri` → `navController.navigate(uri)`. | ✅ |
| iOS entry | `iosMain` + `iosApp/` | `fun MainViewController() = ComposeUIViewController { App(...) }`; deep links via SwiftUI `onOpenURL`. New Xcode project. | ⚠️ source written in `iosMain` (+ `iosAppMain` for the KSP-generated `create`); **not compiled** on any host. `iosApp/` Xcode project → Plan 09. |
| Desktop entry | `desktopMain` | `application { Window { App(...) } }`. | ✅ runs; kept as a **CI smoke target, not a product** — see [007](../decisions/007-kmp-migration.md) resolved questions. |
| `AppComponent.init(context)` | per stack | Becomes the platform DI bootstrap from the active `di_*` module; Android passes `Context`, iOS/Desktop pass `PlatformProvider` (db path, engine). | ✅ stack-selected bootstrap seam (`androidLegacyMain` / `androidKmpMain`); desktop + iOS build `RnmKmpComponent` directly. |
| Deep-link `Uri` parsing, `NavHostControllerExt` | `expect`/`actual` | Android `Uri`/`Intent`; iOS/Desktop URL strings. | ✅ on Android. Desktop/iOS have **no** URL-scheme handling yet. |
| Launcher icons, `themes.xml`, `colors.xml`, splash | `androidMain` | Stay Android resources. iOS/Desktop get their own app icons / launch screens. | ✅ Android only; desktop uses the default window chrome. |
| App `strings.xml` | `commonMain/composeResources` | If shared; else per-platform. | ✅ |

---

## Cross-cutting seams summary (`expect`/`actual`)

| Seam | Today | android | ios | desktop |
|---|---|---|---|---|
| Connectivity | `java.net.Socket` (`core`) | Socket | `NWPathMonitor`/attempt | Socket |
| Logging | `android.util.Log` | logcat | NSLog/Kermit | stdout/Kermit |
| DB file path | `Context.getDatabasePath` | Context | `NSDocumentDirectory` | user home dir |
| HTTP engine | OkHttp (Retrofit) | OkHttp | Darwin | OkHttp/CIO |
| Secrets / base URL | `secrets-gradle-plugin` | BuildKonfig | BuildKonfig | BuildKonfig |
| Deep links | `Intent`/`Uri` | Intent | `onOpenURL` | URI scheme |
| Platform context | `provideContext(): Context` | wraps Context (in `di_dagger`/androidMain) | none needed | none needed |

## Suggested order

1. `model` (prove the toolchain) → `domain_api`/`data_api`/`database_api`/`remote_api`.
2. `core` (seams) → `data`/`domain` (de-annotate).
3. `database_room` → Room-KMP.
4. `remote_ktorfit` (new) — leave `remote_retrofit` alone.
5. `di_kotlininject` (new), starting with **one** feature end-to-end; relocate Dagger into `di_dagger`.
6. `core_ui` + `design_system` (resources) → remaining `feature/*`.
7. `composeApp` + Android entry; then Desktop (cheap), then iOS (CI/macOS).
