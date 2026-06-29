# KMP Migration — Plan 07c-list: the three list features → `commonMain` (paging-compose KMP)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

> **Shipped-version note (post-execution):** the body below targets `androidx.paging` **3.4.0-alpha03** (the only KMP-publishing release when this plan was written). It actually shipped on stable **3.4.2** — stable 3.4.x landed before execution, so it was used in place of the alpha (commit `4a0866d`; namespace and mechanics unchanged). Read every `3.4.0-alpha03` below as `3.4.2`.

**Goal:** Finish Plan 07c by moving the three *list* features (`characters_list`, `episodes_list`, `locations_list`) from legacy Android `src/main/java` to KMP `commonMain` — the half deferred from 07c because Google's `androidx.paging:paging-compose:3.3.6` publishes no non-Android KMP artifacts — by bumping `androidx.paging` to the first KMP-publishing release, then relocating the features and switching their last Android-only API (the `coreui.R` string) to the Compose-resources accessor the detail features already use.

**Architecture:** Direct continuation of [Plan 07c](2026-06-27-plan-07c-feature-de-annotation.md). 07c migrated `:dependencies` + the three *detail* features and de-annotated all six feature ViewModels/`*EntryImpl`s; the three list features were left de-annotated but legacy-located (`src/main/java`) because they use **Paging Compose** (`collectAsLazyPagingItems`, `LazyPagingItems`, `itemKey`) and `androidx.paging:paging-compose:3.3.6` has no `commonMain`/iOS/desktop variants. Google added full KMP targets to `paging-compose` in **3.4.0-alpha03** (JVM Android+Desktop, Native incl. iOS, Web), keeping the `androidx.paging.*` namespace — so the resolution is a single catalog version bump, **not** the archived Cash App fork (`app.cash.paging`, frozen at androidx 3.3.0-alpha02). The `paging-common` bump also touches `:data` (which already runs `paging-common:3.3.6` in `commonMain`), so `:data` regression is the gated risk. After the move, the list screens switch `stringResource(id = R.string.offline_mode_warning)` (Android `pl.mankevich.coreui.R`) to the Compose-resources `Res.string.offline_mode_warning` that `core_ui` already generates and the detail screens already consume (set up in 07c), which finally retires the transitional duplicate Android string in `core_ui/androidMain`.

**Tech Stack:** Gradle 8.12, Kotlin 2.2.20 (multiplatform), AGP 8.8.2, JVM toolchain 21, Compose Multiplatform 1.11.1, `org.jetbrains.androidx.lifecycle` 2.9.6, `org.jetbrains.androidx.navigation` 2.9.2, **`androidx.paging` 3.4.0-alpha03** (`paging-common` + `paging-compose`, the first KMP-publishing release). Dagger 2.53.1 in `di_dagger` only. Legacy build (`:app:assembleDebug`) is the primary gate.

## Global Constraints

- **Legacy app stays green at every commit.** `./gradlew.bat :app:assembleDebug` is the primary gate.
- **Metadata compile is required for every migrated feature.** `./gradlew.bat :<feature>:compileCommonMainKotlinMetadata` proves the moved code (incl. Paging Compose) references no Android/JVM-only symbol.
- **`commonMain` is free of Android, `java.lang.Class`, and DI frameworks.** No `dagger.*`/`javax.inject.*`/`dagger.assisted.*`/`android.*` anywhere in `sources/feature/{characters_list,episodes_list,locations_list}/**` after this plan.
- **Package names (FQNs) are unchanged for relocated files.** Only the source set changes (the 06b rule); the move renames nothing. The only source edit is the `stringResource` import/call swap in the three `*Screen.kt`.
- **Keep the `androidx.paging.*` namespace.** Use Google's KMP `androidx.paging` (the catalog already aliases `paging-common`/`paging-compose` to `version.ref = "paging"`); do **not** introduce `app.cash.paging`.
- **No new navigation/DI/UI behaviour.** This plan only bumps a version + relocates + swaps one resource accessor. The de-annotation (07c Task 2) and the `di_dagger` bindings are unchanged.

---

## What changes (07c-list)

**Catalog (Task 1):**
- `gradle/libs.versions.toml` **[edit]**: `paging = "3.3.6"` → `paging = "3.4.0-alpha03"`.

