# KMP Migration — Plan 06c: feature `*_api` modules → KMP

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Convert the six navigation-entry API modules — `characters_list_api`, `character_detail_api`, `episodes_list_api`, `episode_detail_api`, `locations_list_api`, `location_detail_api` — to Kotlin Multiplatform by **splitting each `*Entry.kt` file in two**: the `@Serializable *Route` data class (plus its `ARG_*` serial-name constants) moves to `commonMain`, and the abstract `*Entry` class — which extends core_ui's `TypesafeComposableFeatureEntry` and uses Google `androidx.navigation` — stays in an `androidMain` shim. This makes the type-safe routes shareable in common code (a prerequisite for migrating the feature modules later) while keeping the legacy Android app and the still-legacy feature `*EntryImpl`s compiling.

**Architecture:** Third and last of the CMP UI sub-plans (06a `design_system` ✅ → 06b `core_ui` ✅ → **06c `*_api`**). The six modules are structurally identical: a `@Serializable *Route` + an `abstract *Entry : TypesafeComposableFeatureEntry<*Route>` carrying `featureRoute`, `deepLinks`, and a `destination(...)` factory. The `*Route` is portable (kotlinx.serialization + `core` constants, all in `commonMain`), but two things pin the `*Entry` to `androidMain` for now: it extends `TypesafeComposableFeatureEntry`, which Plan 06b placed in core_ui's `androidMain` shim (the `Class`-keyed `FeatureEntries` SPI), and it builds `deepLinks` from Google `androidx.navigation.navDeepLink`. The only entanglement blocking the `*Route` from `commonMain` is that each Route's `@SerialName(ARG_…)` currently reads the `ARG_*` constants from the `*Entry`'s companion — so this plan **moves the `ARG_*` constants onto the `*Route` companion** (verified: nothing outside the `*_api` modules references them). The `*Entry` move-to-`commonMain` + multiplatform-navigation swap happen in Plan 07 together with the core_ui nav SPI and the feature migration.

**Tech Stack:** Gradle 8.12, Kotlin 2.1.10 (multiplatform), AGP 8.8.2, JVM toolchain 21, `kotlinx-serialization-json` 1.7.3 (multiplatform, via the existing `org.jetbrains.kotlin.plugin.serialization`), `androidx.navigation:navigation-compose` 2.9.0-rc01 (Google, **androidMain only**). No new convention plugin or catalog entry is required — `kmp-module-convention` (Plan 01) and the serialization plugin already exist. No `-Pstack`. The legacy build (`./gradlew.bat :app:assembleDebug`) must stay green throughout.

## Global Constraints

- **Legacy app stays green at every commit.** `./gradlew.bat :app:assembleDebug` is the primary regression gate. No `-Pstack` is used.
- **The metadata compile is a required gate (Plan 05 lesson).** Every task that compiles an `*_api` module must run `./gradlew.bat :<module>:compileCommonMainKotlinMetadata` alongside the desktop + Android leaf compiles — it is the gate proving each `*Route` in `commonMain` references nothing from `androidMain` (e.g. a stray `androidx.navigation` symbol or an `*Entry` constant).
- **`commonMain` holds only the `*Route`.** No `androidx.navigation.*`, no `coreui.navigation.*`, no `dagger`/`javax.inject` in any `commonMain` file. The `*Route` depends only on `kotlinx.serialization` and `core` constants (`commonMain` since Plan 04).
- **The `*Entry` shim stays in `androidMain`.** It extends `TypesafeComposableFeatureEntry` (core_ui `androidMain` shim, Plan 06b) and uses `androidx.navigation`; it is reworked in Plan 07.
- **Public surface is preserved.** Legacy feature `*EntryImpl`s extend `*Entry` and the app's nav graph references both `*Entry` and `*Route`; all stay resolvable via the Android variant (`*Route` in `commonMain`, `*Entry` in `androidMain`). The `destination(...)` factory signatures and the `*Route` field names/types are unchanged.
- **Behaviour is preserved.** This is a mechanical split: the only semantic change is relocating the `ARG_*` constants from `*Entry.Companion` to `*Route.Companion`; deep-link URI patterns, route fields, `@SerialName` values, and `destination(...)` bodies are byte-identical.
- **Package names are unchanged.** Files keep `pl.mankevich.<module-without-underscores>`; only the source set and the split change.

