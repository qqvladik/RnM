# KMP Migration — Plan 01: Build foundation + migrate `model`

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Introduce the KMP module convention plugin and convert the pure `model` module to Kotlin Multiplatform, proving the new convention plugins coexist with the legacy Android multi-module build (the legacy app still assembles).

**Architecture:** Dual-stack migration per [ADR 007](../../decisions/007-kmp-migration.md). `model` becomes a KMP library with an Android target (so legacy `com.android.library` consumers keep resolving it) plus `jvm("desktop")` and iOS targets. No `-Pstack` switch yet — `model` is shared by both stacks. The legacy build (`./gradlew :app:assembleDebug`) must stay green throughout.

**Tech Stack:** Gradle 8.12, Kotlin 2.1.10 (multiplatform), AGP 8.8.2, JVM toolchain 21. Versions validated by `spike/` (compiles green).

---

## Plan series (this is Plan 01 of the migration)

Each later plan is written separately when reached; each keeps the legacy app building.

| # | Plan | Delivers |
|---|---|---|
| **01** | **Build foundation + `model`** (this doc) | KMP convention plugin; `model` is multiplatform; legacy app still assembles |
| 02 | Non-UI api layer | `domain_api`, `data_api`, `database_api`, `remote_api` → KMP (+ `paging-common`) |
| 03 | `-Pstack` infra + `remote_ktorfit` | New plain-Ktor HTTP module (from spike) wired into `stack=kmp` only; `remote_retrofit` untouched |
| 04 | DI-agnostic impls + seams | `core`/`data`/`domain` → KMP, strip DI annotations, `expect/actual` for Log + connectivity |
| 05 | Room → Room-KMP | `database_room` on `BundledSQLiteDriver`, `expect` db path |
| 06 | CMP UI | `core_ui` (MVI/ViewModel/nav) + `design_system` (composeResources) + feature `*_api` |
| 07 | DI wiring modules | `di_kotlininject` graph + de-annotate features; relocate Dagger into `di_dagger` |
| 08 | `composeApp` + Desktop/Android entry | shared `App()`, `-Pstack` wired into app |
| 09 | iOS entry + Xcode project | CI/macOS only |
| 10 | Hardening | R8, CI matrix, deep links, material3-adaptive iOS check |

Recommended in parallel before Plan 04: a characterization-test pass over `domain`/`data`/`core` paging (the repo currently has **zero** tests — see ADR 007 Consequences).

---

## File structure (Plan 01)

- **Create:** `build-logic/src/main/java/scripts/kmp-module-convention.gradle.kts` — KMP library convention (targets + Android config + toolchain). One responsibility: configure a shared KMP module.
- **Modify:** `gradle.properties` — allow iOS targets to be declared on a non-mac host.
- **Modify:** `sources/api/model/build.gradle.kts` — swap to the KMP convention; add `commonTest`.
- **Move:** `sources/api/model/src/main/java/pl/mankevich/model/*.kt` → `src/commonMain/kotlin/pl/mankevich/model/`.
- **Delete:** `sources/api/model/src/main/AndroidManifest.xml` (AGP generates one for the KMP android target).
- **Create:** `sources/api/model/src/commonTest/kotlin/pl/mankevich/model/CharacterTest.kt` — proves common test infra + `model` usable from `commonMain`.

---

## Task 1: Allow iOS targets on a non-mac host

The KMP convention declares iOS targets. On Windows they can't compile, but they must still *configure* without failing the build (proven necessary in `spike/`).

**Files:**
- Modify: `gradle.properties`

- [ ] **Step 1: Append the flag to `gradle.properties`**

Add these two lines at the end of `gradle.properties`:

```properties
# Allow Apple (iOS) targets to be declared on non-mac hosts (they compile on macOS/CI only).
kotlin.native.ignoreDisabledTargets=true
```

- [ ] **Step 2: Verify Gradle still configures**

Run: `./gradlew.bat help -q`
Expected: prints the help task output, no configuration error.

- [ ] **Step 3: Commit**

```bash
git add gradle.properties
git commit -m "build: allow declaring iOS KMP targets on non-mac hosts"
```

---

## Task 2: Add the `kmp-module-convention` plugin

A precompiled convention plugin that configures a shared KMP library: Android target (keeps legacy consumers working) + `jvm("desktop")` + iOS, JVM toolchain 21, and the Android `LibraryExtension` (compileSdk/minSdk/namespace) exactly like the existing `android-module-convention`. The Kotlin Multiplatform and Android Library plugins are already on `build-logic`'s classpath (via `libs.kotlin.gradlePlugin` / `libs.android.gradlePlugin`), so no new `build-logic` dependencies are needed.

**Files:**
- Create: `build-logic/src/main/java/scripts/kmp-module-convention.gradle.kts`

- [ ] **Step 1: Create the convention plugin**

```kotlin
package scripts

import com.android.build.gradle.LibraryExtension
import org.gradle.api.JavaVersion
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
}

configure<KotlinMultiplatformExtension> {
    jvmToolchain(21)

    androidTarget()        // publishes the variant legacy com.android.library modules consume
    jvm("desktop")
    iosX64()
    iosArm64()
    iosSimulatorArm64()
}

configure<LibraryExtension> {
    compileSdk = 35
    // namespace must mirror the package, same rule as android-module-convention
    namespace = "pl.mankevich.${name.replace("_", "")}"
    defaultConfig { minSdk = 21 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    lint { disable += "EmptyNavDeepLink" }
}
```

- [ ] **Step 2: Verify `build-logic` compiles the new plugin**

