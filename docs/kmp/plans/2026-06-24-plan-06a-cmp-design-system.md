# KMP Migration — Plan 06a: design_system → Compose Multiplatform

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Convert `design_system` to Kotlin Multiplatform + Compose Multiplatform (CMP): move every composable, theme, and util into `commonMain`; move the Inter fonts and the ~30 `ic_*` vector drawables into `commonMain/composeResources/`; rewrite the five resource/platform-API seams (fonts, icons, `LikeButton`, `keyboardAsState`/`isLandscape`, previews) onto CMP APIs; and swap the adaptive-navigation-suite dependency to its CMP variant — all while the legacy Android app (and the still-legacy `core_ui`/feature modules that consume it) keep assembling.

**Architecture:** This is the first of three CMP UI sub-plans (06a design_system → 06b core_ui → 06c the six `*_api` entries), split out of the original "Plan 06 — CMP UI" because the combined scope (~60 source files + ~35 resources) is far larger than any prior plan. `design_system` is the leaf of the UI dependency graph (nothing in the repo's UI depends on anything but it), so it migrates first and unblocks 06b. Per [ADR 007 §5](../../decisions/007-kmp-migration.md), resources move to `composeResources/` (CMP renders Android vector XML directly — no SVG re-authoring) and the public API surface that downstream legacy modules rely on (`RnmIcons.*` → `ImageVector`, `RnmTheme`, the `@ThemePreviews` meta-annotation) keeps the **same signatures**, so `core_ui` and the features compile unchanged on the Android variant. No DI is involved (`design_system` has no Dagger), so unlike Plans 04/05 there is no `androidMain` shim here.

**Tech Stack:** Gradle 8.12, Kotlin 2.1.10 (multiplatform), AGP 8.8.2, JVM toolchain 21, **Compose Multiplatform 1.7.3** (`org.jetbrains.compose`), the Kotlin Compose compiler plugin 2.1.10 (`org.jetbrains.kotlin.plugin.compose`), CMP resources (`compose.components.resources` → generated `Res`), `org.jetbrains.compose.material3:material3-adaptive-navigation-suite` 1.7.3, KSP not involved. No `-Pstack` switch — `design_system` is shared by both stacks. The legacy build (`./gradlew.bat :app:assembleDebug`) must stay green throughout.

## Global Constraints

- **Legacy app stays green at every commit.** `./gradlew.bat :app:assembleDebug` is the primary regression gate after the migration. No `-Pstack` is used in this plan.
- **The metadata compile is a required gate (carried from Plan 05's lesson).** Every task that compiles `design_system` must run `./gradlew.bat :design_system:compileCommonMainKotlinMetadata` **in addition to** the desktop + Android leaf compiles. The JVM-leaf compiles (desktop, Android) resolve jvm-only symbols and pass even when `commonMain` references an API that does not exist in the common source set; only the metadata compile (and iOS, which builds on CI/macOS) catches that. See `docs/kmp/per-module-checklist.md` and [TECH-DEBT.md] note on the Plan 05 `Dispatchers.IO`-in-common miss.
- **`commonMain` is framework-free of Android.** No `android.*`, no `androidx.core.view.*`, no `androidx.compose.ui.res.*` (the Android resource APIs), no `androidx.compose.ui.platform.LocalConfiguration`. Use CMP equivalents only.
- **Public API signatures are preserved for downstream legacy consumers.** `RnmIcons.<Name>` stays an `@Composable`-getter returning `ImageVector`; `RnmTheme(darkTheme, content)` keeps its signature; `@ThemePreviews` stays a meta-annotation usable on `@Composable` preview functions; `LikeButton`'s public parameter list is unchanged. `core_ui` and the six feature modules are **not** modified in this plan and must compile against the migrated module without edits.
- **Resources move, they are not re-authored.** The 30 `ic_*.xml` vector drawables and the 5 `inter_*.ttf` fonts move byte-for-byte; only their directory and the code that references them change. The unused Android font-family XML (`res/font/inter.xml`) is deleted (nothing references `R.font.inter`; `InterFontFamily` builds from the individual `inter_*` faces).
- **Package names are unchanged.** Files keep `pl.mankevich.designsystem.*`; only the source set (`main` → `commonMain`) and the seam-file internals change. The generated CMP resource accessor lives at `pl.mankevich.designsystem.resources.Res` (set explicitly so the import is deterministic).

---

## Plan series (Plan 06 is split into 06a / 06b / 06c)

| # | Plan | Delivers |
|---|---|---|
| 01 | Build foundation + `model` ✅ | KMP convention plugin; `model` multiplatform |
| 02 | Non-UI api layer ✅ | `domain_api`/`data_api`/`database_api`/`remote_api` → KMP; first `expect/actual` seam |
| 03 | `-Pstack` + `remote_ktorfit` ✅ | Stack switch; new plain-Ktor module (kmp stack only) |
| 04 | DI-agnostic impls + seams ✅ | `core`/`data`/`domain` → KMP, strip DI annotations; Dagger relocated to `androidMain` |
| 05 | Room → Room-KMP ✅ | `database_room` → KMP, `@ConstructedBy` + `BundledSQLiteDriver`, Dagger in `androidMain` |
| **06a** | **CMP `design_system`** (this doc) | `design_system` → KMP/CMP: composeResources, theme/fonts/icons, adaptive-nav-suite CMP variant, desktop UI smoke test |
| 06b | CMP `core_ui` | MVI + navigation scaffolding → `commonMain`; Dagger (`DaggerViewModelFactory`, `ViewModelFactoryModule`, multibinding keys) relocated to `androidMain` shim; icon resolvers; `android.util.Log` seam |
| 06c | CMP feature `*_api` | The six nav-entry interface modules (`characters_list_api` … `location_detail_api`) → KMP |
| 07 | DI wiring modules | `di_kotlininject` graph + relocate Dagger into `di_dagger` (deletes the 04/05/06b `androidMain` shims) |
| 08 | `composeApp` + Desktop/Android entry | shared `App()`, `-Pstack` wired into the app |
| 09 | iOS entry + Xcode project | CI/macOS only |
| 10 | Hardening | R8, CI matrix, deep links, material3-adaptive iOS re-QA |

---

## Why this is safe for the still-legacy downstream modules

`core_ui` (`api(project(":design_system"))`) and the six features are **not** migrated until 06b/06c, yet they depend on `design_system`. They keep compiling because:

- They reference **only** `RnmIcons.<Name>` (the `@Composable` `ImageVector` getters), never `RnmIconsRes` (verified: `RnmIconsRes` is referenced solely inside `design_system/icons/RnmIcons.kt`). Changing `RnmIconsRes` from `Int` to `DrawableResource` is invisible to them.
- `InterFontFamily` and `RnmTypography` are referenced **only** inside `design_system`'s own `theme/` package (verified), so making them `@Composable` is fully contained.
- A CMP module's Android variant **is** ordinary `androidx.compose` on Android (same Compose compiler, Kotlin 2.1.10), so a legacy `compose-ui-convention` module can call the migrated module's `@Composable` functions across the boundary. The `./gradlew.bat :app:assembleDebug` gate (which pulls `core_ui` + all features) confirms this at the end of Task 2.

---

## File structure (Plan 06a)

**Build wiring:**
- Modify: `gradle/libs.versions.toml` — add `composeMultiplatform` version, the `org.jetbrains.compose` plugin + gradle-plugin classpath entry, and the CMP `material3-adaptive-navigation-suite` library.
- Modify: `build-logic/build.gradle.kts` — add the CMP gradle-plugin to the convention classpath.
- Create: `build-logic/src/main/java/scripts/kmp-compose-convention.gradle.kts` — applies `org.jetbrains.compose` + the Compose compiler, puts CMP runtime/foundation/material3/resources/uiToolingPreview on `commonMain`.

**`design_system` (→ KMP/CMP):**
- Modify: `sources/base/design_system/build.gradle.kts`
- Move: `src/main/java/pl/mankevich/designsystem/` → `src/commonMain/kotlin/pl/mankevich/designsystem/`
- Move: `src/main/res/drawable/ic_*.xml` (30) → `src/commonMain/composeResources/drawable/`
- Move: `src/main/res/font/inter_*.ttf` (5) → `src/commonMain/composeResources/font/`
- Delete: `src/main/res/font/inter.xml`, `src/main/AndroidManifest.xml`
- Rewrite (commonMain): `theme/InterFontFamily.kt`, `theme/Type.kt`, `theme/Theme.kt`, `icons/RnmIcons.kt`, `component/LikeButton.kt`, `utils/Composable.kt`, `utils/PlaceholderKtx.kt`
- Unchanged (ride along): all other `component/*`, `theme/Color.kt`, `theme/Dimens.kt`, all `utils/*` except the two above, `component/Navigation.kt` (only its dependency coordinate changes, not its code).

**Tests:**
- Create: `sources/base/design_system/src/desktopTest/kotlin/pl/mankevich/designsystem/DesignSystemResourcesTest.kt`

---

## Task 1: Add the CMP build foundation (`kmp-compose-convention` + catalog + classpath)

A precompiled convention that applies the `org.jetbrains.compose` plugin and the Kotlin Compose compiler, and puts the CMP runtime/foundation/material3/resources/preview artifacts on `commonMain`. This is the shared base every `shared-compose` module (06a, 06b, 06c) will apply on top of `kmp-module-convention`. It deliberately does **not** add `lifecycle`/`navigation` multiplatform deps — those are `core_ui`-only and land in 06b.

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `build-logic/build.gradle.kts`
- Create: `build-logic/src/main/java/scripts/kmp-compose-convention.gradle.kts`

**Interfaces:**
- Produces: plugin id `scripts.kmp-compose-convention`; catalog accessors `libs.plugins.compose.multiplatform`, `libs.composeMultiplatform.gradlePlugin`, `libs.compose.material3.adaptive.navigationSuite`.

- [ ] **Step 1: Add the catalog entries**

In `gradle/libs.versions.toml`, under `[versions]` add (next to the `kotlin = "2.1.10"` line):

```toml
composeMultiplatform = "1.7.3"     # org.jetbrains.compose — must track the Kotlin/Compose-compiler matrix
```

Under `[libraries]` add (next to the `androidx-compose-*` entries):

```toml
# Compose Multiplatform — adaptive navigation suite (CMP variant of androidx material3-adaptive-navigation-suite).
# Versioned in lockstep with the org.jetbrains.compose plugin. design_system imports only the
# `androidx.compose.material3.adaptive.navigationsuite.*` package, which this artifact supplies; the
# adaptive *core* (org.jetbrains.compose.material3.adaptive:adaptive) is dropped — nothing imports it
# directly and it arrives transitively if the suite needs it.
compose-material3-adaptive-navigationSuite = { group = "org.jetbrains.compose.material3", name = "material3-adaptive-navigation-suite", version.ref = "composeMultiplatform" }
```

Under `[libraries]` also add the build-logic classpath entry (next to the other `*-gradlePlugin` entries):

```toml
composeMultiplatform-gradlePlugin = { module = "org.jetbrains.compose:compose-gradle-plugin", version.ref = "composeMultiplatform" }
```

Under `[plugins]` add:

```toml
compose-multiplatform = { id = "org.jetbrains.compose", version.ref = "composeMultiplatform" }
```

- [ ] **Step 2: Add the CMP gradle-plugin to the convention classpath**

In `build-logic/build.gradle.kts`, add one line inside the existing `dependencies { }` block (after `implementation(libs.compose.gradlePlugin)`):

```kotlin
    implementation(libs.composeMultiplatform.gradlePlugin)
```

(`libs.compose.gradlePlugin` is the Compose *compiler* plugin and stays; `libs.composeMultiplatform.gradlePlugin` is the new `org.jetbrains.compose` plugin.)

- [ ] **Step 3: Create the convention plugin**

Create `build-logic/src/main/java/scripts/kmp-compose-convention.gradle.kts`:

```kotlin
package scripts

import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

// Compose Multiplatform base for a `shared-compose` module. Applies the Compose compiler + the
// org.jetbrains.compose plugin and puts the CMP UI artifacts on commonMain. Applied ON TOP OF
// kmp-module-convention (which declares the targets). Does NOT add lifecycle/navigation — those are
// core_ui-only (Plan 06b). The typed `compose { }` accessor is not generated for precompiled script
// plugins, so we resolve the ComposeExtension explicitly.
plugins {
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

val compose = extensions.getByType<ComposeExtension>().dependencies

configure<KotlinMultiplatformExtension> {
    sourceSets.apply {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.components.resources)        // generates the `Res` accessor
            implementation(compose.components.uiToolingPreview)  // CMP @Preview
        }
    }
}
```

- [ ] **Step 4: Verify `build-logic` compiles the new plugin**

Run: `./gradlew.bat help -q`
Expected: BUILD SUCCESSFUL. (`help` forces the included `build-logic` build to compile; a bad import, a missing catalog accessor, or an unresolved gradle-plugin classpath dep fails here.) If the `org.jetbrains.compose` gradle plugin cannot be resolved, confirm Step 1's `composeMultiplatform-gradlePlugin` module coordinate and that `mavenCentral()`/`google()` are in the `build-logic` repositories (they are) — STOP and report otherwise.

- [ ] **Step 5: Commit**

```bash
git add build-logic/src/main/java/scripts/kmp-compose-convention.gradle.kts build-logic/build.gradle.kts gradle/libs.versions.toml
git commit -m "build: add kmp-compose-convention (Compose Multiplatform base for shared-compose modules)"
```

---

## Task 2: Migrate `design_system` to KMP/CMP

Swap the build file to the KMP conventions, move the whole package to `commonMain`, move the resources to `composeResources/`, then rewrite the five seam files onto CMP APIs. Ends with the full compile-gate set (metadata + desktop + Android + legacy app).

**Files:**
- Modify: `sources/base/design_system/build.gradle.kts`
- Move: `src/main/java/pl/mankevich/designsystem/` → `src/commonMain/kotlin/pl/mankevich/designsystem/`; resources as listed in File structure
- Delete: `src/main/res/font/inter.xml`, `src/main/AndroidManifest.xml`
- Rewrite: `theme/InterFontFamily.kt`, `theme/Type.kt`, `theme/Theme.kt`, `icons/RnmIcons.kt`, `component/LikeButton.kt`, `utils/Composable.kt`, `utils/PlaceholderKtx.kt`

**Interfaces:**
- Consumes: CMP resources (`pl.mankevich.designsystem.resources.Res`, `Res.font.inter_*`, `Res.drawable.ic_*`), `org.jetbrains.compose.resources.{Font, vectorResource}`.
- Produces (unchanged public surface): `object RnmIcons` (`@Composable` `ImageVector` getters), `@Composable fun RnmTheme(darkTheme, content)`, `annotation class ThemePreviews`, `@Composable fun LikeButton(...)`. Internal: `@Composable fun rememberInterFontFamily(): FontFamily`, `@Composable internal fun rnmTypography(): Typography`, `object RnmIconsRes` (now `DrawableResource` fields).

- [ ] **Step 1: Replace the build file**

Overwrite `sources/base/design_system/build.gradle.kts`:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-compose-convention")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.material3.adaptive.navigationSuite)
        }
        desktopTest.dependencies {
            implementation(compose.uiTest)
            implementation(compose.desktop.currentOs)
            implementation(kotlin("test"))
        }
    }
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.animation.ExperimentalSharedTransitionApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
        )
    }
}