---

## Plan series (Plan 06 split into 06a / 06b / 06c)

| # | Plan | Delivers |
|---|---|---|
| 06a | CMP `design_system` ✅ | composeResources, CMP fonts/icons/theme, adaptive-nav-suite CMP variant |
| 06b | CMP `core_ui` ✅ | MVI + UI → `commonMain`; navigation SPI + ViewModel-factory Dagger → `androidMain` shim |
| **06c** | **CMP feature `*_api`** (this doc) | Six `*_api` → KMP: `*Route` → `commonMain` (shareable type-safe routes), `*Entry` → `androidMain` shim; desktop route-serialization test |
| 07 | DI wiring modules | `di_kotlininject` + relocate Dagger into `di_dagger`; **converts `FeatureEntries` `Class`→`KClass`, moves the core_ui nav SPI + the `*Entry` classes into `commonMain` on multiplatform navigation, deletes the 04/05/06b/06c androidMain shims**; begins feature migration |
| 08 | `composeApp` + Desktop/Android entry | shared `App()`, `-Pstack`, per-platform engines |
| 09 | iOS entry + Xcode project | CI/macOS only |
| 10 | Hardening | R8, CI matrix, deep links, material3-adaptive iOS re-QA |

---

## Per-module split (all six identical in shape)

For each module the single `*Entry.kt` becomes two files:

| Source set | File | Holds |
|---|---|---|
| `commonMain` | `*Route.kt` | `@Serializable data class *Route(...)` + `companion object { const val ARG_* }` |
| `androidMain` | `*Entry.kt` | `abstract class *Entry : TypesafeComposableFeatureEntry<*Route>()` — `featureRoute`, `deepLinks` (Google `navDeepLink`), `destination(...)`, referencing `*Route.ARG_*` |

`commonMain` dep: `kotlinx-serialization-json` + `project(":core")`. `androidMain` dep: `project(":core_ui")` (the `TypesafeComposableFeatureEntry` shim) + `api(androidx.navigation.compose)`.

---

## File structure (Plan 06c)

Repeated for each of the six modules `<m>` with package `<pkg>` and types `<X>Route`/`<X>Entry`:

- Modify: `sources/api/<m>/build.gradle.kts`
- Create: `sources/api/<m>/src/commonMain/kotlin/<pkg-path>/<X>Route.kt`
- Move+rewrite: `sources/api/<m>/src/main/java/<pkg-path>/<X>Entry.kt` → `sources/api/<m>/src/androidMain/kotlin/<pkg-path>/<X>Entry.kt`
- Delete: `sources/api/<m>/src/main/AndroidManifest.xml`

| `<m>` | `<pkg>` | types |
|---|---|---|
| `characters_list_api` | `pl.mankevich.characterslistapi` | `CharactersListRoute` / `CharactersListEntry` |
| `character_detail_api` | `pl.mankevich.characterdetailapi` | `CharacterDetailRoute` / `CharacterDetailEntry` |
| `episodes_list_api` | `pl.mankevich.episodeslistapi` | `EpisodesListRoute` / `EpisodesListEntry` |
| `episode_detail_api` | `pl.mankevich.episodedetailapi` | `EpisodeDetailRoute` / `EpisodeDetailEntry` |
| `locations_list_api` | `pl.mankevich.locationslistapi` | `LocationsListRoute` / `LocationsListEntry` |
| `location_detail_api` | `pl.mankevich.locationdetailapi` | `LocationDetailRoute` / `LocationDetailEntry` |

**Tests:**
- Create: `sources/api/characters_list_api/src/commonTest/kotlin/pl/mankevich/characterslistapi/CharactersListRouteTest.kt`

---

## Task 1: Migrate the six `*_api` modules to KMP (split `*Route` → commonMain, `*Entry` → androidMain)