Run: `./gradlew.bat help -q`
Expected: success. (`help` forces the included `build-logic` build to compile; a syntax/import error in the convention plugin fails here.)

- [ ] **Step 3: Commit**

```bash
git add build-logic/src/main/java/scripts/kmp-module-convention.gradle.kts
git commit -m "build: add kmp-module-convention precompiled plugin"
```

---

## Task 3: Convert `model` to a KMP module

Swap `model`'s convention plugin and relocate its sources from the Android `src/main/java` layout to the KMP `src/commonMain/kotlin` layout. Package and class names are unchanged, so consumers are unaffected.

**Files:**
- Modify: `sources/api/model/build.gradle.kts`
- Move: `sources/api/model/src/main/java/pl/mankevich/model/{Character,CharacterFilter,Episode,EpisodeFilter,Location,LocationFilter}.kt` → `sources/api/model/src/commonMain/kotlin/pl/mankevich/model/`
- Delete: `sources/api/model/src/main/AndroidManifest.xml`

- [ ] **Step 1: Replace `model`'s build file**

Overwrite `sources/api/model/build.gradle.kts` with:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
}

kotlin {
    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
```

- [ ] **Step 2: Move the sources into `commonMain` (preserving git history)**

Run (PowerShell, from repo root):

```powershell
$dst = "sources/api/model/src/commonMain/kotlin/pl/mankevich/model"
New-Item -ItemType Directory -Force $dst | Out-Null
$src = "sources/api/model/src/main/java/pl/mankevich/model"
"Character","CharacterFilter","Episode","EpisodeFilter","Location","LocationFilter" | ForEach-Object {
    git mv "$src/$_.kt" "$dst/$_.kt"
}
```

- [ ] **Step 3: Remove the now-orphaned Android `src/main` tree**

Run (PowerShell):

```powershell
git rm sources/api/model/src/main/AndroidManifest.xml
Remove-Item -Recurse -Force sources/api/model/src/main
```

- [ ] **Step 4: Verify `model` itself compiles for common + desktop**

Run: `./gradlew.bat :model:compileKotlinDesktop`
Expected: BUILD SUCCESSFUL. (Confirms the relocated sources compile under the KMP plugin.)

- [ ] **Step 5: Commit**

```bash
git add sources/api/model
git commit -m "refactor(model): migrate to KMP (commonMain), keep Android target"
```

---

## Task 4: Prove the legacy Android app still assembles

The critical coexistence check: every legacy `com.android.library` module depends on `:model`. With `model` now KMP, the legacy app must still build by resolving `model`'s Android variant.

**Files:** none (verification only).

- [ ] **Step 1: Assemble the legacy debug APK**

Run: `./gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL; an APK at `app/build/outputs/apk/debug/app-debug.apk`.

- [ ] **Step 2: If it fails with a variant-resolution error**

If Gradle reports it cannot choose a variant of `:model` for an Android consumer, add this inside the `androidTarget { }` block in `kmp-module-convention.gradle.kts` and re-run Step 1:

```kotlin
androidTarget {
    publishLibraryVariants("release", "debug")
}
```

Expected after fix: BUILD SUCCESSFUL. (Document the outcome in `docs/kmp/convention-plugins.md` if the override was needed.)

- [ ] **Step 3: Commit any fix**

```bash
git add build-logic/src/main/java/scripts/kmp-module-convention.gradle.kts
git commit -m "build: publish model android variants for legacy consumers"
```

(Skip this commit if Step 1 passed without changes.)

---

## Task 5: Add a common test for `model`

Proves the multiplatform `commonTest` source set works and `model` is usable from common code — the smallest piece of the recommended test safety net.

**Files:**
- Create: `sources/api/model/src/commonTest/kotlin/pl/mankevich/model/CharacterTest.kt`

- [ ] **Step 1: Write the test**

```kotlin
package pl.mankevich.model

import kotlin.test.Test
import kotlin.test.assertEquals

class CharacterTest {

    @Test
    fun character_exposes_its_constructor_fields() {
        val rick = Character(
            id = 1,
            name = "Rick Sanchez",
            status = "Alive",
            species = "Human",
            type = "",
            gender = "Male",
            origin = LocationShort(id = 1, name = "Earth (C-137)"),
            location = LocationShort(id = 20, name = "Earth (Replacement Dimension)"),
            image = "https://rickandmortyapi.com/api/character/avatar/1.jpeg",
        )

        assertEquals("Rick Sanchez", rick.name)
        assertEquals(1, rick.origin.id)
        assertEquals(20, rick.location.id)
    }
}
```

- [ ] **Step 2: Run the test on the desktop target**

Run: `./gradlew.bat :model:desktopTest`
Expected: BUILD SUCCESSFUL; 1 test passed.

- [ ] **Step 3: Commit**

```bash
git add sources/api/model/src/commonTest
git commit -m "test(model): add common characterization test for Character"
```

---

## Done criteria for Plan 01

- [ ] `./gradlew.bat :app:assembleDebug` → BUILD SUCCESSFUL (legacy app intact).
- [ ] `./gradlew.bat :model:desktopTest` → 1 test passes (KMP/common test infra works).
- [ ] `model` sources live under `src/commonMain/kotlin`; no `src/main` remains.
- [ ] `kmp-module-convention` exists and is applied by `model`.

Next: **Plan 02** migrates the non-UI api layer (`domain_api`, `data_api`, `database_api`, `remote_api`) using the same convention, adding `androidx.paging:paging-common` where the api result types reference `PagingData`.