// Deterministic package for the generated resource accessor, so commonMain imports `Res` by a fixed path.
compose.resources {
    publicResClass = true
    packageOfResClass = "pl.mankevich.designsystem.resources"
    generateResClass = always
}
```

(The legacy `androidx.compose.material3.adaptive:adaptive` core dependency is dropped — see the catalog comment. `compose.runtime/foundation/material3/resources/uiToolingPreview` now come from `kmp-compose-convention`; `kotlinx-coroutines-core` from `kmp-module-convention`.)

- [ ] **Step 2: Move the package and resources into `commonMain`**

Run (PowerShell, from repo root):

```powershell
$base = "sources/base/design_system/src"
New-Item -ItemType Directory -Force "$base/commonMain/kotlin/pl/mankevich" | Out-Null
git mv "$base/main/java/pl/mankevich/designsystem" "$base/commonMain/kotlin/pl/mankevich/designsystem"

# Compose resources: drawables + fonts
New-Item -ItemType Directory -Force "$base/commonMain/composeResources/drawable" | Out-Null
New-Item -ItemType Directory -Force "$base/commonMain/composeResources/font" | Out-Null
Get-ChildItem "$base/main/res/drawable/ic_*.xml" | ForEach-Object { git mv $_.FullName "$base/commonMain/composeResources/drawable/$($_.Name)" }
Get-ChildItem "$base/main/res/font/inter_*.ttf" | ForEach-Object { git mv $_.FullName "$base/commonMain/composeResources/font/$($_.Name)" }

