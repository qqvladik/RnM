# Tech Debt / Known Issues

Suboptimal choices that are **known and intentional (for now)**, with the reason they're unresolved. The point: don't "fix" these blindly — read the reason first. Each links to the decision it relates to.

---

### 1. Release build has `isMinifyEnabled = false`

`build-logic/.../kmp-application-convention.gradle.kts` ships release with minification **off** (`// TODO true`) and uses the debug signing config (`fe2405d`; the setting was carried over verbatim from `application-convention`, which Plan 08 replaced and which has since been deleted).
**Why unresolved:** enabling R8/minify surfaced build problems that weren't worth fixing while the app is pre-1.0; turned off as a stopgap. **To fix:** re-enable, add proper ProGuard/R8 keep rules (Dagger, Room, Retrofit/Gson DTOs, kotlinx-serialization, Navigation routes), and a real signing config. Related: [001](decisions/001-build-system.md).

### 2. MVI state can't be `@Immutable` because of Paging

`Flow<PagingData<…>>` lives inside the UI state (e.g. `CharactersListState.characters`). Compose treats `Flow` as `@Unstable`, so the state always recomposes and can't be marked `@Immutable` (`3d88461`).
**Why unresolved:** there's no clean way to fit Paging 3 into a strictly immutable unidirectional state today (see [issuetracker 183495984](https://issuetracker.google.com/issues/183495984)). **Watch:** future Paging/Compose stability improvements. Related: [003](decisions/003-mvi.md).

### 3. `RemoteMediator` is pinned to `page = 1` on REFRESH

`CharacterRemoteMediator` (and siblings) always start REFRESH at page 1 instead of deriving the page from the anchor item. Room's `PagingSource` mishandles `PREPEND` when the remote key is > 1 — it scrolls to the top and prepends infinitely.
**Consequence:** the `Prepend` load state was removed from the UI; you can't resume a refresh mid-list from cache. **Why unresolved:** it's a Room `PagingSource` behaviour, not our bug. The commented-out anchor logic is left in `CharacterRemoteMediator` as a marker. Related: [004](decisions/004-offline-paging.md).

### 4. Version-catalog access inside convention plugins is a hack