**Each list feature `<f>` ∈ {characters_list, episodes_list, locations_list} (Task 2):**
- `build.gradle.kts` **[rewrite]**: `android-module-convention`+`compose-ui-convention` → `kmp-module-convention`+`kmp-compose-convention`; KMP lifecycle/paging deps.
- `<F>Screen.kt` **[edit]**: swap the `androidx.compose.ui.res.stringResource` + `pl.mankevich.coreui.R` import/call for the Compose-resources `Res.string.offline_mode_warning` accessor (mirroring the detail screens).
- `src/main/java/**` → `src/commonMain/kotlin/**`; delete `src/main/AndroidManifest.xml`.

**core_ui + docs (Task 3):**
- `sources/base/core_ui/src/androidMain/res/values/strings.xml` **[edit]**: remove the now-unused transitional `offline_mode_warning` entry + its marker comment.
- `docs/TECH-DEBT.md` **[edit]**: update #7 — all six features now in `commonMain`.

---

## File structure (Plan 07c-list)

- Edit: `gradle/libs.versions.toml`
- Per list feature `<f>`: Rewrite `sources/feature/<f>/build.gradle.kts`; Edit `sources/feature/<f>/src/main/java/pl/mankevich/<pkg>/presentation/<F>Screen.kt`; Move `sources/feature/<f>/src/main/java/**` → `src/commonMain/kotlin/**`; delete `src/main/AndroidManifest.xml`
  (packages: `characterslist`, `episodeslist`, `locationslist`)
- Edit: `sources/base/core_ui/src/androidMain/res/values/strings.xml`
- Edit: `docs/TECH-DEBT.md`

---

## Task 1: Bump `androidx.paging` to the first KMP-publishing release (3.4.0-alpha03)

`paging-compose:3.3.6` has no non-Android variants; `3.4.0-alpha03` is the first release shipping `commonMain`/Native/Web targets for both `paging-common` and `paging-compose`, on the `androidx.paging` group. The catalog already aliases both artifacts to `version.ref = "paging"`, so one version edit moves both. This bump also re-resolves `:data`'s `paging-common` (currently 3.3.6 in `commonMain`), so `:data` regression is the gate. No feature moves yet — this task only proves the bump is non-breaking.

**Files:**
- Modify: `gradle/libs.versions.toml`

- [ ] **Step 1: Bump the catalog version**

In `gradle/libs.versions.toml` `[versions]`, change:

```toml
paging = "3.3.6"
```

to:

```toml
paging = "3.4.0-alpha03"   # first androidx.paging release with KMP paging-compose (commonMain/iOS/desktop); see plan 07c-list
```