# Drop the unused Android font-family XML and the manifest
git rm "$base/main/res/font/inter.xml"
git rm "$base/main/AndroidManifest.xml"
Remove-Item -Recurse -Force "$base/main"
```

Confirm `$base/commonMain/kotlin/pl/mankevich/designsystem` holds `component/`, `icons/`, `theme/`, `utils/`; `$base/commonMain/composeResources/drawable` holds 30 `ic_*.xml`; `$base/commonMain/composeResources/font` holds 5 `inter_*.ttf`; nothing remains under `$base/main`.

- [ ] **Step 3: Verify the adaptive-navigation-suite resolves on CMP common (de-risk the highest-risk dependency first)**

Before rewriting the seam files, confirm the single riskiest dependency compiles in `commonMain`. Run:

```
./gradlew.bat :design_system:compileCommonMainKotlinMetadata
```

This will currently **fail on the seam files** (still on Android `R`/resource APIs) — that is expected. What you are checking here is that the failures are *only* the seam files listed in Steps 4–9 and **not** an unresolved `androidx.compose.material3.adaptive.navigationsuite.*` import in `component/Navigation.kt`. If `Navigation.kt` reports unresolved `NavigationSuiteScaffold`/`NavigationSuiteScope`/`NavigationSuiteType`/`NavigationSuiteDefaults`/`NavigationSuiteItemColors`, the CMP artifact is missing for this CMP version — **STOP** and apply the fallback below before continuing; do not work around it silently.

> **Adaptive-navigation-suite fallback (only if Step 3 shows the suite unresolved on common):** the JetBrains `material3-adaptive-navigation-suite` is the ADR's flagged highest-risk dependency. If it is unavailable for the pinned CMP `1.7.3`, do **not** drop the feature. Instead confine `RnmNavigationSuiteScaffold` to the Android target with an `expect`/`actual`: declare `@Composable expect fun RnmNavigationSuiteScaffold(...)` in `commonMain/component/Navigation.kt` (signature unchanged) and put the current body in a new `androidMain/.../component/Navigation.android.kt` `actual`, with a minimal `Row`/`NavigationBar`-based `actual` in `desktopMain`/`iosMain`. Record the decision inline and in `docs/TECH-DEBT.md`, and re-confirm the CMP suite during Plan 10's iOS re-QA. (Search confirmed the coordinate `org.jetbrains.compose.material3:material3-adaptive-navigation-suite` exists and that material3-adaptive modules are available in CMP common since 1.7.0, so the happy path is expected.)

- [ ] **Step 4: Rewrite `theme/InterFontFamily.kt` onto CMP fonts**

CMP's `Font(resource, weight, style)` is `@Composable`, so the family can no longer be a top-level `val`. Overwrite `theme/InterFontFamily.kt`:

```kotlin
package pl.mankevich.designsystem.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import org.jetbrains.compose.resources.Font
import pl.mankevich.designsystem.resources.Res
import pl.mankevich.designsystem.resources.inter_bold
import pl.mankevich.designsystem.resources.inter_italic
import pl.mankevich.designsystem.resources.inter_light
import pl.mankevich.designsystem.resources.inter_medium
import pl.mankevich.designsystem.resources.inter_regular

