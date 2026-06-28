# KMP Migration — Plan 07d: `di_kotlininject` — the multiplatform DI graph

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the kmp-stack wiring module `di_kotlininject` — a kotlin-inject graph that mirrors `di_dagger` (the layer chain → `FeatureEntries` + the ViewModel factory + `DependenciesProvider`), constructs Room via a `PlatformContext` seam, and gets the network layer from `remote_ktorfit`'s `createKtorNetworkProvider`. It must **metadata-compile and desktop-compile green** (kotlin-inject is compile-time validated, so a green `compileKotlinDesktop` proves the whole graph resolves) and pass a desktop runtime test that builds the component and reads `featureEntries`. It is wired into an actual app entry only at **Plan 08**.

**Architecture:** Last of four Plan-07 sub-plans (07a `di_dagger` ✅ → 07b navigation→`commonMain` ✅ → 07c feature de-annotation ✅ → **07d `di_kotlininject`**). ADR [007](../decisions/007-kmp-migration.md) §3 mandates two wiring modules; 07a built the legacy one, this builds the kmp one. The `spike/` (see `spike/README.md`) is a **compiling** proof of this exact stack on Desktop and supplies four findings that this plan obeys verbatim — most importantly **#2: "kotlin-inject forbids a child component repeating the parent's scope."** To sidestep that entirely, `di_kotlininject` uses a **single `@AppScope` component** (no cross-component `@Component` dependencies, so no parent/child scope to clash), assembled from kotlin-inject *module interfaces* (`@Provides` in default interface methods) — one per layer, mirroring `di_dagger`'s `@Module`s. Because 07c de-annotated every impl/feature class to plain constructors, this module only *wires*; it imports no feature/impl internals beyond their public constructors. **kotlin-inject-anvil is deliberately NOT used here** — per ADR §3 and the spike's out-of-scope note, anvil's `@ContributesBinding` decentralisation is a *post-legacy-retirement* step (it pushes wiring back into feature modules once `stack=legacy` is deleted); during coexistence the centralised single-component shape matches `di_dagger`.

**Tech Stack:** Gradle 8.12, Kotlin 2.1.10 (multiplatform), KSP1 `2.1.10-1.0.31`, **kotlin-inject 0.7.2** (`me.tatarka.inject`, spike-proven on this toolchain), Room 2.7 KMP (`BundledSQLiteDriver`), Ktor 3.0.3 (via `remote_ktorfit`), `org.jetbrains.androidx.lifecycle` 2.8.4. Built only under `-Pstack=kmp` (`di_kotlininject` is a kmp-only module). The legacy app (`-Pstack=legacy`, the default) is unaffected — `di_kotlininject` is not on its classpath.

## Global Constraints