- [ ] **Step 2: Regression gate — `:data` (paging-common KMP) + legacy app**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :data:compileCommonMainKotlinMetadata
./gradlew.bat :app:assembleDebug
```

`:data:compileCommonMainKotlinMetadata` proves `paging-common:3.4.0-alpha03` still resolves and compiles `:data`'s `commonMain` (RemoteMediators, PagingSources, `Pager`, `PagingConfig`, `RemoteMediator`, `PagingState`, `LoadType`). `:app:assembleDebug` proves the Android paging variants still link for the still-legacy list features (which at this point still use `androidx.paging:paging-runtime`/`paging-compose` Android variants).

**RISK — STOP and report if either fails.** `3.4.0-alpha03` is an alpha and may (a) be ABI-incompatible with Kotlin 2.2.20, or (b) transitively pull a Compose version that conflicts with CMP 1.11.1 (the exact failure mode 07b hit with nav 2.9 → Compose 1.8). If `:data` metadata fails with an ABI/`@RequiresOptIn`/unresolved-symbol error, or `:app:assembleDebug` fails with a Compose-version/duplicate-class error, **STOP and report** with the exact error — the fix is to try a newer `3.4.0-alphaNN` (or the first `3.4.0` stable, if released) and re-gate, which is a version decision for the controller/human, not an improvised dependency edit. Do **not** fall back to `app.cash.paging`.

- [ ] **Step 3: Commit**

```bash
git add gradle/libs.versions.toml
git commit -m "build(paging): bump androidx.paging 3.3.6 -> 3.4.0-alpha03 (first KMP paging-compose); :data + app regression green"
```

---

## Task 2: Move the three list features into `commonMain`

A pure source-set + build relocation plus one resource-accessor swap per screen (the classes are already de-annotated from 07c Task 2). Each feature moves independently; the legacy app re-greens after the trio. The `*Screen.kt` edit is the only source change — everything else is `git mv`.

**Files:** per feature, the `build.gradle.kts` rewrite, the `<F>Screen.kt` `stringResource` swap, and the `src/main/java`→`commonMain` move.

**Interfaces:**
- Consumes: KMP `androidx.paging` 3.4.0-alpha03 (Task 1), the `commonMain` `*Entry` (07b), the `core_ui` Compose-resources `Res` (07c), KMP `:dependencies` (07c).
- Produces: three `shared-compose` list-feature modules; the transitional Android `offline_mode_warning` string becomes unused (removed in Task 3).

- [ ] **Step 1: Rewrite the three list `build.gradle.kts`**

Overwrite `sources/feature/characters_list/build.gradle.kts`:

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

`episodes_list/build.gradle.kts` is identical except its project deps: `api(project(":episodes_list_api"))`, `implementation(project(":episode_detail_api"))`, `implementation(project(":dependencies"))`. `locations_list/build.gradle.kts`: `api(project(":locations_list_api"))`, `implementation(project(":location_detail_api"))`, `implementation(project(":dependencies"))`. (`paging-runtime` — the Android RecyclerView adapter — is dropped; the screens use only `paging-compose` + `paging-common`. `:core`/`:domain_api`/`:model` arrive transitively via `:dependencies`' `api(...)`. This matches the detail-feature build files from 07c, minus coil and plus paging.)

- [ ] **Step 2: Swap the `stringResource` accessor in the three `*Screen.kt`**

In each list screen, the offline-mode warning currently uses the Android resource path. Replace it with the Compose-resources accessor that `core_ui` generates (`pl.mankevich.coreui.resources`) and the **detail screens already use** — open `sources/feature/character_detail/src/commonMain/kotlin/pl/mankevich/characterdetail/presentation/CharacterDetailScreen.kt` and copy its exact `Res`/`stringResource` import lines and call form.

In `sources/feature/characters_list/src/main/java/pl/mankevich/characterslist/presentation/CharactersListScreen.kt`:
- Remove `import androidx.compose.ui.res.stringResource` and `import pl.mankevich.coreui.R`.
- Add the Compose-resources imports exactly as `CharacterDetailScreen.kt` has them (`import org.jetbrains.compose.resources.stringResource` plus the generated `Res` / `offline_mode_warning` accessor imports from `pl.mankevich.coreui.resources`).
- Change the call `stringResource(id = R.string.offline_mode_warning)` → `stringResource(Res.string.offline_mode_warning)`.

Apply the identical three-part swap to `episodes_list/.../EpisodesListScreen.kt` and `locations_list/.../LocationsListScreen.kt`. Nothing else in these files changes.

- [ ] **Step 3: Move each list feature's sources**

PowerShell, shown for `characters_list`; repeat for `episodes_list`/`episodeslist` and `locations_list`/`locationslist`:

```powershell
$base = "sources/feature/characters_list/src"
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich" | Out-Null
git mv "$base/main/java/pl/mankevich/characterslist" "$base/commonMain/kotlin/pl/mankevich/characterslist"
if (Test-Path "$base/main/AndroidManifest.xml") { git rm "$base/main/AndroidManifest.xml" }
if (Test-Path "$base/main") { Remove-Item -Recurse -Force "$base/main" }
```

- [ ] **Step 4: Metadata + assemble gate**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :characters_list:compileCommonMainKotlinMetadata
./gradlew.bat :episodes_list:compileCommonMainKotlinMetadata
./gradlew.bat :locations_list:compileCommonMainKotlinMetadata
./gradlew.bat :app:assembleDebug
```

The three metadata compiles are the crux of this plan: they prove Paging Compose (`collectAsLazyPagingItems`, `LazyPagingItems`, `itemKey`) resolves for non-Android targets from `paging-compose:3.4.0-alpha03` in `commonMain`. If a metadata compile fails on `androidx.paging.compose.*` resolution, Task 1's version bump did not actually publish the target — STOP and report (re-check the resolved `paging-compose` variant; the Task-1 gate should have surfaced this, so a failure here means the version needs revisiting). If it fails on `Res.string.offline_mode_warning`, the Step-2 accessor import does not match what `CharacterDetailScreen.kt` uses — re-copy it verbatim.