The build-file swap + file split is identical per module; the concrete `*Route`/`*Entry` contents differ only in fields. The shared build file is shown once; the split contents are given in full for every module (no "same as above" — the executor may read tasks out of order).

**Files:** as in File structure (all six modules).

**Interfaces:**
- Consumes: `pl.mankevich.core.{API_URL, APP_ROUTE, CHARACTER_RELATIVE_PATH, EPISODE_RELATIVE_PATH, LOCATION_RELATIVE_PATH}` + `pl.mankevich.core.util.formatSeasonAndEpisode` (core `commonMain`, Plan 04); `pl.mankevich.coreui.navigation.typesafe.TypesafeComposableFeatureEntry` (core_ui `androidMain`, Plan 06b).
- Produces: `commonMain` `*Route` data classes (with `ARG_*` companions); `androidMain` `*Entry` abstract classes (with `destination(...)`).

- [ ] **Step 1: Replace each module's build file**

Overwrite `sources/api/<m>/build.gradle.kts` for **all six** modules with this identical content:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
            implementation(project(":core"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        androidMain.dependencies {
            // TEMPORARY shim (reworked Plan 07): the *Entry extends core_ui's androidMain
            // TypesafeComposableFeatureEntry and builds deepLinks with Google androidx.navigation.
            api(libs.androidx.navigation.compose)
            implementation(project(":core_ui"))
        }
    }
}
```

(No `kmp-compose-convention`: the `*Entry` extends a class with `@Composable` abstract members but neither calls nor implements them, so the Compose compiler is not needed — the legacy `*_api` builds without it today.)

- [ ] **Step 2: `characters_list_api` — split into `CharactersListRoute.kt` (commonMain) + `CharactersListEntry.kt` (androidMain)**

Create `sources/api/characters_list_api/src/commonMain/kotlin/pl/mankevich/characterslistapi/CharactersListRoute.kt`:

```kotlin
package pl.mankevich.characterslistapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_GENDER
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_NAME
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_SPECIES
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_STATUS
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_TYPE

@Serializable
data class CharactersListRoute(
    @SerialName(ARG_NAME)
    val name: String? = null,
    @SerialName(ARG_STATUS)
    val status: String? = null,
    @SerialName(ARG_SPECIES)
    val species: String? = null,
    @SerialName(ARG_GENDER)
    val gender: String? = null,
    @SerialName(ARG_TYPE)
    val type: String? = null
) {
    companion object {
        const val ARG_NAME = "name"
        const val ARG_STATUS = "status"
        const val ARG_SPECIES = "species"
        const val ARG_GENDER = "gender"
        const val ARG_TYPE = "type"
    }
}
```

Then move + rewrite the entry: `git mv` `src/main/java/pl/mankevich/characterslistapi/CharactersListEntry.kt` to `src/androidMain/kotlin/pl/mankevich/characterslistapi/CharactersListEntry.kt`, and overwrite its contents:

```kotlin
package pl.mankevich.characterslistapi

import androidx.navigation.NavDeepLink
import androidx.navigation.navDeepLink
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_GENDER
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_NAME
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_SPECIES
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_STATUS
import pl.mankevich.characterslistapi.CharactersListRoute.Companion.ARG_TYPE
import pl.mankevich.core.API_URL
import pl.mankevich.core.CHARACTER_RELATIVE_PATH
import pl.mankevich.coreui.navigation.typesafe.TypesafeComposableFeatureEntry

abstract class CharactersListEntry : TypesafeComposableFeatureEntry<CharactersListRoute>() {

    final override val featureRoute = CharactersListRoute::class