@Composable
fun rememberInterFontFamily(): FontFamily = FontFamily(
    Font(Res.font.inter_regular, FontWeight.Normal),
    Font(Res.font.inter_light, FontWeight.Light),
    Font(Res.font.inter_medium, FontWeight.Medium),
    Font(Res.font.inter_bold, FontWeight.Bold),
    Font(Res.font.inter_italic, FontWeight.Normal, FontStyle.Italic),
)
```

- [ ] **Step 5: Rewrite `theme/Type.kt` — make `RnmTypography` a `@Composable` function**

`RnmTypography` consumed the top-level `InterFontFamily` val, which no longer exists. Convert it to a `@Composable internal fun rnmTypography()` that resolves the family once and uses it for every text style. Apply this **mechanical** edit and keep all `TextStyle(...)` bodies byte-for-byte:

1. Add `import androidx.compose.runtime.Composable`.
2. Replace the declaration line
   ```kotlin
   internal val RnmTypography = Typography(
   ```
   with
   ```kotlin
   @Composable
   internal fun rnmTypography(): Typography {
       val interFontFamily = rememberInterFontFamily()
       return Typography(
   ```
3. At the end of the file, the existing closing `)` of `Typography(...)` becomes the close of the `return`; add a closing `}` for the function on the next line. (i.e. the file now ends with `    )\n}`.)
4. Replace every occurrence of `fontFamily = InterFontFamily,` with `fontFamily = interFontFamily,` (15 occurrences — one per `TextStyle`). Use a replace-all within this file.

There are no other references to `InterFontFamily` anywhere (verified), so no further call sites change.

- [ ] **Step 6: Rewrite `theme/Theme.kt` — typography call + CMP previews**

Three edits to `theme/Theme.kt`:

1. Remove `import android.content.res.Configuration` and `import androidx.compose.ui.tooling.preview.Preview`; add `import org.jetbrains.compose.ui.tooling.preview.Preview`.
2. In `RnmTheme`, change `typography = RnmTypography,` to `typography = rnmTypography(),`.
3. Replace the four Android `@Preview(...)` annotations on `annotation class ThemePreviews` (which used `uiMode = Configuration.UI_MODE_NIGHT_*`, `device = …`, `showBackground`, `backgroundColor` — none of which exist on CMP's parameterless `@Preview`) with a single CMP `@Preview`:

```kotlin
@Preview
annotation class ThemePreviews
```

Leave `isSystemInDarkTheme()` (CMP-common in `androidx.compose.foundation`), `LocalInspectionMode`, `SharedTransitionLayout`, `AnimatedVisibility`, and the `DarkColorScheme`/`LightColorScheme` vals exactly as they are. (`@ThemePreviews` keeps working on every existing preview function in `design_system` and downstream; CMP `@Preview` is recognised by the IDE preview renderer and compiles in `commonMain`.)

- [ ] **Step 7: Rewrite `icons/RnmIcons.kt` onto CMP drawables**

Two edits:

1. Swap the imports: remove `import androidx.compose.ui.res.vectorResource` and `import pl.mankevich.designsystem.R`; add `import org.jetbrains.compose.resources.vectorResource` and `import pl.mankevich.designsystem.resources.*` (pulls in `Res` plus every `ic_*` drawable accessor).
2. In `object RnmIcons`, change every getter body from `ImageVector.vectorResource(RnmIconsRes.<Name>)` to `vectorResource(RnmIconsRes.<Name>)` (CMP's `vectorResource(DrawableResource): ImageVector` is a top-level `@Composable`, not an `ImageVector` extension). Replace-all `ImageVector.vectorResource(` → `vectorResource(` within this file (29 occurrences).
3. In `object RnmIconsRes`, change every `val <Name> = R.drawable.ic_<name>` to `val <Name> = Res.drawable.ic_<name>` (the field type changes `Int` → `DrawableResource`; the names map 1:1, e.g. `Alien = Res.drawable.ic_alien`, `ArrowCircleUp = Res.drawable.ic_arrow_circle_up`, … `XCircle = Res.drawable.ic_x_circle`). Replace-all `R.drawable.` → `Res.drawable.` within this file (30 occurrences).

`RnmIcons.<Name>` still returns `ImageVector`; `RnmIconsRes` is referenced nowhere outside this file (verified), so downstream is unaffected.

- [ ] **Step 8: Rewrite `component/LikeButton.kt` default icons onto CMP drawables**

Edits:

1. Remove `import androidx.compose.ui.res.vectorResource` and `import pl.mankevich.designsystem.R`; add `import org.jetbrains.compose.resources.vectorResource`, `import pl.mankevich.designsystem.resources.Res`, `import pl.mankevich.designsystem.resources.ic_heart_filled`, `import pl.mankevich.designsystem.resources.ic_heart_outlined`.
2. Change the two default parameter values:
   ```kotlin
       iconLiked: ImageVector = ImageVector.vectorResource(R.drawable.ic_heart_filled),
       iconNotLiked: ImageVector = ImageVector.vectorResource(R.drawable.ic_heart_outlined),
   ```
   to
   ```kotlin
       iconLiked: ImageVector = vectorResource(Res.drawable.ic_heart_filled),
       iconNotLiked: ImageVector = vectorResource(Res.drawable.ic_heart_outlined),
   ```

(`LikeButton` is `@Composable`, so a `@Composable` default expression is valid. Public signature unchanged.)

- [ ] **Step 9: Rewrite `utils/Composable.kt` platform seams (`keyboardAsState`, `isLandscape`) + `utils/PlaceholderKtx.kt`**

In `utils/Composable.kt`:

1. Remove imports: `android.content.res.Configuration`, `android.view.ViewTreeObserver`, `androidx.compose.ui.platform.LocalConfiguration`, `androidx.compose.ui.platform.LocalView`, `androidx.core.view.ViewCompat`, `androidx.core.view.WindowInsetsCompat`.
2. Add imports: `androidx.compose.foundation.layout.WindowInsets`, `androidx.compose.foundation.layout.ime`, `androidx.compose.runtime.rememberUpdatedState`, `androidx.compose.ui.platform.LocalDensity`, `androidx.compose.ui.platform.LocalWindowInfo`.
3. Replace the whole `keyboardAsState()` function (the `ViewTreeObserver`/`WindowInsetsCompat` version) with the CMP-common IME-insets version:

```kotlin
@Composable
fun keyboardAsState(): State<Boolean> {
    val density = LocalDensity.current
    val imeBottom = WindowInsets.ime.getBottom(density)
    return rememberUpdatedState(imeBottom > 0)
}
```

4. Replace `isLandscape()`:

```kotlin
@Composable
fun isLandscape(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    return size.width > size.height
}
```

Leave `rememberSaveableMutableStateListOf`, `snapshotStateListSaver`, and `ObserveGridStateToClearFocus` unchanged (all CMP-common). On desktop/iOS `WindowInsets.ime` reports 0 (no soft keyboard inset), which is the correct behaviour for those targets.

In `utils/PlaceholderKtx.kt`:

5. Remove `import android.annotation.SuppressLint` and delete the `@SuppressLint("UnnecessaryComposedModifier")` annotation line on `Modifier.placeholderConnecting`. (It only silenced an Android lint check; the function body is unchanged.)

- [ ] **Step 10: Compile gate — common metadata (REQUIRED), then desktop and Android leaves**

Run all three, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :design_system:compileCommonMainKotlinMetadata
./gradlew.bat :design_system:compileKotlinDesktop
./gradlew.bat :design_system:compileDebugKotlinAndroid
```

The **metadata** compile is the one that proves `commonMain` references no Android-only API (it is the gate the desktop/Android leaf compiles would *not* catch on their own — the Plan 05 lesson). If it fails on a `component/*` file not listed in this task (e.g. an Android-only Compose API in `SearchField`/`CollapseAppBarScaffold`), apply the same kind of CMP-API swap and note it; the seam audit found none, so none is expected. If the generated `Res`/`Res.drawable.*`/`Res.font.*` accessors are unresolved, confirm the `composeResources/` layout from Step 2 and the `compose.resources { }` block from Step 1, then re-run.

- [ ] **Step 11: Regression gate — legacy Android app + its legacy UI consumers still assemble**

Run: `./gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL; APK at `app/build/outputs/apk/debug/app-debug.apk`. This pulls the **still-legacy** `core_ui` and all six feature modules against the migrated `design_system`, proving the preserved public surface (`RnmIcons.*`, `RnmTheme`, `@ThemePreviews`, `LikeButton`) holds across the boundary. Allow a generous timeout (e.g. 600000 ms). If Gradle reports it cannot choose a variant of `:design_system` for an Android consumer, add `publishLibraryVariants("release", "debug")` inside `androidTarget { }` in `build-logic/src/main/java/scripts/kmp-module-convention.gradle.kts` and re-run (Plans 01–05 did not need this, so none is expected). If it fails for any other reason, STOP and report the full error.

- [ ] **Step 12: Commit**

```bash
git add sources/base/design_system gradle/libs.versions.toml
git commit -m "refactor(design_system): migrate to Compose Multiplatform — composeResources, CMP fonts/icons/theme, adaptive-nav-suite CMP variant"
```

---

## Task 3: Desktop Compose UI smoke test proving CMP resources load at runtime

The compile gates prove the `Res` accessors exist and the code type-checks; they do **not** prove the font/drawable files actually load and decode on a non-Android target (CMP resource packaging, the `ic_*.xml` vector parser, the `.ttf` loader). This test renders `RnmTheme { LikeButton(...) }` on Desktop — exercising the Inter fonts (via `rnmTypography()` → `rememberInterFontFamily()`) and a heart vector drawable (via `LikeButton`'s `vectorResource` default) — and asserts it composes. It runs on Desktop (JVM) where CMP ships the skiko renderer, so no emulator/CI-macOS is needed. This mirrors Plan 05's desktop round-trip test (prove it *runs*, not just builds).

**Files:**
- Create: `sources/base/design_system/src/desktopTest/kotlin/pl/mankevich/designsystem/DesignSystemResourcesTest.kt`

**Interfaces:**
- Consumes: `RnmTheme` (Task 2), `LikeButton` (Task 2), CMP `runComposeUiTest`/`onNodeWithContentDescription` (from `compose.uiTest`, added to `desktopTest` in Task 2 Step 1).

- [ ] **Step 1: Write the test**

Create `sources/base/design_system/src/desktopTest/kotlin/pl/mankevich/designsystem/DesignSystemResourcesTest.kt`:

```kotlin
package pl.mankevich.designsystem

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertExists
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.runComposeUiTest
import pl.mankevich.designsystem.component.LikeButton
import pl.mankevich.designsystem.theme.RnmTheme
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class DesignSystemResourcesTest {

    // Renders the theme (loads Inter .ttf faces via rnmTypography → rememberInterFontFamily) and a
    // LikeButton (loads ic_heart_filled.xml via the CMP vectorResource default). If any composeResource
    // is missing/misnamed or fails to decode on Desktop, composition throws and the test fails.
    @Test
    fun themeAndIconResourcesComposeOnDesktop() = runComposeUiTest {
        setContent {
            RnmTheme {
                LikeButton(isLiked = true, onLikeChanged = {})
            }
        }
        onNodeWithContentDescription("Favorite").assertExists()
    }
}
```

- [ ] **Step 2: Run the test on the desktop target**

Run: `./gradlew.bat :design_system:desktopTest`
Expected: BUILD SUCCESSFUL; 1 test passes. This confirms the CMP resource pipeline loads the bundled `.ttf` fonts and parses the `ic_heart_filled` Android vector XML on a non-Android target.

If skiko fails to initialise a renderer in the (headless) environment, switch the renderer to software rendering by passing `-Dcompose.test.headless=true` to the run (`./gradlew.bat :design_system:desktopTest -Dcompose.test.headless=true`) before reporting a failure. If a resource cannot be found/decoded, STOP and report — do not delete or skip the test.

- [ ] **Step 3: Commit**

```bash
git add sources/base/design_system/src/desktopTest
git commit -m "test(design_system): desktop Compose UI smoke test for CMP resource loading (fonts + vector drawable)"
```

---

## Self-review notes (for the executor)

- **Spec coverage:** CMP convention + catalog + classpath (Task 1); commonMain migration + composeResources move + the five seam rewrites + the adaptive-suite de-risk + the four compile/assemble gates (Task 2); desktop runtime proof (Task 3). The `core_ui`/feature `*_api` migrations are explicitly Plans 06b/06c.
- **Metadata gate honoured:** `compileCommonMainKotlinMetadata` is a Global Constraint and appears in Task 2 Step 3 (early, scoped to the adaptive check) and Step 10 (full gate) — the explicit carry-over from Plan 05.
- **Downstream safety verified, not assumed:** `RnmIconsRes` (Int → `DrawableResource`) and `InterFontFamily`/`RnmTypography` (→ `@Composable`) were grep-confirmed to have no consumers outside `design_system`; the public `RnmIcons.*`/`RnmTheme`/`@ThemePreviews`/`LikeButton` signatures are unchanged; Task 2 Step 11 (`:app:assembleDebug`) is the cross-boundary regression net.
- **Highest-risk dependency front-loaded:** the `material3-adaptive-navigation-suite` CMP availability is checked in Task 2 Step 3 *before* the seam rewrites, with a concrete `expect`/`actual` fallback — matching ADR 007's "verify early" posture.
- **Behaviour preserved:** resources move byte-for-byte; `keyboardAsState`/`isLandscape` get CMP-common implementations with equivalent Android behaviour (IME-insets, window size); `placeholderConnecting` loses only an Android lint suppression; theme colours/typography metrics are untouched.
- **Type consistency:** `rememberInterFontFamily(): FontFamily` (Step 4) is consumed by `rnmTypography(): Typography` (Step 5), consumed by `RnmTheme`'s `typography = rnmTypography()` (Step 6); `RnmIconsRes` `DrawableResource` fields (Step 7) feed `RnmIcons`'s `vectorResource(...)` getters (Step 7) and `LikeButton`'s `Res.drawable.*` defaults (Step 8); `compose.uiTest` (Task 2 Step 1) backs the Task 3 test imports.
```
