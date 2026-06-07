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

`navigation = "2.9.0-rc01"` in `libs.versions.toml`; there was even a temporary downgrade to `2.9.0-alpha04` to dodge a regression (`8220f4c`).
**Why unresolved:** the type-safe non-reified navigation APIs the app relies on were only available in pre-release builds. **To fix:** move to the stable `2.9.x` once released and re-test deep links + nested NavHosts. Related: [005](decisions/005-navigation.md).

### 6. Occasional lazy-grid animation glitches

Item animations in the list grids sometimes jump or break, even in release builds (`3d88461`). Suspected causes: Room's PagingSource losing the visible item (#3 above), the `@Unstable` state (#2 above), and animation-API bugs themselves.
**Why unresolved:** entangled with #2 and #3; not worth chasing until those settle. Related: [004](decisions/004-offline-paging.md), [006](decisions/006-ui-design-system.md).