    final override val deepLinks: List<NavDeepLink> = listOf(
        navDeepLink(
            route = featureRoute,
            basePath = "$API_URL/$CHARACTER_RELATIVE_PATH"
        ) {
            uriPattern = "$API_URL/$CHARACTER_RELATIVE_PATH/" +
                    "?$ARG_NAME={$ARG_NAME}" +
                    "&$ARG_STATUS={$ARG_STATUS}" +
                    "&$ARG_SPECIES={$ARG_SPECIES}" +
                    "&$ARG_GENDER={$ARG_GENDER}" +
                    "&$ARG_TYPE={$ARG_TYPE}"
        },
        // Without slash (/) after relative path
        navDeepLink(
            route = featureRoute,
            basePath = "$API_URL/$CHARACTER_RELATIVE_PATH"
        ) {
            uriPattern = "$API_URL/$CHARACTER_RELATIVE_PATH" +
                    "?$ARG_NAME={$ARG_NAME}" +
                    "&$ARG_STATUS={$ARG_STATUS}" +
                    "&$ARG_SPECIES={$ARG_SPECIES}" +
                    "&$ARG_GENDER={$ARG_GENDER}" +
                    "&$ARG_TYPE={$ARG_TYPE}"
        },
    )

    fun destination(
        name: String? = null,
        status: String? = null,
        species: String? = null,
        gender: String? = null,
        type: String? = null
    ) = CharactersListRoute(
        name = name,
        status = status,
        species = species,
        gender = gender,
        type = type
    )
}
```

- [ ] **Step 3: `character_detail_api` — split**

Create `sources/api/character_detail_api/src/commonMain/kotlin/pl/mankevich/characterdetailapi/CharacterDetailRoute.kt`:

```kotlin
package pl.mankevich.characterdetailapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.mankevich.characterdetailapi.CharacterDetailRoute.Companion.ARG_CHARACTER_ID

@Serializable
data class CharacterDetailRoute(
    @SerialName(ARG_CHARACTER_ID)
    val characterId: Int
) {
    companion object {
        const val ARG_CHARACTER_ID = "characterId"
    }
}
```

`git mv` `CharacterDetailEntry.kt` to `src/androidMain/kotlin/pl/mankevich/characterdetailapi/CharacterDetailEntry.kt` and overwrite:

```kotlin
package pl.mankevich.characterdetailapi

import androidx.navigation.NavDeepLink
import androidx.navigation.navDeepLink
import pl.mankevich.characterdetailapi.CharacterDetailRoute.Companion.ARG_CHARACTER_ID
import pl.mankevich.core.API_URL
import pl.mankevich.core.CHARACTER_RELATIVE_PATH
import pl.mankevich.coreui.navigation.typesafe.TypesafeComposableFeatureEntry

abstract class CharacterDetailEntry : TypesafeComposableFeatureEntry<CharacterDetailRoute>() {

    final override val featureRoute = CharacterDetailRoute::class

    final override val deepLinks: List<NavDeepLink> = listOf(
        navDeepLink(
            route = featureRoute,
            basePath = "$API_URL/$CHARACTER_RELATIVE_PATH"
        ) {
            uriPattern = "$API_URL/$CHARACTER_RELATIVE_PATH/{$ARG_CHARACTER_ID}"
        }
    )

    fun destination(characterId: Int) =
        CharacterDetailRoute(characterId = characterId)
}
```

- [ ] **Step 4: `episodes_list_api` — split**

Create `sources/api/episodes_list_api/src/commonMain/kotlin/pl/mankevich/episodeslistapi/EpisodesListRoute.kt`:

```kotlin
package pl.mankevich.episodeslistapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.mankevich.episodeslistapi.EpisodesListRoute.Companion.ARG_EPISODE
import pl.mankevich.episodeslistapi.EpisodesListRoute.Companion.ARG_NAME

@Serializable
data class EpisodesListRoute(
    @SerialName(ARG_NAME)
    val name: String? = null,
    @SerialName(ARG_EPISODE)
    val episode: String? = null,
) {
    companion object {
        const val ARG_NAME = "name"
        const val ARG_EPISODE = "episode"
    }
}
```

`git mv` `EpisodesListEntry.kt` to `src/androidMain/kotlin/pl/mankevich/episodeslistapi/EpisodesListEntry.kt` and overwrite:

```kotlin
package pl.mankevich.episodeslistapi

import androidx.navigation.NavDeepLink
import androidx.navigation.navDeepLink
import pl.mankevich.core.API_URL
import pl.mankevich.core.EPISODE_RELATIVE_PATH
import pl.mankevich.core.util.formatSeasonAndEpisode
import pl.mankevich.coreui.navigation.typesafe.TypesafeComposableFeatureEntry
import pl.mankevich.episodeslistapi.EpisodesListRoute.Companion.ARG_EPISODE
import pl.mankevich.episodeslistapi.EpisodesListRoute.Companion.ARG_NAME