- **`di_kotlininject` is kmp-only; all its gates run with `-Pstack=kmp`.** Under the default `legacy` stack the module is excluded (Task 1), so `./gradlew.bat :app:assembleDebug` (legacy) keeps working untouched and is *not* a gate for this plan.
- **kotlin-inject is compile-time validated.** A green `./gradlew.bat :di_kotlininject:compileKotlinDesktop -Pstack=kmp` proves every binding in the graph resolves — treat it as the equivalent of Dagger's `assembleDebug` graph check. The metadata compile (`compileCommonMainKotlinMetadata`) additionally proves `commonMain` is Android-free.
- **No anvil.** Use plain kotlin-inject (`@Component`/`@Provides`/`@IntoMap`/`@Scope`). Do not add `@ContributesBinding`/`@ContributesTo` — that decentralisation waits until `stack=legacy` is retired (ADR §3).
- **Single component, single scope.** One `@AppScope` `@Component`; no `@Component`-parameter child graphs (spike finding #2). Singletons via `@AppScope` on the provider.
- **Reuse, don't reimplement.** Network comes from `remote_ktorfit`'s `createKtorNetworkProvider`/`createHttpClient`; repos/use-cases are constructed exactly as `di_dagger`'s `DataModule`/`DomainModule` do (the impls are identical plain-constructor classes); `FeatureEntries` is naturally `KClass`-keyed (kotlin-inject supports `KClass` map keys — no `Class`→`KClass` bridge, unlike Dagger).
- **iOS configures but does not compile on Windows.** `iosMain` actuals are written (so the source structure is real) but only `desktop` + `android` leaf-compile here; iOS compiles on CI/macOS (Plan 09). `commonMain` must stay free of `printStackTrace()`-style JVM-isms ([TECH-DEBT #8](../TECH-DEBT.md) is in `core`/`data`, not this module).

---

## Design overview

`di_kotlininject` provides, in one `@AppScope` component assembled from five module interfaces:

| Module interface | Mirrors `di_dagger` | Provides |
|---|---|---|
| `StorageKiModule` | `RoomModule` | `RnmDatabase` (via `PlatformContext` seam), the four DAOs, `Transaction` |
| `NetworkKiModule` | `NetworkRetrofitComponent` → here Ktor | `HttpClient`, `NetworkProvider` (`createKtorNetworkProvider`), the three `*Api` |
| `DataKiModule` | `DataModule` | `NetworkManager`, the three `*Repository` (identical construction) |
| `DomainKiModule` | `DomainModule` | the nine `Load…UseCase` |
| `FeatureKiModule` | the six `*EntryModule` + `*ViewModelModule` | `@IntoMap` entries + VM factories, then `FeatureEntries` + `ViewModelFactory` |

`RnmKmpComponent : DependenciesProvider` exposes `featureEntries`, `getViewModelFactory()`, and the nine `DomainProvider` accessors — all generated by kotlin-inject from the modules' `@Provides`. The platform seam is `expect class PlatformContext` (android wraps `Context`; desktop/iOS empty) + `expect fun rnmDatabaseBuilder(PlatformContext): RoomDatabase.Builder<RnmDatabase>`.

**Risk register (each gated with STOP-and-report):**
1. **`@Provides` in interface default methods** — the documented kotlin-inject "component interface" pattern; if KSP rejects it, the fallback is to inline all `@Provides` into the component body (single big class). Gated at Task 3.
2. **Room 2.7 KMP transaction API** (`useWriterConnection`/`immediateTransaction`) — the only API whose exact symbols I cannot verify offline. The `Transaction` contract (`suspend <R> invoke(block)`) is fixed; the impl may need adjustment to the installed Room version. Gated at Task 2.
3. **iOS-only later** — not a 07d gate.

---

## File structure (Plan 07d)

**Build wiring:**
- Modify: `gradle/libs.versions.toml` (kotlin-inject)
- Create: `build-logic/src/main/java/scripts/kotlininject-convention.gradle.kts`
- Modify: `build-logic/build.gradle.kts` is **not** needed (no new gradle-plugin classpath dep; KSP is already there)
- Modify: `build-logic/src/main/java/extensions/Stack.kt`, `settings.gradle.kts`

**Module `di_kotlininject` (`sources/base/di_kotlininject/`):**
- Create: `build.gradle.kts`
- Create (commonMain): `di/AppScope.kt`, `di/PlatformContext.kt` (expect), `di/RnmDatabaseBuilder.kt` (expect), `viewmodel/KotlinInjectViewModelFactory.kt`, the five `di/*KiModule.kt`, `di/RnmKmpComponent.kt`
- Create (androidMain/desktopMain/iosMain): `di/PlatformContext.<platform>.kt` + `di/RnmDatabaseBuilder.<platform>.kt` actuals
- Create (desktopTest): `di/RnmKmpComponentTest.kt`

---

## Task 1: Catalog, convention plugin, and module registration

**Files:**
- Modify: `gradle/libs.versions.toml`
- Create: `build-logic/src/main/java/scripts/kotlininject-convention.gradle.kts`
- Modify: `build-logic/src/main/java/extensions/Stack.kt`, `settings.gradle.kts`

- [ ] **Step 1: Add the kotlin-inject catalog entries**

In `gradle/libs.versions.toml`, under `[versions]`:

```toml
kotlinInject = "0.7.2"   # me.tatarka.inject — spike-proven on Kotlin 2.1.10 / KSP 1.0.31
```

Under `[libraries]`:

```toml
kotlinInject-runtime = { module = "me.tatarka.inject:kotlin-inject-runtime", version.ref = "kotlinInject" }
kotlinInject-compiler = { module = "me.tatarka.inject:kotlin-inject-compiler-ksp", version.ref = "kotlinInject" }
```

- [ ] **Step 2: Create the kotlin-inject convention plugin**

Create `build-logic/src/main/java/scripts/kotlininject-convention.gradle.kts` (matches the spike's per-target KSP wiring — kotlin-inject generates the component impl in each leaf target, so KSP is added per built target, **not** to common metadata):

```kotlin
package scripts

import extensions.libs
import org.gradle.kotlin.dsl.dependencies

// Applied ONLY to di_kotlininject (and, post-legacy-retirement, any anvil-contributing module).
// kotlin-inject's KSP processor runs per target — the generated `Component::class.create()` is a
// per-platform artifact (spike finding #3). Applied on top of kmp-module-convention.
plugins {
    id("com.google.devtools.ksp")
}

dependencies {
    add("commonMainImplementation", libs.kotlinInject.runtime)
    add("kspAndroid", libs.kotlinInject.compiler)
    add("kspDesktop", libs.kotlinInject.compiler)
    add("kspIosX64", libs.kotlinInject.compiler)
    add("kspIosArm64", libs.kotlinInject.compiler)
    add("kspIosSimulatorArm64", libs.kotlinInject.compiler)
}
```

- [ ] **Step 3: Register `di_kotlininject` as kmp-only**

In `build-logic/src/main/java/extensions/Stack.kt`, add it to `KMP_ONLY_MODULES`:

```kotlin
val LEGACY_ONLY_MODULES = setOf("remote_retrofit", "di_dagger")
val KMP_ONLY_MODULES = setOf("remote_ktorfit", "di_kotlininject")
```

In `settings.gradle.kts`, add it to the legacy skip set so a `legacy` build never configures the kotlin-inject module:

```kotlin
val skipModules = if (stack == "kmp") setOf("remote_retrofit", "di_dagger") else setOf("remote_ktorfit", "di_kotlininject")
```

- [ ] **Step 4: Verify configuration on both stacks**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat help -q
./gradlew.bat help -q -Pstack=kmp
```

The first proves the legacy build still configures (and does **not** see `di_kotlininject`, which doesn't exist yet — harmless). The second proves the kmp stack configures with the new catalog + plugin available.

- [ ] **Step 5: Commit**

```bash
git add gradle/libs.versions.toml build-logic settings.gradle.kts
git commit -m "build: add kotlin-inject catalog + convention plugin; register di_kotlininject as kmp-only"
```

---

## Task 2: Scaffold `di_kotlininject` — platform seam, DB builder, scope, ViewModel factory

The platform-specific pieces and the helpers the graph needs, with all four source sets, so the seam compiles before the graph is wired.

**Files:** the `build.gradle.kts`, `AppScope`, `PlatformContext` (expect + 3 actuals), `RnmDatabaseBuilder` (expect + 3 actuals), `KotlinInjectViewModelFactory`.

**Interfaces:**
- Produces: `PlatformContext` (`expect`), `rnmDatabaseBuilder(PlatformContext): RoomDatabase.Builder<RnmDatabase>`, `AppScope`, `KotlinInjectViewModelFactory(map) : ViewModelFactory`.

- [ ] **Step 1: Create the module build file**

Create `sources/base/di_kotlininject/build.gradle.kts`:

```kotlin
plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kotlininject-convention")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core"))
            implementation(project(":core_ui"))
            implementation(project(":dependencies"))

            implementation(project(":data"))
            implementation(project(":data_api"))
            implementation(project(":domain"))
            implementation(project(":domain_api"))
            implementation(project(":database_room"))
            implementation(project(":database_api"))
            implementation(project(":remote_api"))
            implementation(project(":remote_ktorfit"))

            implementation(project(":characters_list"))
            implementation(project(":character_detail"))
            implementation(project(":episodes_list"))
            implementation(project(":episode_detail"))
            implementation(project(":locations_list"))
            implementation(project(":location_detail"))

            implementation(project(":characters_list_api"))
            implementation(project(":character_detail_api"))
            implementation(project(":episodes_list_api"))
            implementation(project(":episode_detail_api"))
            implementation(project(":locations_list_api"))
            implementation(project(":location_detail_api"))

            implementation(libs.lifecycle.viewmodel.mp)   // ViewModel, SavedStateHandle
            implementation(libs.androidx.room.runtime)    // Room.databaseBuilder in the actuals
            implementation(libs.ktor.client.core)         // HttpClient type in NetworkKiModule
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
```

(Unlike the six `*_api`, they are listed explicitly here because `di_kotlininject` references each feature's `*EntryImpl`/`*ViewModel` *and* each `*Entry`/`*Route`. No Compose plugin: this module declares no `@Composable`, exactly like `di_dagger`. `ktor-client-core` gives the `HttpClient` type for the `NetworkKiModule` signature; the engine is supplied by the app at Plan 08.)

- [ ] **Step 2: Create the scope marker**

Create `sources/base/di_kotlininject/src/commonMain/kotlin/pl/mankevich/dikotlininject/di/AppScope.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

import me.tatarka.inject.annotations.Scope

// Single scope for the whole kmp graph (spike finding #2: no child component may repeat a scope —
// avoided here by using ONE component, so one scope is correct and sufficient).
@Scope
annotation class AppScope
```

- [ ] **Step 3: Create the `PlatformContext` seam**

Create the `expect` in `commonMain/.../di/PlatformContext.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

// The platform handle the graph needs to build Room. android wraps Context; desktop/iOS need nothing
// (the file path is derived from the OS in the database-builder actual). This is the ADR 007 §4
// "PlatformProvider" seam, minimised to what 07d actually consumes.
expect class PlatformContext
```

Create `androidMain/.../di/PlatformContext.android.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

import android.content.Context

actual class PlatformContext(val context: Context)
```

Create `desktopMain/.../di/PlatformContext.desktop.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

actual class PlatformContext
```

Create `iosMain/.../di/PlatformContext.ios.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

actual class PlatformContext
```

- [ ] **Step 4: Create the per-platform Room builder**

Create the `expect` in `commonMain/.../di/RnmDatabaseBuilder.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

import androidx.room.RoomDatabase
import pl.mankevich.databaseroom.room.RnmDatabase

// Room's KMP builder is platform-shaped: android needs Context, desktop/iOS take a file path.
// Each actual returns a Builder; the common StorageKiModule finishes it with buildRnmDatabase(...).
expect fun rnmDatabaseBuilder(platformContext: PlatformContext): RoomDatabase.Builder<RnmDatabase>
```

Create `androidMain/.../di/RnmDatabaseBuilder.android.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

import androidx.room.Room
import androidx.room.RoomDatabase
import pl.mankevich.databaseroom.room.RnmDatabase

actual fun rnmDatabaseBuilder(platformContext: PlatformContext): RoomDatabase.Builder<RnmDatabase> {
    val context = platformContext.context
    val dbFile = context.getDatabasePath(RnmDatabase.DATABASE_NAME)
    return Room.databaseBuilder<RnmDatabase>(context, dbFile.absolutePath)
}
```

Create `desktopMain/.../di/RnmDatabaseBuilder.desktop.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

import androidx.room.Room
import androidx.room.RoomDatabase
import pl.mankevich.databaseroom.room.RnmDatabase
import java.io.File

actual fun rnmDatabaseBuilder(platformContext: PlatformContext): RoomDatabase.Builder<RnmDatabase> {
    val dbFile = File(System.getProperty("java.io.tmpdir"), RnmDatabase.DATABASE_NAME)
    return Room.databaseBuilder<RnmDatabase>(name = dbFile.absolutePath)
}
```

Create `iosMain/.../di/RnmDatabaseBuilder.ios.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

import androidx.room.Room
import androidx.room.RoomDatabase
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSUserDomainMask
import pl.mankevich.databaseroom.room.RnmDatabase

@OptIn(ExperimentalForeignApi::class)
actual fun rnmDatabaseBuilder(platformContext: PlatformContext): RoomDatabase.Builder<RnmDatabase> {
    val documents = NSFileManager.defaultManager.URLForDirectory(
        directory = NSDocumentDirectory,
        inDomain = NSUserDomainMask,
        appropriateForURL = null,
        create = false,
        error = null,
    )
    val path = requireNotNull(documents?.path) + "/" + RnmDatabase.DATABASE_NAME
    return Room.databaseBuilder<RnmDatabase>(name = path)
}
```

(The iOS file is written for structural completeness; it compiles on CI/macOS only, per the Global Constraints.)

- [ ] **Step 5: Create the kmp `ViewModelFactory`**

Create `commonMain/.../viewmodel/KotlinInjectViewModelFactory.kt`:

```kotlin
package pl.mankevich.dikotlininject.viewmodel

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.ViewModelFactory
import kotlin.reflect.KClass

// kmp counterpart of di_dagger's DaggerViewModelFactory. The map is naturally KClass-keyed
// (kotlin-inject supports KClass map keys), so lookup is direct — no .java conversion (07b).
class KotlinInjectViewModelFactory(
    private val assistedFactories: Map<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>>,
) : ViewModelFactory {

    @Suppress("UNCHECKED_CAST")
    override fun <VM : ViewModel> create(modelClass: KClass<VM>, handle: SavedStateHandle): VM {
        val factory = assistedFactories[modelClass]
            ?: throw IllegalArgumentException("Unknown model class $modelClass")
        return factory.create(handle) as VM
    }
}
```

- [ ] **Step 6: Metadata + desktop compile gate**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :di_kotlininject:compileCommonMainKotlinMetadata -Pstack=kmp
./gradlew.bat :di_kotlininject:compileKotlinDesktop -Pstack=kmp
```

The metadata compile proves the `expect`/`actual` seam + the factory are Android-free in `commonMain`; the desktop compile proves the desktop actuals build. **If the desktop compile fails on `Room.databaseBuilder<RnmDatabase>(name = …)`,** confirm the Room KMP no-Context builder overload exists in the installed Room version (Plan 05 used it for the desktop runtime test, so it should). No kotlin-inject code exists yet, so KSP is a no-op here.

- [ ] **Step 7: Commit**

```bash
git add sources/base/di_kotlininject
git commit -m "feat(di_kotlininject): scaffold module + PlatformContext/Room-builder seam + KotlinInjectViewModelFactory"
```

---

## Task 3: Wire the graph for one feature end-to-end (`characters_list`)

Per the per-module checklist ("start by porting one feature end-to-end before doing all six") and the spike's single-vertical approach. This lands the four layer modules + the `characters_list` slice + the component, and proves it with kotlin-inject's compile-time validation and a desktop runtime test.

**Files:** the five `*KiModule.kt` (Feature module with one feature) + `RnmKmpComponent.kt`.

**Interfaces:**
- Consumes: `createHttpClient`/`createKtorNetworkProvider` (`remote_ktorfit`), `*DaoImpl`/`RnmDatabase` (`database_room`), `*RepositoryImpl` + paging creators (`data`), `Load…UseCaseImpl` (`domain`), `CharactersListViewModel`/`CharactersListEntryImpl` (`characters_list`), the `core_ui` SPI.
- Produces: `RnmKmpComponent : DependenciesProvider` with `RnmKmpComponent::class.create(PlatformContext)`.

- [ ] **Step 1: `StorageKiModule` (mirrors `RoomModule`)**

Create `commonMain/.../di/StorageKiModule.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import kotlinx.coroutines.Dispatchers
import me.tatarka.inject.annotations.Provides
import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.databaseroom.dao.CharacterDaoImpl
import pl.mankevich.databaseroom.dao.EpisodeDaoImpl
import pl.mankevich.databaseroom.dao.LocationDaoImpl
import pl.mankevich.databaseroom.dao.RelationsDaoImpl
import pl.mankevich.databaseroom.room.RnmDatabase
import pl.mankevich.databaseroom.room.buildRnmDatabase

interface StorageKiModule {

    @Provides
    @AppScope
    fun database(platformContext: PlatformContext): RnmDatabase =
        rnmDatabaseBuilder(platformContext).buildRnmDatabase(Dispatchers.IO)

    @Provides
    @AppScope
    fun characterDao(db: RnmDatabase): CharacterDao =
        CharacterDaoImpl(db.getCharacterDao(), db.getCharacterPageKeyDao())

    @Provides
    @AppScope
    fun episodeDao(db: RnmDatabase): EpisodeDao =
        EpisodeDaoImpl(db.getEpisodeDao(), db.getEpisodePageKeyDao())

    @Provides
    @AppScope
    fun locationDao(db: RnmDatabase): LocationDao =
        LocationDaoImpl(db.getLocationDao(), db.getEpisodeCharacterDao())

    @Provides
    @AppScope
    fun relationsDao(db: RnmDatabase): RelationsDao =
        RelationsDaoImpl(db.getRelationsDao())

    @Provides
    @AppScope
    fun transaction(db: RnmDatabase): Transaction = object : Transaction {
        override suspend fun <R> invoke(block: suspend () -> R): R =
            db.useWriterConnection { transactor ->
                transactor.immediateTransaction { block() }
            }
    }
}
```

> **STOP-and-verify (Risk #2):** `androidx.room.useWriterConnection` + `androidx.room.immediateTransaction` are the Room 2.7 KMP transaction primitives. If `compileKotlinDesktop` cannot resolve them, check the installed Room version's KMP transaction API and adapt the `transaction` body — the **only** fixed contract is `Transaction.invoke(block)` running `block` inside one write transaction. Do not change the `Transaction` interface.

- [ ] **Step 2: `NetworkKiModule` (reuses `remote_ktorfit`)**

Create `commonMain/.../di/NetworkKiModule.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

import io.ktor.client.HttpClient
import me.tatarka.inject.annotations.Provides
import pl.mankevich.remoteapi.api.CharacterApi
import pl.mankevich.remoteapi.api.EpisodeApi
import pl.mankevich.remoteapi.api.LocationApi
import pl.mankevich.remoteapi.di.NetworkProvider
import pl.mankevich.remotektorfit.di.createKtorNetworkProvider
import pl.mankevich.remotektorfit.remote.createHttpClient

interface NetworkKiModule {

    @Provides
    @AppScope
    fun httpClient(): HttpClient = createHttpClient()

    @Provides
    @AppScope
    fun networkProvider(httpClient: HttpClient): NetworkProvider =
        createKtorNetworkProvider(httpClient)

    @Provides
    fun characterApi(networkProvider: NetworkProvider): CharacterApi =
        networkProvider.provideCharacterApi()

    @Provides
    fun episodeApi(networkProvider: NetworkProvider): EpisodeApi =
        networkProvider.provideEpisodeApi()

    @Provides
    fun locationApi(networkProvider: NetworkProvider): LocationApi =
        networkProvider.provideLocationApi()
}
```

- [ ] **Step 3: `DataKiModule` (mirrors `DataModule` exactly)**

Create `commonMain/.../di/DataKiModule.kt` (identical construction to `di_dagger`'s `DataModule` — the impls are the same plain-constructor classes):

```kotlin
package pl.mankevich.dikotlininject.di

import kotlinx.coroutines.Dispatchers
import me.tatarka.inject.annotations.Provides
import pl.mankevich.data.paging.character.CharacterPagingSourceCreator
import pl.mankevich.data.paging.character.CharacterPagingSourceCreatorOffline
import pl.mankevich.data.paging.character.CharacterPagingSourceCreatorOnline
import pl.mankevich.data.paging.character.CharacterRemoteMediatorCreator
import pl.mankevich.data.paging.character.CharacterRemoteMediatorCreatorOnline
import pl.mankevich.data.paging.episode.EpisodePagingSourceCreator
import pl.mankevich.data.paging.episode.EpisodePagingSourceCreatorOffline
import pl.mankevich.data.paging.episode.EpisodePagingSourceCreatorOnline
import pl.mankevich.data.paging.episode.EpisodeRemoteMediatorCreator
import pl.mankevich.data.paging.episode.EpisodeRemoteMediatorCreatorOnline
import pl.mankevich.data.paging.location.LocationPagingSourceCreator
import pl.mankevich.data.paging.location.LocationPagingSourceCreatorOffline
import pl.mankevich.data.paging.location.LocationPagingSourceCreatorOnline
import pl.mankevich.data.paging.location.LocationRemoteMediatorCreator
import pl.mankevich.data.paging.location.LocationRemoteMediatorCreatorOnline
import pl.mankevich.data.repository.CharacterRepositoryImpl
import pl.mankevich.data.repository.EpisodeRepositoryImpl
import pl.mankevich.data.repository.LocationRepositoryImpl
import pl.mankevich.data.repository.NetworkManager
import pl.mankevich.dataapi.repository.CharacterRepository
import pl.mankevich.dataapi.repository.EpisodeRepository
import pl.mankevich.dataapi.repository.LocationRepository
import pl.mankevich.databaseapi.dao.CharacterDao
import pl.mankevich.databaseapi.dao.EpisodeDao
import pl.mankevich.databaseapi.dao.LocationDao
import pl.mankevich.databaseapi.dao.RelationsDao
import pl.mankevich.databaseapi.dao.Transaction
import pl.mankevich.remoteapi.api.CharacterApi
import pl.mankevich.remoteapi.api.EpisodeApi
import pl.mankevich.remoteapi.api.LocationApi

interface DataKiModule {

    @Provides
    @AppScope
    fun networkManager(): NetworkManager = NetworkManager(Dispatchers.IO)

    @Provides
    @AppScope
    fun characterRepository(
        characterApi: CharacterApi,
        characterDao: CharacterDao,
        relationsDao: RelationsDao,
        transaction: Transaction,
        networkManager: NetworkManager,
    ): CharacterRepository = CharacterRepositoryImpl(
        characterApi = characterApi,
        characterDao = characterDao,
        relationsDao = relationsDao,
        transaction = transaction,
        characterPagingSourceCreator = CharacterPagingSourceCreator(
            CharacterPagingSourceCreatorOnline(characterDao, transaction),
            CharacterPagingSourceCreatorOffline(characterDao, transaction),
        ),
        characterRemoteMediatorCreator = CharacterRemoteMediatorCreator(
            CharacterRemoteMediatorCreatorOnline(transaction, characterDao, relationsDao, characterApi),
        ),
        networkManager = networkManager,
        dispatcher = Dispatchers.IO,
    )

    @Provides
    @AppScope
    fun episodeRepository(
        episodeApi: EpisodeApi,
        episodeDao: EpisodeDao,
        relationsDao: RelationsDao,
        transaction: Transaction,
        networkManager: NetworkManager,
    ): EpisodeRepository = EpisodeRepositoryImpl(
        episodeApi = episodeApi,
        episodeDao = episodeDao,
        relationsDao = relationsDao,
        transaction = transaction,
        episodePagingSourceCreator = EpisodePagingSourceCreator(
            EpisodePagingSourceCreatorOnline(episodeDao, transaction),
            EpisodePagingSourceCreatorOffline(episodeDao, transaction),
        ),
        episodeRemoteMediatorCreator = EpisodeRemoteMediatorCreator(
            EpisodeRemoteMediatorCreatorOnline(transaction, episodeDao, relationsDao, episodeApi),
        ),
        networkManager = networkManager,
        dispatcher = Dispatchers.IO,
    )

    @Provides
    @AppScope
    fun locationRepository(
        locationApi: LocationApi,
        locationDao: LocationDao,
        relationsDao: RelationsDao,
        transaction: Transaction,
        networkManager: NetworkManager,
    ): LocationRepository = LocationRepositoryImpl(
        locationApi = locationApi,
        locationDao = locationDao,
        relationsDao = relationsDao,
        locationPagingSourceCreator = LocationPagingSourceCreator(
            LocationPagingSourceCreatorOnline(locationDao, transaction),
            LocationPagingSourceCreatorOffline(locationDao, transaction),
        ),
        locationRemoteMediatorCreator = LocationRemoteMediatorCreator(
            LocationRemoteMediatorCreatorOnline(transaction, locationDao, relationsDao, locationApi),
        ),
        networkManager = networkManager,
        dispatcher = Dispatchers.IO,
    )
}
```

(`Dispatchers.IO` is inlined rather than injected via a `@Dispatcher(IO)` qualifier — the legacy `DispatchersModule` qualifier is a Dagger artifact; kotlin-inject has no `Context` to abstract here and the dispatcher is a constant. This matches the spike's direct `Dispatchers` usage.)

- [ ] **Step 4: `DomainKiModule` (mirrors `DomainModule`)**

Create `commonMain/.../di/DomainKiModule.kt` (provider names intentionally **omit** the `provide` prefix so they don't collide with `DomainProvider`'s `provideLoad…UseCase()` accessors that the component must also expose):

```kotlin
package pl.mankevich.dikotlininject.di

import me.tatarka.inject.annotations.Provides
import pl.mankevich.dataapi.repository.CharacterRepository
import pl.mankevich.dataapi.repository.EpisodeRepository
import pl.mankevich.dataapi.repository.LocationRepository
import pl.mankevich.domain.usecase.LoadCharacterDetailUseCaseImpl
import pl.mankevich.domain.usecase.LoadCharactersByEpisodeIdUseCaseImpl
import pl.mankevich.domain.usecase.LoadCharactersByLocationIdUseCaseImpl
import pl.mankevich.domain.usecase.LoadCharactersListUseCaseImpl
import pl.mankevich.domain.usecase.LoadEpisodeDetailUseCaseImpl
import pl.mankevich.domain.usecase.LoadEpisodesByCharacterIdUseCaseImpl
import pl.mankevich.domain.usecase.LoadEpisodesListUseCaseImpl
import pl.mankevich.domain.usecase.LoadLocationDetailUseCaseImpl
import pl.mankevich.domain.usecase.LoadLocationsListUseCaseImpl
import pl.mankevich.domainapi.usecase.LoadCharacterDetailUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersByEpisodeIdUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersByLocationIdUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersListUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodeDetailUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodesByCharacterIdUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodesListUseCase
import pl.mankevich.domainapi.usecase.LoadLocationDetailUseCase
import pl.mankevich.domainapi.usecase.LoadLocationsListUseCase

interface DomainKiModule {

    @Provides
    fun loadCharacterDetailUseCase(repo: CharacterRepository): LoadCharacterDetailUseCase =
        LoadCharacterDetailUseCaseImpl(repo)

    @Provides
    fun loadCharactersByEpisodeIdUseCase(repo: CharacterRepository): LoadCharactersByEpisodeIdUseCase =
        LoadCharactersByEpisodeIdUseCaseImpl(repo)

    @Provides
    fun loadCharactersByLocationIdUseCase(repo: CharacterRepository): LoadCharactersByLocationIdUseCase =
        LoadCharactersByLocationIdUseCaseImpl(repo)

    @Provides
    fun loadCharactersListUseCase(repo: CharacterRepository): LoadCharactersListUseCase =
        LoadCharactersListUseCaseImpl(repo)

    @Provides
    fun loadEpisodeDetailUseCase(repo: EpisodeRepository): LoadEpisodeDetailUseCase =
        LoadEpisodeDetailUseCaseImpl(repo)

    @Provides
    fun loadEpisodesByCharacterIdUseCase(repo: EpisodeRepository): LoadEpisodesByCharacterIdUseCase =
        LoadEpisodesByCharacterIdUseCaseImpl(repo)

    @Provides
    fun loadEpisodesListUseCase(repo: EpisodeRepository): LoadEpisodesListUseCase =
        LoadEpisodesListUseCaseImpl(repo)

    @Provides
    fun loadLocationDetailUseCase(repo: LocationRepository): LoadLocationDetailUseCase =
        LoadLocationDetailUseCaseImpl(repo)

    @Provides
    fun loadLocationsListUseCase(repo: LocationRepository): LoadLocationsListUseCase =
        LoadLocationsListUseCaseImpl(repo)
}
```

- [ ] **Step 5: `FeatureKiModule` (characters_list only, for now)**

Create `commonMain/.../di/FeatureKiModule.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import me.tatarka.inject.annotations.IntoMap
import me.tatarka.inject.annotations.Provides
import pl.mankevich.characterslist.CharactersListEntryImpl
import pl.mankevich.characterslist.presentation.viewmodel.CharactersListViewModel
import pl.mankevich.characterslistapi.CharactersListEntry
import pl.mankevich.coreui.navigation.FeatureEntries
import pl.mankevich.coreui.navigation.FeatureEntry
import pl.mankevich.coreui.viewmodel.ViewModelAssistedFactory
import pl.mankevich.coreui.viewmodel.ViewModelFactory
import pl.mankevich.dikotlininject.viewmodel.KotlinInjectViewModelFactory
import pl.mankevich.domainapi.usecase.LoadCharactersListUseCase
import kotlin.reflect.KClass

interface FeatureKiModule {

    // ---- feature entries (KClass-keyed multibinding — no Class bridge needed on the kmp side) ----

    @Provides
    @IntoMap
    fun charactersListEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        CharactersListEntry::class to CharactersListEntryImpl()

    // ---- ViewModel assisted factories ----

    @Provides
    @IntoMap
    fun charactersListViewModelFactory(
        loadCharactersListUseCase: LoadCharactersListUseCase,
    ): Pair<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>> =
        CharactersListViewModel::class to object : ViewModelAssistedFactory<CharactersListViewModel> {
            override fun create(handle: SavedStateHandle): CharactersListViewModel =
                CharactersListViewModel(handle, loadCharactersListUseCase)
        }

    // ---- aggregates exposed to the app via DependenciesProvider ----

    @Provides
    fun provideFeatureEntries(
        entries: Map<KClass<out FeatureEntry<*>>, FeatureEntry<*>>,
    ): FeatureEntries = entries

    @Provides
    fun provideViewModelFactory(
        factories: Map<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>>,
    ): ViewModelFactory = KotlinInjectViewModelFactory(factories)
}
```

- [ ] **Step 6: The component**

Create `commonMain/.../di/RnmKmpComponent.kt`:

```kotlin
package pl.mankevich.dikotlininject.di

import me.tatarka.inject.annotations.Component
import me.tatarka.inject.annotations.Provides
import pl.mankevich.dependencies.DependenciesProvider

// The single kmp DI graph. Implements DependenciesProvider (the only Provider the UI needs):
// kotlin-inject generates its accessors — featureEntries (NavigationProvider), getViewModelFactory(),
// and the nine provideLoad…UseCase() (DomainProvider) — from the module @Provides above.
// Construct with `RnmKmpComponent::class.create(platformContext)` (spike finding #3).
@Component
@AppScope
abstract class RnmKmpComponent(
    @get:Provides val platformContext: PlatformContext,
) : DependenciesProvider,
    StorageKiModule,
    NetworkKiModule,
    DataKiModule,
    DomainKiModule,
    FeatureKiModule {

    companion object
}
```

- [ ] **Step 7: kotlin-inject compile gate (the graph-resolution proof)**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :di_kotlininject:compileCommonMainKotlinMetadata -Pstack=kmp
./gradlew.bat :di_kotlininject:compileKotlinDesktop -Pstack=kmp
```

The desktop compile runs `kspDesktop`, which generates `RnmKmpComponent`'s `create(...)` and **validates the entire graph at compile time** (a missing binding fails here, exactly like Dagger). **STOP-and-report triggers:** (1, Risk #1) if KSP errors with "cannot find provider" for a type that *is* provided by a module interface, kotlin-inject is not collecting `@Provides` from the implemented interfaces — fall back to moving every module's `@Provides` into `RnmKmpComponent`'s body (delete the interface supertypes, paste the bodies). (2) if it reports an ambiguity/duplicate on a `Load…UseCase`, a `DomainKiModule` provider name collided with a `DomainProvider` accessor — confirm the `provide`-less names from Step 4. (3, Risk #2) Room transaction symbols — see Step 1's note.

- [ ] **Step 8: Commit**

```bash
git add sources/base/di_kotlininject
git commit -m "feat(di_kotlininject): wire the storage/network/data/domain layers + characters_list end-to-end (kotlin-inject)"
```

---

## Task 4: Desktop runtime test proving the graph builds

The compile gate proves the graph *resolves*; this proves `create()` actually *runs* on a non-Android target — mirroring the spike's desktop entry and Plan 05/06b's "prove it runs" step. It reads `featureEntries` (which constructs `CharactersListEntryImpl` but touches no DB/network), so it is hermetic.

**Files:**
- Create: `sources/base/di_kotlininject/src/desktopTest/kotlin/pl/mankevich/dikotlininject/di/RnmKmpComponentTest.kt`

- [ ] **Step 1: Write the test**

```kotlin
package pl.mankevich.dikotlininject.di

import pl.mankevich.characterslistapi.CharactersListEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class RnmKmpComponentTest {

    @Test
    fun graphBuildsAndExposesFeatureEntriesOnDesktop() {
        // The generated KClass<RnmKmpComponent>.create(...) extension lives in this package.
        val component = RnmKmpComponent::class.create(PlatformContext())

        val entries = component.featureEntries
        assertEquals(1, entries.size)                                  // only characters_list wired in Task 3
        assertTrue(CharactersListEntry::class in entries.keys)
        assertTrue(component.getViewModelFactory() is KotlinInjectViewModelFactory)
    }
}
```

(`PlatformContext()` is the desktop actual's no-arg constructor. `featureEntries` and `getViewModelFactory()` build their multibinding maps but not the DB — the entry is a plain `CharactersListEntryImpl()` and the VM factory is a lambda that hasn't been invoked, so no Room/Ktor is touched. The component's `create` extension is generated into this package; no extra import is needed since the test is in the same package.)

- [ ] **Step 2: Run the desktop test**

Run: `./gradlew.bat :di_kotlininject:desktopTest -Pstack=kmp`
Expected: BUILD SUCCESSFUL; 1 test passes. This confirms the generated kotlin-inject `create()` runs and the `@IntoMap`/`DependenciesProvider` plumbing materialises off-Android. If it fails with "unresolved reference: create", confirm `RnmKmpComponent` has a `companion object` (Step 6 of Task 3) — kotlin-inject generates the `create` extension on the companion. Do not `@Ignore` — STOP and report.

- [ ] **Step 3: Commit**

```bash
git add sources/base/di_kotlininject/src/desktopTest
git commit -m "test(di_kotlininject): desktop runtime test — kotlin-inject create() + featureEntries"
```

---

## Task 5: Wire the remaining five features into the graph

Extend `FeatureKiModule` with the other five `@IntoMap` entry + VM-factory pairs (the layer modules already provide every use case they need), then update the test's expected count.

**Files:**
- Modify: `FeatureKiModule.kt`, `RnmKmpComponentTest.kt`

- [ ] **Step 1: Add the five remaining entry + VM-factory bindings**

In `commonMain/.../di/FeatureKiModule.kt`, add the imports and the five entry + five VM-factory providers (same shape as `characters_list`; the use case parameters match each ViewModel's constructor from 07c). Add these imports:

```kotlin
import pl.mankevich.characterdetail.CharacterDetailEntryImpl
import pl.mankevich.characterdetail.presentation.viewmodel.CharacterDetailViewModel
import pl.mankevich.characterdetailapi.CharacterDetailEntry
import pl.mankevich.episodeslist.EpisodesListEntryImpl
import pl.mankevich.episodeslist.presentation.viewmodel.EpisodesListViewModel
import pl.mankevich.episodeslistapi.EpisodesListEntry
import pl.mankevich.episodedetail.EpisodeDetailEntryImpl
import pl.mankevich.episodedetail.presentation.viewmodel.EpisodeDetailViewModel
import pl.mankevich.episodedetailapi.EpisodeDetailEntry
import pl.mankevich.locationslist.LocationsListEntryImpl
import pl.mankevich.locationslist.presentation.viewmodel.LocationsListViewModel
import pl.mankevich.locationslistapi.LocationsListEntry
import pl.mankevich.locationdetail.LocationDetailEntryImpl
import pl.mankevich.locationdetail.presentation.viewmodel.LocationDetailViewModel
import pl.mankevich.locationdetailapi.LocationDetailEntry
import pl.mankevich.domainapi.usecase.LoadCharacterDetailUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersByEpisodeIdUseCase
import pl.mankevich.domainapi.usecase.LoadCharactersByLocationIdUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodeDetailUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodesByCharacterIdUseCase
import pl.mankevich.domainapi.usecase.LoadEpisodesListUseCase
import pl.mankevich.domainapi.usecase.LoadLocationDetailUseCase
import pl.mankevich.domainapi.usecase.LoadLocationsListUseCase
```

Add inside the interface (after the `characters_list` pair), the entries:

```kotlin
    @Provides
    @IntoMap
    fun characterDetailEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        CharacterDetailEntry::class to CharacterDetailEntryImpl()

    @Provides
    @IntoMap
    fun episodesListEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        EpisodesListEntry::class to EpisodesListEntryImpl()

    @Provides
    @IntoMap
    fun episodeDetailEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        EpisodeDetailEntry::class to EpisodeDetailEntryImpl()

    @Provides
    @IntoMap
    fun locationsListEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        LocationsListEntry::class to LocationsListEntryImpl()

    @Provides
    @IntoMap
    fun locationDetailEntry(): Pair<KClass<out FeatureEntry<*>>, FeatureEntry<*>> =
        LocationDetailEntry::class to LocationDetailEntryImpl()
```

and the VM factories (parameters match the 07c constructors — detail VMs take two use cases):

```kotlin
    @Provides
    @IntoMap
    fun characterDetailViewModelFactory(
        loadCharacterDetailUseCase: LoadCharacterDetailUseCase,
        loadEpisodesByCharacterIdUseCase: LoadEpisodesByCharacterIdUseCase,
    ): Pair<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>> =
        CharacterDetailViewModel::class to object : ViewModelAssistedFactory<CharacterDetailViewModel> {
            override fun create(handle: SavedStateHandle): CharacterDetailViewModel =
                CharacterDetailViewModel(handle, loadCharacterDetailUseCase, loadEpisodesByCharacterIdUseCase)
        }

    @Provides
    @IntoMap
    fun episodesListViewModelFactory(
        loadEpisodesListUseCase: LoadEpisodesListUseCase,
    ): Pair<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>> =
        EpisodesListViewModel::class to object : ViewModelAssistedFactory<EpisodesListViewModel> {
            override fun create(handle: SavedStateHandle): EpisodesListViewModel =
                EpisodesListViewModel(handle, loadEpisodesListUseCase)
        }

    @Provides
    @IntoMap
    fun episodeDetailViewModelFactory(
        loadEpisodeDetailUseCase: LoadEpisodeDetailUseCase,
        loadCharactersByEpisodeIdUseCase: LoadCharactersByEpisodeIdUseCase,
    ): Pair<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>> =
        EpisodeDetailViewModel::class to object : ViewModelAssistedFactory<EpisodeDetailViewModel> {
            override fun create(handle: SavedStateHandle): EpisodeDetailViewModel =
                EpisodeDetailViewModel(handle, loadEpisodeDetailUseCase, loadCharactersByEpisodeIdUseCase)
        }

    @Provides
    @IntoMap
    fun locationsListViewModelFactory(
        loadLocationsListUseCase: LoadLocationsListUseCase,
    ): Pair<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>> =
        LocationsListViewModel::class to object : ViewModelAssistedFactory<LocationsListViewModel> {
            override fun create(handle: SavedStateHandle): LocationsListViewModel =
                LocationsListViewModel(handle, loadLocationsListUseCase)
        }

    @Provides
    @IntoMap
    fun locationDetailViewModelFactory(
        loadLocationDetailUseCase: LoadLocationDetailUseCase,
        loadCharactersByLocationIdUseCase: LoadCharactersByLocationIdUseCase,
    ): Pair<KClass<out ViewModel>, ViewModelAssistedFactory<out ViewModel>> =
        LocationDetailViewModel::class to object : ViewModelAssistedFactory<LocationDetailViewModel> {
            override fun create(handle: SavedStateHandle): LocationDetailViewModel =
                LocationDetailViewModel(handle, loadLocationDetailUseCase, loadCharactersByLocationIdUseCase)
        }
```

- [ ] **Step 2: Update the test's expected entry count**

In `RnmKmpComponentTest.kt`, change `assertEquals(1, entries.size)` → `assertEquals(6, entries.size)`.

- [ ] **Step 3: Full graph gate**

Run, expecting BUILD SUCCESSFUL for each:

```
./gradlew.bat :di_kotlininject:compileKotlinDesktop -Pstack=kmp
./gradlew.bat :di_kotlininject:desktopTest -Pstack=kmp
```

The compile validates the complete six-feature graph; the test confirms all six entries materialise.

- [ ] **Step 4: Commit**

```bash
git add sources/base/di_kotlininject
git commit -m "feat(di_kotlininject): wire the remaining five features into the kmp graph"
```

---

## Task 6: Update the decision records

**Files:**
- Modify: `docs/decisions/007-kmp-migration.md`, `docs/TECH-DEBT.md`

- [ ] **Step 1: Flip ADR 007 status and note the kmp DI graph**

In `docs/decisions/007-kmp-migration.md`, under "Consequences / notes", append: "Plan 07 (a–d, 2026-06-27) delivered both wiring modules: `di_dagger` (legacy, centralised) and `di_kotlininject` (kmp, single `@AppScope` component — anvil decentralisation deferred to post-legacy-retirement per §3). The kmp DI graph desktop-compiles and passes a runtime smoke; it is wired into an app entry at Plan 08."

- [ ] **Step 2: Note the di-graph completion in TECH-DEBT #7**

In `docs/TECH-DEBT.md` item **#7**, extend the Plan 07 note: " Plan 07d added `di_kotlininject` (the kmp DI graph); the Kotlin 2.2 / KSP2 / newer-Ktor bump is still deferred — `di_kotlininject` runs on the same KSP1 toolchain the spike proved, and the legacy Dagger arm (now only `di_dagger` + `remote_retrofit`) remains the reason KSP2 stays off."

- [ ] **Step 3: Commit**

```bash
git add docs/decisions/007-kmp-migration.md docs/TECH-DEBT.md
git commit -m "docs: record di_kotlininject (Plan 07d) in ADR 007 + TECH-DEBT #7"
```

---

## Self-review notes (for the executor)

- **Spec coverage:** the `di_kotlininject` checklist row ("kotlin-inject graph mirroring the layer chain + `FeatureEntries` + VM map; scopes; multibindings; assisted ViewModels; start with one feature end-to-end") is delivered: layer modules (Task 3 Steps 1–4), one feature first (Step 5 + Task 4), then all six (Task 5). The `remote_ktorfit` "Plan 07 will provide these via `@Provides`" comment and the `database_room` "runtime construction wiring lands in di_* (Plan 07)" comment are both satisfied (`NetworkKiModule` / `StorageKiModule` + the `PlatformContext`/`rnmDatabaseBuilder` seam). Anvil is explicitly deferred per ADR §3; the kmp app entry is Plan 08.
- **Spike findings obeyed:** #1 plain Ktor (via `remote_ktorfit`, no Ktorfit KSP) — no KSP2 needed; #2 single component → no parent/child scope clash; #3 `RnmKmpComponent::class.create(...)` + `companion object`; #4 `HttpClient { }` needs no `expect/actual` (engine per source set, supplied by the app at Plan 08).
- **Gated risks, not hidden:** Risk #1 (`@Provides` in interfaces) has a concrete fallback at Task 3 Step 7; Risk #2 (Room 2.7 KMP transaction API) has a STOP-and-verify at Task 3 Step 1 with the fixed `Transaction` contract called out; both desktop-compile gates are kotlin-inject's compile-time graph validation (equivalent to Dagger's `assembleDebug`).
- **Type consistency:** `KotlinInjectViewModelFactory.create(modelClass: KClass<VM>, handle)` matches the 07b `ViewModelFactory` SPI and `rememberFeatureViewModel`; each VM-factory provider's parameters match the 07c plain constructors (list VMs one use case, detail VMs two); `FeatureEntries`/`Map<KClass…, FeatureEntry<*>>` is `KClass`-keyed natively (kotlin-inject), so it drops straight into `NavigationProvider.featureEntries` with no `Class`→`KClass` bridge (the `di_dagger` `FeatureEntriesModule` exists only because Dagger can't do `KClass` keys); `DomainKiModule` provider names omit `provide` to avoid colliding with the nine `DomainProvider.provideLoad…UseCase()` accessors the component exposes.
- **Legacy untouched:** `di_kotlininject` is `KMP_ONLY`; every gate uses `-Pstack=kmp`; the default-stack `:app:assembleDebug` never sees this module.
- **No placeholders:** every `commonMain`/actual/test file is shown in full; the six features are enumerated individually with their exact constructor parameters.