`build-logic/.../extensions/ProjectExt.kt` exposes `val Project.libs get() = the<LibrariesForLibs>()` to reach the catalog from precompiled script plugins (`b6cb955`).
**Why unresolved:** Gradle has no first-class API for this yet ([gradle#15383](https://github.com/gradle/gradle/issues/15383)). **Watch:** remove the workaround once Gradle ships a supported accessor. Related: [001](decisions/001-build-system.md).

### 5. Navigation Compose pinned to a pre-release version

**RESOLVED (Plan 07b, 2026-06-29):** migrated to `org.jetbrains.androidx.navigation` 2.9.2 (CMP 1.11.1 / Kotlin 2.2.20 matrix); the Google `androidx.navigation` pin (was 2.9.8) is removed from the catalog.

*Original entry:* `navigation = "2.9.0-rc01"` in `libs.versions.toml`; there was even a temporary downgrade to `2.9.0-alpha04` to dodge a regression (`8220f4c`). **Why unresolved:** the type-safe non-reified navigation APIs the app relies on were only available in pre-release builds. **To fix:** move to the stable `2.9.x` once released and re-test deep links + nested NavHosts. Related: [005](decisions/005-navigation.md).

### 6. Occasional lazy-grid animation glitches

Item animations in the list grids sometimes jump or break, even in release builds (`3d88461`). Suspected causes: Room's PagingSource losing the visible item (#3 above), the `@Unstable` state (#2 above), and animation-API bugs themselves.
**Why unresolved:** entangled with #2 and #3; not worth chasing until those settle. Related: [004](decisions/004-offline-paging.md), [006](decisions/006-ui-design-system.md).

### 7. Newer Ktor (3.0.3 → 3.3.x) still deferred; KSP2 / Kotlin 2.2 shipped in Plan 07b

**Kotlin 2.2.20 + KSP2 (`ksp = "2.2.20-2.0.4"`) shipped in Plan 07b** (build commit `91ee4c8`, merged at `4a1b392`, 2026-06-28). KSP 2.0.x defaults to KSP2 — `gradle.properties` has no `ksp.useKSP2=false`; no opt-in flag is needed. The legacy Dagger 2.60 + Room 2.8.4 processors run green on this KSP2 toolchain (`:app:assembleDebug` has been passing throughout Plans 07c / 07c-list / 07d), so the old "keep KSP2 off to protect the frozen A/B baseline" rationale is resolved. `di_kotlininject` (Plan 07d) runs on that same KSP2 toolchain with **kotlin-inject 0.9.0** (`kotlinInject = "0.9.0"` in the catalog; the spike used 0.7.2 on a standalone 2.1.10/KSP1 sandbox — the production module is on 0.9.0 / KSP2).

The one remaining debt in this item:
- **Newer Ktor** (3.0.3 → 3.3.x) is low-risk and KSP-independent (plain Ktor is a pure library), but was held back to keep Plan 03 minimal; 3.0.3 works.

**Migration history (preserved):** the Dagger graph was centralised into `di_dagger` in Plan 07a (2026-06-27); the six feature ViewModels/`*EntryImpl`s were de-annotated and all six features moved to `commonMain` across Plans 07c / 07c-list (2026-06-29; the list features needed `androidx.paging` 3.4.2 for KMP `paging-compose`), so Dagger now exists **only** in `di_dagger` + `remote_retrofit`. `di_kotlininject` (Plan 07d) completes the kmp DI graph; the Ktor bump is the only remaining open action in this item.

**Note:** the often-cited "Ktorfit needs KSP2" was **not** the driver of the KSP2 upgrade — Ktorfit 2.4.0–2.5.1 ran on the prior KSP1/Kotlin-2.1.10 toolchain (see [`kmp/convention-plugins.md` §1](kmp/convention-plugins.md)); plain Ktor is chosen on its own merits regardless. Related: [007](decisions/007-kmp-migration.md), [001](decisions/001-build-system.md).

### 9. Android now opens the existing `rnm_database` file with the bundled SQLite driver — RESOLVED

**RESOLVED (Plan 08 Task 6, 2026-07-22):** the upgrade-install is non-destructive, verified end-to-end by manual QA on an API 36 x86_64 emulator.

Method: built the last pre-Plan-05 **framework-driver** debug APK from `fa0df55^` (= `dc31754`, still on `scripts.room-convention` with a plain `databaseBuilder(context, …)` and no `setDriver`), installed it, and populated the Room cache online — **80 characters / 51 episodes / 100 locations / 1266 episode-character + 722 location-character relations**, `user_version = 3`, Room `identity_hash 39c700ed…`. Then `adb install -r` of the current bundled-driver **kmp** APK **without uninstalling**, and launched with the network hard-disabled.

Result: every row count identical, same `user_version` and same `identity_hash`, and the materialised `rnm_database` hashed **byte-identically** before vs after (`032f0a78…`); the main DB file and its `-wal` kept identical size *and* mtime — the bundled SQLite opened the existing v3 WAL in place without rewriting or checkpointing it. The only new artifact is a zero-byte `rnm_database.lck`. Fully **offline**, all cached content rendered from Room with the app's "Offline mode" banner. logcat (buffer cleared immediately before the install) had **zero** Room/migration/destructive-fallback/corruption entries, and `libsqliteJni.so` loaded — positive confirmation the bundled driver really was in use, so the test exercised the intended path. Since Room never enters a migration path at all, `fallbackToDestructiveMigration` stays a latent safety net rather than an active behaviour. The same A/B onto the current **legacy** stack gave an identical result, so the outcome is stack-independent.

**Residual risk (a risk note, not open debt):** validated on a single emulator image (API 36 x86_64) against a DB written by that same framework-driver build — *not* a real shipped-release DB, *not* arm64 hardware, and never with the DB in a hot-journal / mid-write state. Because the schema and WAL format are identical either way and `fallbackToDestructiveMigration(true)` still guards version drift, the worst realistic outcome remains a re-fetchable cache rebuild; this app persists only network-derived cache, never user-authored data.

*Original entry:* Plan 05 switched the Android build from Room's framework SQLite driver to `BundledSQLiteDriver` (same driver used on desktop/iOS). The on-disk DB schema is identical (v3), and `fallbackToDestructiveMigration` guards against version drift, so the risk is low — but non-zero: if the bundled driver's newer SQLite processes the existing v3 WAL/file differently it could silently wipe cached data on upgrade-install.
**Why unresolved:** the switch is required for the KMP Room API (`setDriver` + `setQueryCoroutineContext` are mandatory with `BundledSQLiteDriver`); reverting to the framework driver on Android would mean a separate Android-only build path, which defeats the KMP goal. **Action (Plan 08 / QA):** manual QA upgrade-install over a prior framework-driver build (App Store or local APK) to confirm no destructive wipe or data-loss. **Resolved when:** Plan 08 (Android entry-point integration) validates the upgrade path. Related: [007](decisions/007-kmp-migration.md).

### 8. `Throwable.printStackTrace()` in `commonMain` blocks the iOS target — RESOLVED

**RESOLVED (2026-07-21, pre-Plan 08):** all four calls replaced with the existing `Logger.warn(tag, message)` seam, matching the `Logger.warn("CharacterRepositoryImpl", "getCharactersByEpisodeId: $e")` convention already used in `data`'s repositories — `Logger.warn("PagingSource", "load: $e")` and `Logger.warn("{Character,Episode,Location}RemoteMediator", "load: $e")`. No `expect fun` for stack-trace printing was needed. Verified with `compileCommonMainKotlinMetadata` + `compileIosMainKotlinMetadata` (the CI gates) and `:app:assembleDebug`, all green. `commonMain` is now free of `printStackTrace()`; the remaining calls live in `remote_retrofit` (androidMain/legacy JVM-only) and are not a Kotlin/Native concern.

*Original entry:* Four relocated `commonMain` files call `e.printStackTrace()` in their `catch` blocks: `core/.../paging/PagingSource.kt`, and `data/.../paging/{character,episode,location}/*RemoteMediator.kt`. `Throwable.printStackTrace()` is a JVM stdlib extension absent from Kotlin/Native, so these compile fine for desktop/android (the only targets Plan 04 builds) but will **hard-fail** `compileKotlinIos*` once the iOS target actually compiles.
**Why unresolved:** Plan 04's binding scope is commonMain + desktop + android; iOS source sets only *configure* on Windows and are not compiled until Plan 08+ (per [ADR 007](decisions/007-kmp-migration.md) and Plan 04's iOS deferral notes). Relocated untouched to honour Plan 04's "mechanical refactor only" constraint. **To fix before the first iOS compile (Plan 08/09):** replace each call with the existing `Logger.warn(...)` seam (the message is already logged alongside in the repositories) or add a small `expect fun` for stack-trace printing. Related: [007](decisions/007-kmp-migration.md).

### 11. `core_ui` carries an `androidMain`/`desktopMain`/`iosMain` `expect/actual` shim for `screenWidthDp()`

Plan 06b stated that `core_ui`'s `commonMain` files would move byte-for-byte with no new UI shims. In practice, `FilterDialog` used Android-only `LocalConfiguration.current.screenWidthDp` to cap the dialog width at 90 % of screen width. That call had to become an `expect/actual` seam across three source sets: `androidMain` uses `LocalConfiguration.current.screenWidthDp` (preserving the original Android behaviour exactly), while `desktopMain` and `iosMain` derive width from `LocalWindowInfo.current.containerSize.width` converted px→dp via `LocalDensity.current` (with the `ExperimentalComposeUiApi` opt-in, same as the sibling `isLandscape()` shim in `design_system`).
**Why unresolved:** CMP 1.11.1's common `WindowInfo` interface does not expose `containerSize` (only the skiko/Android platform layers do, and even there it is `@ExperimentalComposeUiApi`). A single `commonMain` implementation is impossible at this CMP version. **To fix:** when CMP promotes a stable common window-size API (e.g. `WindowInfo.containerSize` or an equivalent), collapse the three actuals into a single `commonMain` `screenWidthDp()`, delete the `core_ui` `desktopMain`/`iosMain` source sets for this file, and drop the `ExperimentalComposeUiApi` opt-in if it is no longer needed elsewhere. Plan 07a/07b left this `expect/actual` seam in place (it is UI, not DI/navigation); it remains the active mechanism at CMP 1.11.1 and is a recheck candidate at Plan 10's iOS QA. See also TECH-DEBT #10 (the sibling `isLandscape()` shim in `design_system`). Related: [007](decisions/007-kmp-migration.md), [006](decisions/006-ui-design-system.md).

### 10. `design_system` carries an `androidMain`/`desktopMain`/`iosMain` `expect/actual` shim for `isLandscape()`

Plan 06a stated that `design_system` would have no `androidMain` shim (unlike the 04/05 database and network modules), because it has no Dagger. In practice, the `isLandscape()` helper had to become an `expect/actual` seam across three source sets: `androidMain` uses `LocalConfiguration.current.orientation` (preserving the original Android behaviour exactly), while `desktopMain` and `iosMain` use `LocalWindowInfo.current.containerSize`.
**Why unresolved:** CMP 1.11.1's common `WindowInfo` interface does not expose `containerSize` — that property exists only in the skiko/android platform layers, and even there it is still `@ExperimentalComposeUiApi` (the `-opt-in=androidx.compose.ui.ExperimentalComposeUiApi` compiler flag in `design_system/build.gradle.kts` is therefore not dead — it silences the error in the desktop/iOS actuals). A single commonMain implementation is impossible at this CMP version. **To fix:** when CMP promotes `WindowInfo.containerSize` (or an equivalent window-size API) to the stable common interface, collapse the three actuals back into a single commonMain `isLandscape()`, delete the `design_system` `androidMain`/`desktopMain`/`iosMain` source sets, and drop the `ExperimentalComposeUiApi` opt-in from the build file. Plan 07a/07b left this `expect/actual` seam in place (it is UI, not DI/navigation); it remains the active mechanism at CMP 1.11.1 and is a recheck candidate at Plan 10's iOS QA. Related: [007](decisions/007-kmp-migration.md), [006](decisions/006-ui-design-system.md).

### 12. `material3-adaptive-navigation-suite` pinned to a pre-release

`org.jetbrains.compose.material3:material3-adaptive-navigation-suite` has no stable release for CMP 1.10.x/1.11.x; pinned to `1.11.0-alpha07` (decoupled from the `composeMultiplatform` version ref) as of the CMP-1.11 bump (2026-06-28). Used by `RnmNavigationSuiteScaffold` (bottom nav).
**Why unresolved:** JetBrains has not published a stable build for this generation. **Recheck:** when JetBrains stabilizes it, or if a future navigation plan replaces the adaptive scaffold.

**Plan 08 finding (2026-07-22):** the alpha **works on desktop**. `RnmNavigationSuiteScaffold` running in the desktop app correctly resolved an expanded window size class and rendered the navigation **rail** (not the bottom bar), with no crash and a sane layout; tab switching through the rail navigated normally. This answers the desktop half of [ADR 007](decisions/007-kmp-migration.md)'s "CMP parity for the adaptive scaffold" open question — **iOS is still unverified** (Plan 09/10). **Not resolved:** the pre-release pin itself is unchanged, which is what this item is about.

**Watch (non-blocking):** CMP 1.11.1 emits KLIB `unique_name` duplicate warnings (`androidx.savedstate`/lifecycle vs `org.jetbrains.androidx.savedstate`/lifecycle) — warnings only, build green. Still emitted throughout Plan 08 (noted at Task 5), and the desktop app plus both Android APKs run fine with them present, so there is no observed runtime effect; they remain noise from the dual androidx/JetBrains artifact coordinates and should clear when the JetBrains ports converge on the upstream `unique_name`.

### 13. `fetchMultiple*` mis-decodes a single-id response (both stacks) — RESOLVED

**RESOLVED (2026-07-25).** Fixed test-first on both stacks. `CharacterApiImpl.fetchCharactersByIds` and `EpisodeApiImpl.fetchEpisodesByIds` now branch on `ids.size == 1` and delegate to `fetchSingleCharacter`/`fetchSingleEpisode`, wrapping the result in `listOf(...)`; the multi-id path is unchanged. The branch lives in the `*ApiImpl` layer on **both** `remote_ktorfit` and `remote_retrofit` so the two stacks stay structurally identical.

Covered by new decoding tests that reproduce the real API's array-vs-bare-object contract per request:
- `remote_ktorfit/src/commonTest/.../api/{Character,Episode}ApiImplTest.kt` — ktor `MockEngine`, run by `:remote_ktorfit:desktopTest`.
- `remote_retrofit/src/test/.../api/{Character,Episode}ApiImplTest.kt` — `MockWebServer` behind a real Retrofit built with the **same converter chain as `RetrofitModule`** (Scalars then Gson), run by `:remote_retrofit:testDebugUnitTest`. This is the module's first test source set; it added `junit` + `okhttp-mockwebserver` + `kotlinx-coroutines-test` to the catalog.

Both tests were confirmed RED first, failing with exactly the two decoder errors quoted below.

**Second defect found while fixing this — the legacy multi-id URL was malformed too.** Retrofit has no `@Path` converter for collections, so `@Path("ids") ids: List<Int>` fell back to `List.toString()`: `fetchCharactersByIds(listOf(7, 8))` requested **`/character/[7, 8]`**, not `/character/7,8` (proven by asserting the `MockWebServer` recorded path). That broke *every* legacy `fetchCharactersByIds`/`fetchEpisodesByIds` call, not only the single-id case — the original write-up below missed it because it reasoned about the return type alone and never exercised the request. `RnmApi.fetchMultiple*` now takes a pre-joined `ids: String` and the callers pass `ids.joinToString(",")`. The ktor stack was never affected: `RnmApiImpl` already built the path with `joinToString(",")` by hand.

*Original entry:* `RnmApiImpl.fetchMultipleCharacters` (`sources/base/remote_ktorfit/.../remote/RnmApiImpl.kt:53`) issues `GET /character/{a,b,c}` and unconditionally decodes `List<CharacterKtorResponse>`. The rickandmortyapi returns an **array** for two-or-more ids but a **bare object** for exactly one id, so the single-id case throws:

```
io.ktor.serialization.JsonConvertException: Illegal input: Field 'id' is required for type with
serial name 'pl.mankevich.remotektorfit.remote.dto.CharacterKtorResponse', but it was missing at path: $
```

`fetchMultipleEpisodes` (line 56) has the identical shape and the same latent defect. Observed **once** at runtime on a detail screen during Plan 08 Task 6 (kmp stack, desktop); not reliably reproduced, because a detail screen only hits it when the related entity list has exactly one id — episode detail "Pilot" (many characters) and the character-detail screens all loaded fine.

**The legacy Retrofit stack is not immune — it has the identical bug.** `RnmApi.fetchMultipleCharacters`/`fetchMultipleEpisodes` (`sources/base/remote_retrofit/.../retrofit/RnmApi.kt:44` and `:47`) declare the same `List<CharacterRetrofitResponse>`/`List<EpisodeRetrofitResponse>` return type as the Ktor side. The configured converter is `GsonConverterFactory` (wired in `RetrofitModule.kt:29`), which throws `Expected BEGIN_ARRAY but was BEGIN_OBJECT` when Gson tries to parse a bare-object single-id response into a `List<...>` — the same failure mode as the ktor `JsonConvertException` above, just from a different decoder. And the failure does surface at runtime rather than being swallowed: `CharacterRepositoryImpl.getCharactersByEpisodeId` (`sources/base/data/.../CharacterRepositoryImpl.kt:123-124`, commonMain, shared by both stacks) wraps the call in `try/catch (e: Exception)` and only suppresses connectivity errors (`if (!isNoConnectionError(e)) throw e`) — a decode exception is not a connectivity error, so it rethrows. An earlier version of this entry called the Retrofit path "plausible but unverified" immune and framed this as kmp-only; that was wrong. It affects the shipping default (legacy Dagger + Retrofit) stack exactly as much as the kmp stack.

**Why unresolved:** found late in Plan 08 and squarely outside the composeApp scope (the affected code lives in `remote_ktorfit`/`remote_retrofit`/`data`, none of which Plan 08 touched). **To fix:** in `CharacterApiImpl`/`EpisodeApiImpl` (or `RnmApiImpl`) on **both** the `remote_ktorfit` and `remote_retrofit` modules, branch on `ids.size == 1` and delegate to `fetchSingleCharacter`/`fetchSingleEpisode`, wrapping the result in `listOf(...)` — or decode to a raw JSON value first and branch on array-vs-object shape (`JsonElement` for kotlinx.serialization; a custom `TypeAdapter`/`JsonElement` handling for Gson). Either way add a decoding test covering both response shapes on each stack's converter. Related: [007](decisions/007-kmp-migration.md).