abstract class EpisodesListEntry : TypesafeComposableFeatureEntry<EpisodesListRoute>() {

    final override val featureRoute = EpisodesListRoute::class

    final override val deepLinks: List<NavDeepLink> = listOf(
        navDeepLink(
            route = featureRoute,
            basePath = "$API_URL/$EPISODE_RELATIVE_PATH",
        ) {
            uriPattern = "$API_URL/$EPISODE_RELATIVE_PATH/" +
                    "?$ARG_NAME={$ARG_NAME}" +
                    "&$ARG_EPISODE={$ARG_EPISODE}"
        },
        // Without slash (/) after relative path
        navDeepLink(
            route = featureRoute,
            basePath = "$API_URL/$EPISODE_RELATIVE_PATH",
        ) {
            uriPattern = "$API_URL/$EPISODE_RELATIVE_PATH" +
                    "?$ARG_NAME={$ARG_NAME}" +
                    "&$ARG_EPISODE={$ARG_EPISODE}"
        })

    fun destination(
        name: String? = null,
        season: Int? = null,
        episode: Int? = null,
    ) = EpisodesListRoute(
        name = name,
        episode = formatSeasonAndEpisode(season, episode)
    )
}
```

- [ ] **Step 5: `episode_detail_api` — split**

Create `sources/api/episode_detail_api/src/commonMain/kotlin/pl/mankevich/episodedetailapi/EpisodeDetailRoute.kt`:

```kotlin
package pl.mankevich.episodedetailapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.mankevich.episodedetailapi.EpisodeDetailRoute.Companion.ARG_EPISODE_ID

@Serializable
data class EpisodeDetailRoute(
    @SerialName(ARG_EPISODE_ID)
    val episodeId: Int
) {
    companion object {
        const val ARG_EPISODE_ID = "episodeId"
    }
}
```

`git mv` `EpisodeDetailEntry.kt` to `src/androidMain/kotlin/pl/mankevich/episodedetailapi/EpisodeDetailEntry.kt` and overwrite:

```kotlin
package pl.mankevich.episodedetailapi

import androidx.navigation.NavDeepLink
import androidx.navigation.navDeepLink
import pl.mankevich.core.API_URL
import pl.mankevich.core.APP_ROUTE
import pl.mankevich.core.EPISODE_RELATIVE_PATH
import pl.mankevich.coreui.navigation.typesafe.TypesafeComposableFeatureEntry
import pl.mankevich.episodedetailapi.EpisodeDetailRoute.Companion.ARG_EPISODE_ID

abstract class EpisodeDetailEntry : TypesafeComposableFeatureEntry<EpisodeDetailRoute>() {

    final override val featureRoute = EpisodeDetailRoute::class

    final override val deepLinks: List<NavDeepLink> = listOf(navDeepLink(
        route = featureRoute,
        basePath = "$APP_ROUTE/$EPISODE_RELATIVE_PATH",
    ) {
        uriPattern = "$API_URL/$EPISODE_RELATIVE_PATH/{$ARG_EPISODE_ID}"
    })

    fun destination(episodeId: Int) =
        EpisodeDetailRoute(episodeId = episodeId)
}
```

- [ ] **Step 6: `locations_list_api` — split**

Create `sources/api/locations_list_api/src/commonMain/kotlin/pl/mankevich/locationslistapi/LocationsListRoute.kt`:

```kotlin
package pl.mankevich.locationslistapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.mankevich.locationslistapi.LocationsListRoute.Companion.ARG_DIMENSION
import pl.mankevich.locationslistapi.LocationsListRoute.Companion.ARG_NAME
import pl.mankevich.locationslistapi.LocationsListRoute.Companion.ARG_TYPE

