# KMP Migration — Plan 03: `-Pstack` switch + `remote_ktorfit` (plain Ktor)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add the `-Pstack` build switch and a new KMP `remote_ktorfit` module — a plain-Ktor implementation of the `remote_api` contract — included only when `stack=kmp`, while the legacy Android app (`stack=legacy`, the default) keeps assembling unchanged with `remote_retrofit`.

**Architecture:** Dual-stack A/B per [ADR 007](../../decisions/007-kmp-migration.md). `remote_retrofit` (Dagger + Retrofit + Gson + OkHttp, Android-only) stays as the legacy control arm. `remote_ktorfit` is a new `commonMain` module: a hand-written Ktor `HttpClient` (engine resolved per source set — OkHttp on android/desktop, Darwin on iOS), `@Serializable` **wire** DTOs (kotlinx.serialization), and DI-agnostic plain-constructor impls of `CharacterApi`/`EpisodeApi`/`LocationApi` + a plain `NetworkProvider`. A `stack` Gradle property selects which of the two is configured; `settings.gradle.kts` and `application-convention` skip the inactive arm. **Plain Ktor, not Ktorfit** — chosen for zero codegen, max `commonMain` portability, and a ~50-line hand-written `RnmApi`(`Impl`); the spike proved it works and this plan mirrors it.

