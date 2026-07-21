# Tech Debt / Known Issues

Suboptimal choices that are **known and intentional (for now)**, with the reason they're unresolved. The point: don't "fix" these blindly — read the reason first. Each links to the decision it relates to.

---

### 1. Release build has `isMinifyEnabled = false`

`build-logic/.../application-convention.gradle.kts` ships release with minification **off** (`// TODO true`) and uses the debug signing config (`fe2405d`).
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

### 9. Android now opens the existing `rnm_database` file with the bundled SQLite driver

Plan 05 switched the Android build from Room's framework SQLite driver to `BundledSQLiteDriver` (same driver used on desktop/iOS). The on-disk DB schema is identical (v3), and `fallbackToDestructiveMigration` guards against version drift, so the risk is low — but non-zero: if the bundled driver's newer SQLite processes the existing v3 WAL/file differently it could silently wipe cached data on upgrade-install.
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

**Watch (non-blocking):** CMP 1.11.1 emits KLIB `unique_name` duplicate warnings (androidx vs org.jetbrains.androidx lifecycle/savedstate) — warnings only, build green; verify no runtime issue during QA.