@Serializable
data class LocationsListRoute(
    @SerialName(ARG_NAME)
    val name: String? = null,
    @SerialName(ARG_TYPE)
    val type: String? = null,
    @SerialName(ARG_DIMENSION)
    val dimension: String? = null
) {
    companion object {
        const val ARG_NAME = "name"
        const val ARG_TYPE = "type"
        const val ARG_DIMENSION = "dimension"
    }
}
```

`git mv` `LocationsListEntry.kt` to `src/androidMain/kotlin/pl/mankevich/locationslistapi/LocationsListEntry.kt` and overwrite:

```kotlin
package pl.mankevich.locationslistapi

import androidx.navigation.NavDeepLink
import androidx.navigation.navDeepLink
import pl.mankevich.core.API_URL
import pl.mankevich.core.LOCATION_RELATIVE_PATH
import pl.mankevich.coreui.navigation.typesafe.TypesafeComposableFeatureEntry
import pl.mankevich.locationslistapi.LocationsListRoute.Companion.ARG_DIMENSION
import pl.mankevich.locationslistapi.LocationsListRoute.Companion.ARG_NAME
import pl.mankevich.locationslistapi.LocationsListRoute.Companion.ARG_TYPE

abstract class LocationsListEntry : TypesafeComposableFeatureEntry<LocationsListRoute>() {

    final override val featureRoute = LocationsListRoute::class

    final override val deepLinks: List<NavDeepLink> = listOf(
        navDeepLink(
            route = featureRoute,
            basePath = "$API_URL/$LOCATION_RELATIVE_PATH"
        ) {
            uriPattern = "$API_URL/$LOCATION_RELATIVE_PATH/" +
                    "?$ARG_NAME={$ARG_NAME}" +
                    "&$ARG_TYPE={$ARG_TYPE}" +
                    "&$ARG_DIMENSION={$ARG_DIMENSION}"
        },
        // Without slash (/) after relative path
        navDeepLink(
            route = featureRoute,
            basePath = "$API_URL/$LOCATION_RELATIVE_PATH"
        ) {
            uriPattern = "$API_URL/$LOCATION_RELATIVE_PATH" +
                    "?$ARG_NAME={$ARG_NAME}" +
                    "&$ARG_TYPE={$ARG_TYPE}" +
                    "&$ARG_DIMENSION={$ARG_DIMENSION}"
        },
    )

    fun destination(
        name: String? = null,
        type: String? = null,
        dimension: String? = null,
    ) = LocationsListRoute(
        name = name,
        type = type,
        dimension = dimension
    )
}
```

- [ ] **Step 7: `location_detail_api` — split**

Create `sources/api/location_detail_api/src/commonMain/kotlin/pl/mankevich/locationdetailapi/LocationDetailRoute.kt`:

```kotlin
package pl.mankevich.locationdetailapi

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import pl.mankevich.locationdetailapi.LocationDetailRoute.Companion.ARG_LOCATION_ID

@Serializable
data class LocationDetailRoute(
    @SerialName(ARG_LOCATION_ID)
    val locationId: Int
) {
    companion object {
        const val ARG_LOCATION_ID = "locationId"
    }
}
```

`git mv` `LocationDetailEntry.kt` to `src/androidMain/kotlin/pl/mankevich/locationdetailapi/LocationDetailEntry.kt` and overwrite:

```kotlin
package pl.mankevich.locationdetailapi

import androidx.navigation.NavDeepLink
import androidx.navigation.navDeepLink
import pl.mankevich.core.API_URL
import pl.mankevich.core.LOCATION_RELATIVE_PATH
import pl.mankevich.coreui.navigation.typesafe.TypesafeComposableFeatureEntry
import pl.mankevich.locationdetailapi.LocationDetailRoute.Companion.ARG_LOCATION_ID

abstract class LocationDetailEntry : TypesafeComposableFeatureEntry<LocationDetailRoute>() {

    final override val featureRoute = LocationDetailRoute::class

    final override val deepLinks: List<NavDeepLink> = listOf(navDeepLink(
        route = featureRoute,
        basePath = "$API_URL/$LOCATION_RELATIVE_PATH"
    ) {
        uriPattern = "$API_URL/$LOCATION_RELATIVE_PATH/{$ARG_LOCATION_ID}"
    })