> **Correction (2026-06-23):** an earlier rationale here (and in [`convention-plugins.md` §1](../convention-plugins.md)) claimed "Ktorfit `>=2.4` needs KSP2; Kotlin 2.1.10 ships KSP 1.0.31, so Ktorfit is blocked." **That was wrong.** Ktorfit 2.4.0–2.5.1 support KSP `>=1.0.28` on Kotlin `>=2.1.10` (KSP1, no `ksp.useKSP2`); only 2.6.0+ requires KSP2 **and** Kotlin 2.2. The KSP-1.0.30 cap was real only up to Ktorfit 2.3.0. Plain Ktor remains the choice on its own merits; Ktorfit was never actually blocked. A newer Ktor (3.0.3 → 3.3.x) and project-wide KSP2 are **deferred** to the Kotlin 2.2 step — see [TECH-DEBT.md #7](../../TECH-DEBT.md).

**Tech Stack:** Gradle 8.12, Kotlin 2.1.10 (multiplatform), AGP 8.8.2, JVM toolchain 21, Ktor 3.0.3, kotlinx.serialization 1.7.3 (already in the catalog), kotlinx-coroutines 1.9.0. All versions validated by `spike/`.

> **Correction to the planning docs (kept here, not silently applied):** [`per-module-checklist.md`](../per-module-checklist.md)'s `remote_api` row says "Add `@Serializable`/`@SerialName` to all DTOs." That is **not done in this plan and is unnecessary.** The `remote_api` response types are *cleaned* (post-mapping) types — `InfoResponse.next/prev: Int?`, `CharacterResponse.episodeIds: List<Int>`, `EpisodeResponse.characterIds`, `LocationResponse.residentIds`, `CharactersListResponse.charactersResponse`. They never match the raw JSON wire shape (`next: String?` URL, `episode: [url]`, `characters: [url]`, `residents: [url]`, `results`). Like `remote_retrofit` (which has its own `*RetrofitResponse` Gson DTOs), `remote_ktorfit` defines its own `@Serializable` `*KtorResponse` **wire** DTOs and maps them to the `remote_api` contract. `remote_api` stays a pure, framework-free contract. This supersedes the Plan 02 "deferred to Plan 03" note.

---

## Plan series (this is Plan 03 of the migration)

| # | Plan | Delivers |
|---|---|---|
| 01 | Build foundation + `model` ✅ | KMP convention plugin; `model` multiplatform |
| 02 | Non-UI api layer ✅ | `domain_api`/`data_api`/`database_api`/`remote_api` → KMP; first `expect/actual` seam |
| **03** | **`-Pstack` + `remote_ktorfit`** (this doc) | Stack switch; new plain-Ktor module (kmp stack only); `remote_retrofit` untouched |
| 04 | DI-agnostic impls + seams | `core`/`data`/`domain` → KMP, strip DI annotations, `expect/actual` Log + connectivity |
| 05 | Room → Room-KMP | `database_room` on `BundledSQLiteDriver`, `expect` db path |
| 06 | CMP UI | `core_ui` + `design_system` + feature `*_api` |
| 07 | DI wiring modules | `di_kotlininject` graph (wires `remote_ktorfit`) + relocate Dagger into `di_dagger` |
| 08 | `composeApp` + Desktop/Android entry | shared `App()`, `-Pstack` wired into the app (kmp app finally builds) |
| 09 | iOS entry + Xcode project | CI/macOS only |
| 10 | Hardening | R8, CI matrix, deep links, material3-adaptive iOS check |

---

## Verification model for this plan (read before starting)

The `stack` property only controls **module inclusion**, not app wiring (that is Plan 07/08). Therefore:

- **`stack=legacy` (default):** `remote_ktorfit` is excluded; `remote_retrofit` included. `./gradlew :app:assembleDebug` behaves **exactly as today**. This is the primary regression gate and must stay green at every commit.
- **`stack=kmp`:** `remote_retrofit` is excluded; `remote_ktorfit` is included. The legacy `:app` **cannot compile** under `stack=kmp` yet (its `AppComponent` still imports `NetworkRetrofitComponent` from the excluded `remote_retrofit`; the kotlin-inject wiring arrives in Plan 07 and the stack-aware app in Plan 08). So under `stack=kmp` we **only build/test `:remote_ktorfit`**, never `:app`. Gradle still *configures* `:app` under `stack=kmp` (configuration only references projects that exist) — it just isn't compiled.
- Because `remote_ktorfit` exists only in the kmp stack, **every `:remote_ktorfit:*` command in this plan is run with `-Pstack=kmp`.**

---

## File structure (Plan 03)

**Build wiring:**
- Modify `gradle/libs.versions.toml` — add `ktor` version + Ktor client library aliases (`core`, `content-negotiation`, `kotlinx-json`, `logging`, `okhttp`, `darwin`, `mock`) + `kotlinx-coroutines-test`.
- Modify `build.gradle.kts` (root) — declare `alias(libs.plugins.kotlin.serialization) apply false` (centralizes the version for module use).
- Create `build-logic/src/main/java/extensions/Stack.kt` — `Project.isKmpStack` helper.
- Modify `gradle.properties` — `stack=legacy` default.
- Modify `settings.gradle.kts` — skip the inactive stack's module.
- Modify `build-logic/src/main/java/scripts/application-convention.gradle.kts` — skip the inactive stack's module in the auto-include.

**New module `sources/base/remote_ktorfit/` (package `pl.mankevich.remotektorfit`):**
- `build.gradle.kts` — KMP convention + serialization plugin + Ktor deps per source set.
- `remote/Endpoints.kt` — base URL + relative paths (local copy; `core` is not KMP until Plan 04).
- `remote/HttpClientFactory.kt` — `createHttpClient()`.
- `remote/IdFromUrlExt.kt` — `String?.obtainId()` + `String?.obtainPage()` (pure, mirror `remote_retrofit`).
- `remote/dto/CharacterDtos.kt`, `EpisodeDtos.kt`, `LocationDtos.kt`, `InfoDto.kt` — `@Serializable` wire DTOs.
- `remote/RnmApi.kt` — internal Ktor API interface (same method shape as `remote_retrofit`'s `RnmApi`).
- `remote/RnmApiImpl.kt` — plain-Ktor implementation.
- `api/CharacterApiImpl.kt`, `EpisodeApiImpl.kt`, `LocationApiImpl.kt` — implement `remote_api`, map wire→contract (plain constructors, no DI annotations).
- `di/KtorNetworkProvider.kt` — plain `NetworkProvider` impl + `createKtorNetworkProvider()` factory.
- `src/commonTest/.../api/CharacterApiImplTest.kt` — MockEngine test (parse + url→id + 404→empty).

---

## Task 1: Add Ktor + test catalog entries and the serialization plugin alias

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `build.gradle.kts` (root)

- [ ] **Step 1: Add the Ktor version**

In `gradle/libs.versions.toml` `[versions]`, add (e.g. after `paging = "3.3.6"`):

```toml
ktor = "3.0.3"
```

- [ ] **Step 2: Add the library aliases**

In `[libraries]` (e.g. after the `kotlinx-coroutines-core` line added in Plan 02), add:

```toml
ktor-client-core = { group = "io.ktor", name = "ktor-client-core", version.ref = "ktor" }
ktor-client-contentNegotiation = { group = "io.ktor", name = "ktor-client-content-negotiation", version.ref = "ktor" }
ktor-serialization-json = { group = "io.ktor", name = "ktor-serialization-kotlinx-json", version.ref = "ktor" }
ktor-client-logging = { group = "io.ktor", name = "ktor-client-logging", version.ref = "ktor" }
ktor-client-okhttp = { group = "io.ktor", name = "ktor-client-okhttp", version.ref = "ktor" }
ktor-client-darwin = { group = "io.ktor", name = "ktor-client-darwin", version.ref = "ktor" }
ktor-client-mock = { group = "io.ktor", name = "ktor-client-mock", version.ref = "ktor" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }
```

(`coroutines = "1.9.0"` and `kotlinx-serialization-json` already exist in the catalog from earlier work.)

- [ ] **Step 3: Declare the serialization plugin `apply false` at the root**

In `build.gradle.kts` (root), add this line inside the existing `plugins { … }` block (after `alias(libs.plugins.atomicfu) apply false`):

```kotlin
    alias(libs.plugins.kotlin.serialization) apply false
```

(`libs.plugins.kotlin.serialization` already exists in the catalog. The `app` module already applies this alias; declaring it `apply false` at the root centralizes the version so `remote_ktorfit` can apply it too without a version clash.)

- [ ] **Step 4: Verify the build still configures**

Run: `./gradlew.bat help -q`
Expected: prints help output, no error (catalog + root plugins parse cleanly).

- [ ] **Step 5: Commit**

```bash
git add gradle/libs.versions.toml build.gradle.kts
git commit -m "build: add ktor + coroutines-test catalog entries and serialization plugin alias"
```

---

## Task 2: Add the `-Pstack` switch infrastructure

A `stack` Gradle property (default `legacy`) selects which HTTP arm is configured. The default must reproduce today's build exactly.

**Files:**
- Create: `build-logic/src/main/java/extensions/Stack.kt`
- Modify: `gradle.properties`
- Modify: `settings.gradle.kts`
- Modify: `build-logic/src/main/java/scripts/application-convention.gradle.kts`

- [ ] **Step 1: Create the `Stack` helper**

Create `build-logic/src/main/java/extensions/Stack.kt`:

```kotlin
package extensions

import org.gradle.api.Project

/** `-Pstack=kmp` selects the multiplatform stack; anything else (or absent) = legacy Android. */
val Project.isKmpStack: Boolean
    get() = providers.gradleProperty("stack").orNull?.lowercase() == "kmp"

/** Module names that exist only in one stack, so the other stack must not configure them. */
val LEGACY_ONLY_MODULES = setOf("remote_retrofit")
val KMP_ONLY_MODULES = setOf("remote_ktorfit")
```

- [ ] **Step 2: Set the default stack in `gradle.properties`**

Append to `gradle.properties`:

```properties
# Active module stack: `legacy` (Android/Dagger/Retrofit, default) or `kmp` (Multiplatform/Ktor).
# Override per build with -Pstack=kmp. See docs/decisions/007-kmp-migration.md.
stack=legacy
```

- [ ] **Step 3: Skip the inactive stack's module in `settings.gradle.kts`**

In `settings.gradle.kts`, replace the module-discovery block (the `file("${rootProject.projectDir}/sources").listFiles()…` loop) with this version that filters out the inactive stack's module:

```kotlin
val stack = providers.gradleProperty("stack").orNull?.lowercase() ?: "legacy"
val skipModules = if (stack == "kmp") setOf("remote_retrofit") else setOf("remote_ktorfit")

file("${rootProject.projectDir}/sources").listFiles()?.filter { it.isDirectory }
    ?.forEach { source ->
        source.listFiles()?.filter { it.isModule() && it.name !in skipModules }?.forEach { module ->
            include(":${module.name}")
            project(":${module.name}").projectDir = module
        }
    }
```

(Leave the `fun File.isModule()` helper below it unchanged.)

- [ ] **Step 4: Skip the inactive stack's module in `application-convention`**

In `build-logic/src/main/java/scripts/application-convention.gradle.kts`, add the import and change the auto-include `dependencies { }` block to exclude the inactive module. Add at the top with the other (implicit) imports:

```kotlin
import extensions.isKmpStack
import extensions.KMP_ONLY_MODULES
import extensions.LEGACY_ONLY_MODULES
```

Then replace the `dependencies { … }` block with:

```kotlin
dependencies {
    val skipModules = if (isKmpStack) LEGACY_ONLY_MODULES else KMP_ONLY_MODULES
    file("${rootProject.projectDir}/sources").listFiles()
        ?.filter { it.isDirectory && !it.name.contains("api") }
        ?.forEach { source ->
            source.listFiles()?.filter { it.isModule() && it.name !in skipModules }?.forEach { module ->
                implementation(project(":${module.name}"))
            }
        }
}
```

(Leave the `fun File.isModule()` at the bottom of the file unchanged.)

- [ ] **Step 5: Verify the default (legacy) build is unchanged**

Run: `./gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL; APK at `app/build/outputs/apk/debug/app-debug.apk`. (`remote_ktorfit` doesn't exist yet, so the skip set is a no-op under legacy; `remote_retrofit` is still included.)

- [ ] **Step 6: Verify the kmp stack configures**

Run: `./gradlew.bat help -q -Pstack=kmp`
Expected: no configuration error. (Under `stack=kmp`, `remote_retrofit` is excluded from both `settings` and the app's auto-include; `remote_ktorfit` doesn't exist yet, so nothing is added for it. `help` does not compile `:app`, so the dangling `AppComponent` import is irrelevant here.)

- [ ] **Step 7: Commit**

```bash
git add build-logic/src/main/java/extensions/Stack.kt gradle.properties settings.gradle.kts build-logic/src/main/java/scripts/application-convention.gradle.kts
git commit -m "build: add -Pstack switch (legacy default) skipping the inactive HTTP arm"
```

---

## Task 3: Create the `remote_ktorfit` foundation (build, client, helpers, wire DTOs)

The non-logic half of the module: build file, the Ktor client factory, the pure URL→id/page helpers, and the `@Serializable` wire DTOs. All `:remote_ktorfit:*` commands use `-Pstack=kmp`.

**Files:**
- Create: `sources/base/remote_ktorfit/build.gradle.kts`
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/remote/Endpoints.kt`
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/remote/HttpClientFactory.kt`
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/remote/IdFromUrlExt.kt`
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/remote/dto/InfoDto.kt`
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/remote/dto/CharacterDtos.kt`
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/remote/dto/EpisodeDtos.kt`
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/remote/dto/LocationDtos.kt`

- [ ] **Step 1: Create the build file**

Create `sources/base/remote_ktorfit/build.gradle.kts`:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":remote_api"))
            implementation(libs.ktor.client.core)
            implementation(libs.ktor.client.contentNegotiation)
            implementation(libs.ktor.serialization.json)
            implementation(libs.ktor.client.logging)
            implementation(libs.kotlinx.serialization.json)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        val desktopMain by getting {
            dependencies {
                implementation(libs.ktor.client.okhttp)
            }
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
```

- [ ] **Step 2: Create the endpoints constants**

Create `…/remote/Endpoints.kt`:

```kotlin
package pl.mankevich.remotektorfit.remote

// Local copy of the base URL + relative paths. `core` (which holds API_URL/*_RELATIVE_PATH today)
// is not KMP until Plan 04; once it is, this file can delegate to it. The R&M base URL is public,
// not a secret, so no BuildKonfig is needed here.
internal const val API_URL = "https://rickandmortyapi.com/api"
internal const val CHARACTER_RELATIVE_PATH = "character"
internal const val EPISODE_RELATIVE_PATH = "episode"
internal const val LOCATION_RELATIVE_PATH = "location"
```

- [ ] **Step 3: Create the HttpClient factory**

Create `…/remote/HttpClientFactory.kt`:

```kotlin
package pl.mankevich.remotektorfit.remote

import io.ktor.client.HttpClient
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

// No expect/actual: HttpClient { } resolves the single engine on each platform's classpath
// (OkHttp on android/desktop, Darwin on iOS). expectSuccess is left at its default (false) so a
// 404 body is deserialized rather than thrown — the list wire DTOs default to empty (see RnmApiImpl).
fun createHttpClient(): HttpClient = HttpClient {
    install(ContentNegotiation) {
        json(
            Json {
                ignoreUnknownKeys = true
                isLenient = true
            }
        )
    }
    install(Logging) {
        level = LogLevel.INFO
    }
}
```

- [ ] **Step 4: Create the URL→id/page helpers**

Create `…/remote/IdFromUrlExt.kt` (pure; mirrors `remote_retrofit`'s `IdFromUrlExt` + `InfoResponseMapperExt`):

```kotlin
package pl.mankevich.remotektorfit.remote

// "https://rickandmortyapi.com/api/location/20" -> 20
fun String?.obtainId(): Int? {
    if (this.isNullOrBlank()) return null
    return this.substringAfterLast('/').toInt()
}

// "https://rickandmortyapi.com/api/character?page=2" -> 2
fun String?.obtainPage(): Int? {
    if (this.isNullOrBlank()) return null
    return this
        .substringAfterLast("page=")
        .substringBefore("&")
        .toInt()
}
```

- [ ] **Step 5: Create the `InfoDto` wire type**

Create `…/remote/dto/InfoDto.kt`:

```kotlin
package pl.mankevich.remotektorfit.remote.dto

import kotlinx.serialization.Serializable

// All fields defaulted so a 404 error body ({"error": "..."}) deserializes to a zeroed Info.
@Serializable
data class InfoKtorResponse(
    val count: Int = 0,
    val pages: Int = 0,
    val next: String? = null,
    val prev: String? = null,
)
```

- [ ] **Step 6: Create the character wire DTOs**

Create `…/remote/dto/CharacterDtos.kt`:

```kotlin
package pl.mankevich.remotektorfit.remote.dto

import kotlinx.serialization.Serializable

// List wrapper fully defaulted: a 404 body deserializes to info=zeroed, results=empty (404 -> empty).
@Serializable
data class CharactersListKtorResponse(
    val info: InfoKtorResponse = InfoKtorResponse(),
    val results: List<CharacterKtorResponse> = emptyList(),
)

// `id` is required (no default) so a single-character 404 throws (matches remote_retrofit, which
// does not catch 404 on single fetches). Remaining fields defaulted for robustness.
@Serializable
data class CharacterKtorResponse(
    val id: Int,
    val name: String = "",
    val status: String = "",
    val species: String = "",
    val type: String = "",
    val gender: String = "",
    val origin: LocationShortKtorResponse = LocationShortKtorResponse(),
    val location: LocationShortKtorResponse = LocationShortKtorResponse(),
    val image: String = "",
    val episode: List<String> = emptyList(),
)

@Serializable
data class LocationShortKtorResponse(
    val name: String = "",
    val url: String = "",
)
```

- [ ] **Step 7: Create the episode wire DTOs**

Create `…/remote/dto/EpisodeDtos.kt`:

```kotlin
package pl.mankevich.remotektorfit.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class EpisodesListKtorResponse(
    val info: InfoKtorResponse = InfoKtorResponse(),
    val results: List<EpisodeKtorResponse> = emptyList(),
)

@Serializable
data class EpisodeKtorResponse(
    val id: Int,
    val name: String = "",
    @SerialName("air_date") val airDate: String = "",
    val episode: String = "",
    val characters: List<String> = emptyList(),
)
```

- [ ] **Step 8: Create the location wire DTOs**

Create `…/remote/dto/LocationDtos.kt`:

```kotlin
package pl.mankevich.remotektorfit.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class LocationsListKtorResponse(
    val info: InfoKtorResponse = InfoKtorResponse(),
    val results: List<LocationKtorResponse> = emptyList(),
)

@Serializable
data class LocationKtorResponse(
    val id: Int,
    val name: String = "",
    val type: String = "",
    val dimension: String = "",
    val residents: List<String> = emptyList(),
)
```

- [ ] **Step 9: Verify it compiles for common + desktop**

Run: `./gradlew.bat :remote_ktorfit:compileKotlinDesktop -Pstack=kmp`
Expected: BUILD SUCCESSFUL. (Confirms the Ktor deps resolve, the serialization plugin generates serializers, and the module is included under the kmp stack.)

- [ ] **Step 10: Commit**

```bash
git add sources/base/remote_ktorfit
git commit -m "feat(remote_ktorfit): add KMP foundation — Ktor client, helpers, wire DTOs"
```

---

## Task 4: Implement the Ktor API and `remote_api` impls

The logic half: the internal Ktor API, its plain-Ktor implementation, the three `remote_api` impls with wire→contract mappers, and a DI-agnostic `NetworkProvider`.

**Files:**
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/remote/RnmApi.kt`
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/remote/RnmApiImpl.kt`
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/api/CharacterApiImpl.kt`
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/api/EpisodeApiImpl.kt`
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/api/LocationApiImpl.kt`
- Create: `sources/base/remote_ktorfit/src/commonMain/kotlin/pl/mankevich/remotektorfit/di/KtorNetworkProvider.kt`

- [ ] **Step 1: Create the internal Ktor API interface**

Create `…/remote/RnmApi.kt` (same method shape as `remote_retrofit`'s `RnmApi`):

```kotlin
package pl.mankevich.remotektorfit.remote

import pl.mankevich.remotektorfit.remote.dto.CharacterKtorResponse
import pl.mankevich.remotektorfit.remote.dto.CharactersListKtorResponse
import pl.mankevich.remotektorfit.remote.dto.EpisodeKtorResponse
import pl.mankevich.remotektorfit.remote.dto.EpisodesListKtorResponse
import pl.mankevich.remotektorfit.remote.dto.LocationKtorResponse
import pl.mankevich.remotektorfit.remote.dto.LocationsListKtorResponse

interface RnmApi {

    suspend fun fetchAllCharacters(
        page: Int = 1,
        name: String = "",
        status: String = "",
        species: String = "",
        type: String = "",
        gender: String = "",
    ): CharactersListKtorResponse

    suspend fun fetchAllLocations(
        page: Int = 1,
        name: String = "",
        type: String = "",
        dimension: String = "",
    ): LocationsListKtorResponse

    suspend fun fetchAllEpisodes(
        page: Int = 1,
        name: String = "",
        episode: String = "",
    ): EpisodesListKtorResponse

    suspend fun fetchMultipleCharacters(ids: List<Int>): List<CharacterKtorResponse>

    suspend fun fetchMultipleEpisodes(ids: List<Int>): List<EpisodeKtorResponse>

    suspend fun fetchSingleLocation(id: Int): LocationKtorResponse

    suspend fun fetchSingleCharacter(id: Int): CharacterKtorResponse

    suspend fun fetchSingleEpisode(id: Int): EpisodeKtorResponse
}
```

- [ ] **Step 2: Create the plain-Ktor implementation**

Create `…/remote/RnmApiImpl.kt`:

```kotlin
package pl.mankevich.remotektorfit.remote

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import pl.mankevich.remotektorfit.remote.dto.CharacterKtorResponse
import pl.mankevich.remotektorfit.remote.dto.CharactersListKtorResponse
import pl.mankevich.remotektorfit.remote.dto.EpisodeKtorResponse
import pl.mankevich.remotektorfit.remote.dto.EpisodesListKtorResponse
import pl.mankevich.remotektorfit.remote.dto.LocationKtorResponse
import pl.mankevich.remotektorfit.remote.dto.LocationsListKtorResponse

private const val CHARACTER_URL = "$API_URL/$CHARACTER_RELATIVE_PATH"
private const val EPISODE_URL = "$API_URL/$EPISODE_RELATIVE_PATH"
private const val LOCATION_URL = "$API_URL/$LOCATION_RELATIVE_PATH"

// Plain Ktor implementation of RnmApi. The R&M API returns 404 for an empty filter result; with
// expectSuccess=false (default) + lenient JSON + fully-defaulted list DTOs, that body deserializes
// to an empty list instead of throwing — replacing remote_retrofit's explicit `catch (404)`.
class RnmApiImpl(
    private val client: HttpClient,
) : RnmApi {

    override suspend fun fetchAllCharacters(
        page: Int, name: String, status: String, species: String, type: String, gender: String,
    ): CharactersListKtorResponse = client.get(CHARACTER_URL) {
        parameter("page", page)
        if (name.isNotEmpty()) parameter("name", name)
        if (status.isNotEmpty()) parameter("status", status)
        if (species.isNotEmpty()) parameter("species", species)
        if (type.isNotEmpty()) parameter("type", type)
        if (gender.isNotEmpty()) parameter("gender", gender)
    }.body()

    override suspend fun fetchAllLocations(
        page: Int, name: String, type: String, dimension: String,
    ): LocationsListKtorResponse = client.get(LOCATION_URL) {
        parameter("page", page)
        if (name.isNotEmpty()) parameter("name", name)
        if (type.isNotEmpty()) parameter("type", type)
        if (dimension.isNotEmpty()) parameter("dimension", dimension)
    }.body()

    override suspend fun fetchAllEpisodes(
        page: Int, name: String, episode: String,
    ): EpisodesListKtorResponse = client.get(EPISODE_URL) {
        parameter("page", page)
        if (name.isNotEmpty()) parameter("name", name)
        if (episode.isNotEmpty()) parameter("episode", episode)
    }.body()

    override suspend fun fetchMultipleCharacters(ids: List<Int>): List<CharacterKtorResponse> =
        client.get("$CHARACTER_URL/${ids.joinToString(",")}").body()

    override suspend fun fetchMultipleEpisodes(ids: List<Int>): List<EpisodeKtorResponse> =
        client.get("$EPISODE_URL/${ids.joinToString(",")}").body()

    override suspend fun fetchSingleLocation(id: Int): LocationKtorResponse =
        client.get("$LOCATION_URL/$id").body()

    override suspend fun fetchSingleCharacter(id: Int): CharacterKtorResponse =
        client.get("$CHARACTER_URL/$id").body()

    override suspend fun fetchSingleEpisode(id: Int): EpisodeKtorResponse =
        client.get("$EPISODE_URL/$id").body()
}
```

- [ ] **Step 3: Create `CharacterApiImpl`**

Create `…/api/CharacterApiImpl.kt`:

```kotlin
package pl.mankevich.remotektorfit.api

import pl.mankevich.remoteapi.api.CharacterApi
import pl.mankevich.remoteapi.query.CharacterFilterQuery
import pl.mankevich.remoteapi.response.CharacterResponse
import pl.mankevich.remoteapi.response.CharactersListResponse
import pl.mankevich.remoteapi.response.InfoResponse
import pl.mankevich.remoteapi.response.LocationShortResponse
import pl.mankevich.remotektorfit.remote.RnmApi
import pl.mankevich.remotektorfit.remote.dto.CharacterKtorResponse
import pl.mankevich.remotektorfit.remote.dto.CharactersListKtorResponse
import pl.mankevich.remotektorfit.remote.dto.InfoKtorResponse
import pl.mankevich.remotektorfit.remote.dto.LocationShortKtorResponse
import pl.mankevich.remotektorfit.remote.obtainId
import pl.mankevich.remotektorfit.remote.obtainPage

// DI-agnostic: plain constructor, no @Inject (ADR 007 §3). Wiring lives in di_kotlininject (Plan 07).
class CharacterApiImpl(
    private val rnmApi: RnmApi,
) : CharacterApi {

    override suspend fun fetchCharacterById(id: Int): CharacterResponse =
        rnmApi.fetchSingleCharacter(id).mapToResponse()

    override suspend fun fetchCharactersByIds(ids: List<Int>): List<CharacterResponse> =
        rnmApi.fetchMultipleCharacters(ids).map { it.mapToResponse() }

    override suspend fun fetchCharactersList(
        page: Int,
        filter: CharacterFilterQuery,
    ): CharactersListResponse = rnmApi.fetchAllCharacters(
        page = page,
        name = filter.name,
        status = filter.status,
        species = filter.species,
        type = filter.type,
        gender = filter.gender,
    ).mapToResponse()
}

internal fun InfoKtorResponse.mapToResponse() = InfoResponse(
    count = count,
    pages = pages,
    next = next.obtainPage(),
    prev = prev.obtainPage(),
)

private fun CharactersListKtorResponse.mapToResponse() = CharactersListResponse(
    info = info.mapToResponse(),
    charactersResponse = results.map { it.mapToResponse() },
)

private fun CharacterKtorResponse.mapToResponse() = CharacterResponse(
    id = id,
    name = name,
    status = status,
    species = species,
    type = type,
    gender = gender,
    origin = origin.mapToResponse(),
    location = location.mapToResponse(),
    image = image,
    episodeIds = episode.map { it.obtainId()!! },
)

private fun LocationShortKtorResponse.mapToResponse() = LocationShortResponse(
    id = url.obtainId(),
    name = name,
)
```

- [ ] **Step 4: Create `EpisodeApiImpl`**

Create `…/api/EpisodeApiImpl.kt`:

```kotlin
package pl.mankevich.remotektorfit.api

import pl.mankevich.remoteapi.api.EpisodeApi
import pl.mankevich.remoteapi.query.EpisodeFilterQuery
import pl.mankevich.remoteapi.response.EpisodeResponse
import pl.mankevich.remoteapi.response.EpisodesListResponse
import pl.mankevich.remotektorfit.remote.RnmApi
import pl.mankevich.remotektorfit.remote.dto.EpisodeKtorResponse
import pl.mankevich.remotektorfit.remote.dto.EpisodesListKtorResponse
import pl.mankevich.remotektorfit.remote.obtainId

class EpisodeApiImpl(
    private val rnmApi: RnmApi,
) : EpisodeApi {

    override suspend fun fetchEpisodeById(id: Int): EpisodeResponse =
        rnmApi.fetchSingleEpisode(id).mapToResponse()

    override suspend fun fetchEpisodesByIds(ids: List<Int>): List<EpisodeResponse> =
        rnmApi.fetchMultipleEpisodes(ids).map { it.mapToResponse() }

    override suspend fun fetchEpisodesList(
        page: Int,
        filter: EpisodeFilterQuery,
    ): EpisodesListResponse = rnmApi.fetchAllEpisodes(
        page = page,
        name = filter.name,
        episode = filter.episode,
    ).mapToResponse()
}

private fun EpisodesListKtorResponse.mapToResponse() = EpisodesListResponse(
    info = info.mapToResponse(),
    episodesResponse = results.map { it.mapToResponse() },
)

private fun EpisodeKtorResponse.mapToResponse() = EpisodeResponse(
    id = id,
    name = name,
    airDate = airDate,
    episode = episode,
    characterIds = characters.map { it.obtainId()!! },
)
```

- [ ] **Step 5: Create `LocationApiImpl`**

Create `…/api/LocationApiImpl.kt`:

```kotlin
package pl.mankevich.remotektorfit.api

import pl.mankevich.remoteapi.api.LocationApi
import pl.mankevich.remoteapi.query.LocationFilterQuery
import pl.mankevich.remoteapi.response.LocationResponse
import pl.mankevich.remoteapi.response.LocationsListResponse
import pl.mankevich.remotektorfit.remote.RnmApi
import pl.mankevich.remotektorfit.remote.dto.LocationKtorResponse
import pl.mankevich.remotektorfit.remote.dto.LocationsListKtorResponse
import pl.mankevich.remotektorfit.remote.obtainId

class LocationApiImpl(
    private val rnmApi: RnmApi,
) : LocationApi {

    override suspend fun fetchLocationById(id: Int): LocationResponse =
        rnmApi.fetchSingleLocation(id).mapToResponse()

    override suspend fun fetchLocationsList(
        page: Int,
        filter: LocationFilterQuery,
    ): LocationsListResponse = rnmApi.fetchAllLocations(
        page = page,
        name = filter.name,
        type = filter.type,
        dimension = filter.dimension,
    ).mapToResponse()
}

private fun LocationsListKtorResponse.mapToResponse() = LocationsListResponse(
    info = info.mapToResponse(),
    locationsResponse = results.map { it.mapToResponse() },
)

private fun LocationKtorResponse.mapToResponse() = LocationResponse(
    id = id,
    name = name,
    type = type,
    dimension = dimension,
    residentIds = residents.map { it.obtainId()!! },
)
```

(`InfoKtorResponse.mapToResponse()` is defined once in `CharacterApiImpl.kt` as `internal` and reused here.)

- [ ] **Step 6: Create the DI-agnostic `NetworkProvider`**

Create `…/di/KtorNetworkProvider.kt`:

```kotlin
package pl.mankevich.remotektorfit.di

import io.ktor.client.HttpClient
import pl.mankevich.remoteapi.api.CharacterApi
import pl.mankevich.remoteapi.api.EpisodeApi
import pl.mankevich.remoteapi.api.LocationApi
import pl.mankevich.remoteapi.di.NetworkProvider
import pl.mankevich.remotektorfit.api.CharacterApiImpl
import pl.mankevich.remotektorfit.api.EpisodeApiImpl
import pl.mankevich.remotektorfit.api.LocationApiImpl
import pl.mankevich.remotektorfit.remote.RnmApiImpl
import pl.mankevich.remotektorfit.remote.createHttpClient

// Plain NetworkProvider impl. DI-agnostic (no Dagger/kotlin-inject): the kotlin-inject graph in
// Plan 07 will provide these via @Provides instead of this hand-built factory.
class KtorNetworkProvider(
    private val characterApi: CharacterApi,
    private val episodeApi: EpisodeApi,
    private val locationApi: LocationApi,
) : NetworkProvider {

    override fun provideCharacterApi(): CharacterApi = characterApi

    override fun provideEpisodeApi(): EpisodeApi = episodeApi

    override fun provideLocationApi(): LocationApi = locationApi
}

fun createKtorNetworkProvider(httpClient: HttpClient = createHttpClient()): NetworkProvider {
    val rnmApi = RnmApiImpl(httpClient)
    return KtorNetworkProvider(
        characterApi = CharacterApiImpl(rnmApi),
        episodeApi = EpisodeApiImpl(rnmApi),
        locationApi = LocationApiImpl(rnmApi),
    )
}
```

- [ ] **Step 7: Verify it compiles for common + desktop + the android variant**

Run, expecting BUILD SUCCESSFUL for both:

```
./gradlew.bat :remote_ktorfit:compileKotlinDesktop -Pstack=kmp
./gradlew.bat :remote_ktorfit:compileDebugKotlinAndroid -Pstack=kmp
```

(Desktop validates commonMain + the OkHttp desktop engine; the android compile validates the OkHttp android source set.)

- [ ] **Step 8: Commit**

```bash
git add sources/base/remote_ktorfit
git commit -m "feat(remote_ktorfit): implement Ktor RnmApi, remote_api impls, NetworkProvider"
```

---

## Task 5: Add a MockEngine test for the Ktor API path

Proves the whole common path without the network: JSON → `@Serializable` DTOs → wire→contract mappers (url→id, `next` page parse) and the 404→empty behavior. Uses Ktor's `MockEngine`.

**Files:**
- Create: `sources/base/remote_ktorfit/src/commonTest/kotlin/pl/mankevich/remotektorfit/api/CharacterApiImplTest.kt`

- [ ] **Step 1: Write the test**

Create `…/src/commonTest/kotlin/pl/mankevich/remotektorfit/api/CharacterApiImplTest.kt`:

```kotlin
package pl.mankevich.remotektorfit.api

import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import pl.mankevich.remoteapi.query.CharacterFilterQuery
import pl.mankevich.remotektorfit.remote.RnmApiImpl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CharacterApiImplTest {

    private fun characterApi(status: HttpStatusCode, body: String): CharacterApiImpl {
        val engine = MockEngine {
            respond(
                content = body,
                status = status,
                headers = headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
            )
        }
        val client = HttpClient(engine) {
            install(ContentNegotiation) {
                json(Json { ignoreUnknownKeys = true; isLenient = true })
            }
        }
        return CharacterApiImpl(RnmApiImpl(client))
    }

    @Test
    fun fetchCharactersList_parses_results_and_maps_urls_to_ids() = runTest {
        val json = """
            {
              "info": { "count": 1, "pages": 2, "next": "https://rickandmortyapi.com/api/character?page=2", "prev": null },
              "results": [
                {
                  "id": 1, "name": "Rick Sanchez", "status": "Alive", "species": "Human",
                  "type": "", "gender": "Male",
                  "origin": { "name": "Earth", "url": "https://rickandmortyapi.com/api/location/1" },
                  "location": { "name": "Earth", "url": "https://rickandmortyapi.com/api/location/20" },
                  "image": "img.jpeg",
                  "episode": [
                    "https://rickandmortyapi.com/api/episode/1",
                    "https://rickandmortyapi.com/api/episode/2"
                  ]
                }
              ]
            }
        """.trimIndent()

        val result = characterApi(HttpStatusCode.OK, json)
            .fetchCharactersList(page = 1, filter = CharacterFilterQuery())

        assertEquals(1, result.info.count)
        assertEquals(2, result.info.next)            // page number extracted from the next url
        assertEquals(null, result.info.prev)
        assertEquals(1, result.charactersResponse.size)
        val rick = result.charactersResponse.first()
        assertEquals("Rick Sanchez", rick.name)
        assertEquals(1, rick.origin.id)              // location url -> id
        assertEquals(20, rick.location.id)
        assertEquals(listOf(1, 2), rick.episodeIds)  // episode urls -> ids
    }

    @Test
    fun fetchCharactersList_returns_empty_on_404() = runTest {
        val notFoundBody = """{ "error": "There is nothing here" }"""

        val result = characterApi(HttpStatusCode.NotFound, notFoundBody)
            .fetchCharactersList(page = 1, filter = CharacterFilterQuery(name = "zzz"))

        assertTrue(result.charactersResponse.isEmpty())
        assertEquals(0, result.info.count)
        assertEquals(null, result.info.next)
    }
}
```

- [ ] **Step 2: Run the test on the desktop target**

Run: `./gradlew.bat :remote_ktorfit:desktopTest -Pstack=kmp`
Expected: BUILD SUCCESSFUL; 2 tests pass.

- [ ] **Step 3: Commit**

```bash
git add sources/base/remote_ktorfit/src/commonTest
git commit -m "test(remote_ktorfit): MockEngine test for parsing, url->id mapping, 404->empty"
```

---

## Task 6: Prove both stacks coexist

The default legacy app must still assemble (with `remote_retrofit`, without `remote_ktorfit`), and the kmp module must build/test in isolation.

**Files:** none (verification only).

- [ ] **Step 1: Legacy app still assembles (default stack)**

Run: `./gradlew.bat :app:assembleDebug`
Expected: BUILD SUCCESSFUL; APK at `app/build/outputs/apk/debug/app-debug.apk`. (`remote_ktorfit` is excluded under `stack=legacy`; the app is wired to `remote_retrofit` exactly as before.)

- [ ] **Step 2: KMP module builds and tests under the kmp stack**

Run, expecting BUILD SUCCESSFUL / passing tests:

```
./gradlew.bat :remote_ktorfit:desktopTest -Pstack=kmp
```

(`:app` is intentionally not built under `stack=kmp` — see "Verification model" above; its stack-aware wiring lands in Plan 08.)

- [ ] **Step 3: Confirm the legacy module is untouched**

Run: `git log --oneline -- sources/base/remote_retrofit`
Expected: no new commits from this plan touch `remote_retrofit` (it is the unchanged control arm).

---

## Done criteria for Plan 03

- [ ] `./gradlew.bat :app:assembleDebug` → BUILD SUCCESSFUL (legacy app intact, uses `remote_retrofit`).
- [ ] `./gradlew.bat :remote_ktorfit:compileKotlinDesktop -Pstack=kmp` → BUILD SUCCESSFUL.
- [ ] `./gradlew.bat :remote_ktorfit:compileDebugKotlinAndroid -Pstack=kmp` → BUILD SUCCESSFUL.
- [ ] `./gradlew.bat :remote_ktorfit:desktopTest -Pstack=kmp` → 2 tests pass.
- [ ] `-Pstack` switch exists: default `legacy` reproduces today's build; `kmp` excludes `remote_retrofit` and includes `remote_ktorfit`.
- [ ] `remote_ktorfit` implements `remote_api` with `@Serializable` wire DTOs, plain-constructor impls (no DI annotations), and a plain `NetworkProvider`.
- [ ] `remote_retrofit` is unchanged.

Next: **Plan 04** migrates `core`/`data`/`domain` to KMP, strips DI annotations from impls, and adds the `expect/actual` seams for logging (`android.util.Log`) and connectivity (`java.net.Socket`). After Plan 04, `remote_ktorfit`'s `Endpoints.kt` can delegate to `core`'s shared constants instead of its local copy.