- [ ] **Step 5: Commit**

```bash
git add -A
git commit -m "refactor(features): move the three list features (characters/episodes/locations) to commonMain (KMP); paging-compose 3.4 + CMP Res string"
```

---

## Task 3: Retire the transitional Android string and close out TECH-DEBT

With all six features on the Compose-resources `Res.string.offline_mode_warning`, nothing references `pl.mankevich.coreui.R.string.offline_mode_warning` anymore, so the duplicate Android string kept in `core_ui/androidMain` (07c) can be removed.

**Files:**
- Modify: `sources/base/core_ui/src/androidMain/res/values/strings.xml`
- Modify: `docs/TECH-DEBT.md`

- [ ] **Step 1: Confirm no remaining Android `R` reference to the string**

Run (expects **no** matches):

```
git grep -n "R.string.offline_mode_warning"
```

A match means a feature still uses the Android accessor — fix that screen (Task 2 Step 2) before deleting the string. (The CMP usages read `Res.string.offline_mode_warning` and will not match this pattern.)

- [ ] **Step 2: Remove the transitional string + its marker comment**

In `sources/base/core_ui/src/androidMain/res/values/strings.xml`, delete the `<!-- Kept for the legacy list features … -->` marker comment (added in 07c cleanup) and the `<string name="offline_mode_warning">…</string>` entry it annotates. Leave every other string in the file untouched. (The canonical copy lives in `core_ui/src/commonMain/composeResources/values/strings.xml`.)

- [ ] **Step 3: Update TECH-DEBT #7**

In `docs/TECH-DEBT.md` item **### 7**, update the Plan-07c clause so it no longer says the list features are deferred. Change the fragment that reads:

`the six feature ViewModels/`*EntryImpl`s were de-annotated in Plan 07c (2026-06-29) and the three detail features moved to `commonMain` (the three list features stay legacy-located pending a multiplatform `paging-compose` resolution — follow-up plan), so Dagger now exists **only** in `di_dagger` + `remote_retrofit``

to:

`the six feature ViewModels/`*EntryImpl`s were de-annotated and all six features moved to `commonMain` across Plans 07c / 07c-list (2026-06-29; the list features needed `androidx.paging` 3.4.0-alpha03 for KMP `paging-compose`), so Dagger now exists **only** in `di_dagger` + `remote_retrofit``

- [ ] **Step 4: Final gate**

Run, expecting BUILD SUCCESSFUL:

```
./gradlew.bat :core_ui:compileCommonMainKotlinMetadata
./gradlew.bat :app:assembleDebug
```

- [ ] **Step 5: Commit**

```bash
git add -A
git commit -m "refactor(core_ui): drop the transitional Android offline_mode_warning string; docs(tech-debt): all six features now in commonMain (07c-list)"
```

---

## Self-review notes (for the executor)

- **Spec coverage:** the deferred 07c list-feature rows (move `*Screen`/`*Contract`/`*Transforms`/`*ViewModel`/`*EntryImpl` to `commonMain`; KMP build files; drop `paging-runtime`) are covered by Task 2; the paging-compose KMP blocker that caused the deferral is resolved by Task 1; the transitional `core_ui` string duplicate (07c review M1) is retired by Task 3.
- **Green at every commit:** Task 1 ends on `:data` metadata + `:app:assembleDebug`; Task 2 adds three per-feature `compileCommonMainKotlinMetadata` before assemble; Task 3 ends on `core_ui` metadata + assemble.
- **The one external risk is isolated and gated twice:** `androidx.paging:paging-compose:3.4.0-alpha03` as a KMP dependency is proven first by Task 1 (`:data` paging-common + app) and then by Task 2 (the list features' `paging-compose` metadata compile), each with an explicit STOP-and-report; the sanctioned remedy on failure is a newer `3.4.0-alphaNN`/stable, never the archived `app.cash.paging` fork.
- **Namespace unchanged:** keeping Google's `androidx.paging` means zero import changes in the moved paging code; only the `stringResource` accessor changes, and it is copied verbatim from the already-migrated detail screens (no invented API).
- **No placeholders:** the catalog edit, all three build files (one full + two exact substitutions), the three-part screen swap (anchored to an in-repo reference file), the `git mv` commands, and the two doc edits are all given explicitly.