    fun destination(locationId: Int) = LocationDetailRoute(locationId)
}
```

- [ ] **Step 8: Delete the six manifests and confirm the old `main` source sets are empty**

Run (PowerShell, from repo root):

```powershell
$mods = @(
    "characters_list_api","character_detail_api","episodes_list_api",
    "episode_detail_api","locations_list_api","location_detail_api"
)
foreach ($m in $mods) {
    git rm "sources/api/$m/src/main/AndroidManifest.xml"
    Remove-Item -Recurse -Force "sources/api/$m/src/main" -ErrorAction SilentlyContinue
}
```

Confirm: each module now has `src/commonMain/kotlin/...<X>Route.kt` and `src/androidMain/kotlin/...<X>Entry.kt`, and no `src/main` remains.

- [ ] **Step 9: Compile gate — common metadata (REQUIRED) for all six, then desktop + Android**

Run, expecting BUILD SUCCESSFUL:

```
./gradlew.bat ^
  :characters_list_api:compileCommonMainKotlinMetadata ^
  :character_detail_api:compileCommonMainKotlinMetadata ^
  :episodes_list_api:compileCommonMainKotlinMetadata ^
  :episode_detail_api:compileCommonMainKotlinMetadata ^
  :locations_list_api:compileCommonMainKotlinMetadata ^
  :location_detail_api:compileCommonMainKotlinMetadata
```

Then the leaf compiles for one representative module and the Android variant for all (the Android compile is what builds the `*Entry` shim):

```
./gradlew.bat :characters_list_api:compileKotlinDesktop :characters_list_api:compileDebugKotlinAndroid
```

The **metadata** compile proves every `*Route` in `commonMain` is free of `androidx.navigation`/`core_ui` symbols (a missed `ARG_*` move or a stray import would fail here). If a metadata compile reports an unresolved `ARG_*` in a `*Route`, the constant was not moved into that Route's companion (Steps 2–7). If `compileDebugKotlinAndroid` reports unresolved `TypesafeComposableFeatureEntry`, confirm the `androidMain` `project(":core_ui")` dependency (Step 1).

- [ ] **Step 10: Regression gate — legacy app still assembles**

Run: `./gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL. The legacy feature `*EntryImpl`s (which extend the now-`androidMain` `*Entry`) and the app's nav graph (which references both `*Entry` and `*Route`) resolve against the Android variant. Allow a generous timeout (e.g. 600000 ms). If Gradle cannot choose a variant of an `*_api` module for an Android consumer, add `publishLibraryVariants("release", "debug")` to `androidTarget { }` in `kmp-module-convention` and re-run (Plans 01–06b did not need this).

- [ ] **Step 11: Commit**

```bash
git add sources/api/characters_list_api sources/api/character_detail_api sources/api/episodes_list_api sources/api/episode_detail_api sources/api/locations_list_api sources/api/location_detail_api
git commit -m "refactor(feature-api): migrate the six *_api modules to KMP — @Serializable *Route in commonMain, *Entry in androidMain shim"
```

---

## Task 2: Desktop test proving the `*Route` serializes off-Android

The compile gates prove the routes build in `commonMain`; this proves a `*Route` actually **serializes and round-trips** on a non-Android target — exercising the `@Serializable`/`@SerialName` codegen that the type-safe navigation (and any future deep-link/state-restoration on iOS/Desktop) depends on. One representative module suffices; the others are structurally identical.

**Files:**
- Create: `sources/api/characters_list_api/src/commonTest/kotlin/pl/mankevich/characterslistapi/CharactersListRouteTest.kt`

**Interfaces:**
- Consumes: `CharactersListRoute` (Task 1); `kotlinx.serialization.json.Json` (transitively from `kotlinx-serialization-json`, already on `commonMain`).

- [ ] **Step 1: Write the test**

Create `sources/api/characters_list_api/src/commonTest/kotlin/pl/mankevich/characterslistapi/CharactersListRouteTest.kt`:

```kotlin
package pl.mankevich.characterslistapi

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class CharactersListRouteTest {

    // Proves the @Serializable route + @SerialName keys work in common code (and therefore on every
    // target, not just Android's navigation runtime). Round-trips a populated and a default instance.
    @Test
    fun routeRoundTripsThroughJson() {
        val route = CharactersListRoute(name = "Rick", status = "Alive", species = "Human")

        val json = Json.encodeToString(CharactersListRoute.serializer(), route)
        val restored = Json.decodeFromString(CharactersListRoute.serializer(), json)

        assertEquals(route, restored)
        // @SerialName keys are honoured in the encoded form.
        assertEquals(true, json.contains("\"name\""))
        assertEquals(true, json.contains("\"status\""))
    }

    @Test
    fun defaultRouteRoundTrips() {
        val route = CharactersListRoute()
        val restored = Json.decodeFromString(
            CharactersListRoute.serializer(),
            Json.encodeToString(CharactersListRoute.serializer(), route)
        )
        assertEquals(route, restored)
    }
}
```

- [ ] **Step 2: Run the test on the desktop target**

Run: `./gradlew.bat :characters_list_api:desktopTest`
Expected: BUILD SUCCESSFUL; 2 tests pass. This confirms the serialization plugin generated a working serializer for the `commonMain` route on the JVM target. If `Json` is unresolved, confirm `kotlinx-serialization-json` is on `commonMain` (Task 1 Step 1) — test compilations inherit it from the main compilation. Do not skip the test; STOP and report.

- [ ] **Step 3: Commit**

```bash
git add sources/api/characters_list_api/src/commonTest
git commit -m "test(characters_list_api): desktop round-trip test for the multiplatform @Serializable route"
```

---

## Self-review notes (for the executor)

- **Spec coverage:** all six `*_api` modules migrated with the identical build swap + `*Route`→commonMain / `*Entry`→androidMain split (Task 1, one step per module, full code each); desktop serialization proof (Task 2). The `*Entry`→commonMain move + `Class`→`KClass` nav SPI + multiplatform navigation are explicitly Plan 07.
- **Metadata gate honoured:** `:<module>:compileCommonMainKotlinMetadata` runs for all six in Task 1 Step 9 — the carry-over from Plan 05; it is the gate that catches an un-moved `ARG_*` constant.
- **The one entanglement was found and resolved:** each `*Route`'s `@SerialName(ARG_…)` read the constant from `*Entry.Companion`; moving the `ARG_*` constants onto `*Route.Companion` lets the route compile in `commonMain`. Grep confirmed **no** reference to these constants outside the `*_api` modules, so no feature/app edit is needed.
- **Downstream safety:** `*Route` (commonMain) and `*Entry` (androidMain) both remain on the Android variant, so legacy `*EntryImpl`s and the app nav graph compile unchanged; Task 1 Step 10 (`:app:assembleDebug`) is the regression net.
- **No second navigation library:** the `*Entry` shim keeps Google `androidx.navigation` in `androidMain`; no multiplatform navigation is introduced (deferred to Plan 07), consistent with Plan 06b.
- **Behaviour preserved:** deep-link `basePath`/`uriPattern` strings, route field names/types/`@SerialName` values, and `destination(...)` bodies are byte-identical to the originals; only the `ARG_*` declaration site moved.
- **Type consistency:** every `*Entry` references its own module's `*Route` (`featureRoute = *Route::class`, `destination(...) = *Route(...)`, `ARG_*` from `*Route.Companion`); the test uses `CharactersListRoute.serializer()` matching the `@Serializable` data class from Task 1 Step 2.

---

## Plan 06 complete

With 06a (`design_system`), 06b (`core_ui`), and 06c (`*_api`) landed, the entire UI layer below the feature modules is Kotlin Multiplatform: CMP design system + resources, the MVI framework + shared UI in `commonMain`, and shareable type-safe routes. The remaining Android-only residue is the deliberate `androidMain` shims (core_ui nav SPI + ViewModel-factory Dagger; the `*Entry` classes) and the legacy Dagger graph — all of which Plan 07 relocates into `di_dagger`/`di_kotlininject` while flipping `FeatureEntries` to `KClass` and navigation to multiplatform, and begins migrating the feature modules themselves.
```
