# KMP migration — draft convention plugins & build wiring

Companion to [decision 007](../decisions/007-kmp-migration.md) and
[per-module-checklist.md](per-module-checklist.md).

These are **drafts to review**, not yet applied — they live here (not in `build-logic/src/...`) so
the composite build keeps compiling. When we commit to a module, copy the relevant plugin into
`build-logic/src/main/java/scripts/` and add the catalog/`build-logic` entries below. The existing
Android plugins (`android-module-convention`, `dagger-convention`, `room-convention`,
`application-convention`) are **kept** for `stack=legacy` modules; these are additive.

> Precompiled script plugins can't always use the typed `kotlin { }` / `compose { }` accessors, so
> these drafts use `extensions.configure<…>` explicitly. Adjust to the accessor form if your Gradle
> version generates it.

---

## 1. Version catalog additions (`gradle/libs.versions.toml`)

```toml
[versions]
# bump alongside CMP's supported matrix when you pin the Compose plugin
composeMultiplatform = "1.7.3"      # org.jetbrains.compose
kotlinInject = "0.7.2"
kotlinInjectAnvil = "0.1.2"
ktor = "3.0.3"
# Ktorfit caveat (CORRECTED 2026-06-23, verified against foso.github.io/Ktorfit/CHANGELOG):
# The `<ktorfit>-<ksp>` coord scheme (capped at KSP 1.0.30) applied only UP TO 2.3.0 — that one
# genuinely couldn't match Kotlin 2.1.10's KSP 1.0.31. From 2.4.0 Ktorfit switched to plain semver
# and supports KSP `>=1.0.28` on Kotlin `>=2.1.10` — i.e. 2.4.0–2.5.1 run on our exact toolchain
# (KSP 1.0.31, Kotlin 2.1.10) on KSP1, with NO `ksp.useKSP2=true`. KSP2 is only MANDATORY at
# Ktorfit 2.6.0+, which also requires Kotlin >=2.2. So "Ktorfit needs KSP2" was wrong for our setup.
# We still choose plain Ktor in remote_ktorfit on its own merits — zero codegen, max commonMain
# portability, a ~50-line hand-written RnmApi(Impl) — not because Ktorfit is blocked. KSP2 (a
# project-wide `ksp.useKSP2` flag that also re-routes the legacy Dagger+Room processors) is deferred
# to the Kotlin 2.2 bump; see TECH-DEBT.md #7.
ktorfit = "2.5.1"  # if ever adopted: 2.5.1 is the last KSP1/Kotlin-2.1.10-compatible line
sqlite = "2.5.0"                    # androidx.sqlite (bundled driver) — align with Room 2.7.x
buildkonfig = "0.15.2"
kermit = "2.0.5"
# JetBrains-published multiplatform variants of androidx libs:
lifecycleMultiplatform = "2.8.4"   # org.jetbrains.androidx.lifecycle
navigationMultiplatform = "2.8.0-alpha10" # org.jetbrains.androidx.navigation
pagingMultiplatform = "3.3.0-alpha02-0.5.1" # org.jetbrains.androidx.paging (Cash App fork) OR androidx paging-common

[libraries]
# DI — new stack
kotlinInject-runtime = { module = "me.tatarka.inject:kotlin-inject-runtime", version.ref = "kotlinInject" }
kotlinInject-compiler = { module = "me.tatarka.inject:kotlin-inject-compiler-ksp", version.ref = "kotlinInject" }
kotlinInjectAnvil-runtime = { module = "software.amazon.lastmile.kotlin.inject.anvil:runtime", version.ref = "kotlinInjectAnvil" }
kotlinInjectAnvil-compiler = { module = "software.amazon.lastmile.kotlin.inject.anvil:compiler", version.ref = "kotlinInjectAnvil" }

# HTTP — new stack
ktor-client-core = { module = "io.ktor:ktor-client-core", version.ref = "ktor" }
ktor-client-contentNegotiation = { module = "io.ktor:ktor-client-content-negotiation", version.ref = "ktor" }
ktor-serialization-json = { module = "io.ktor:ktor-serialization-kotlinx-json", version.ref = "ktor" }
ktor-client-logging = { module = "io.ktor:ktor-client-logging", version.ref = "ktor" }
ktor-client-okhttp = { module = "io.ktor:ktor-client-okhttp", version.ref = "ktor" }      # android + desktop
ktor-client-darwin = { module = "io.ktor:ktor-client-darwin", version.ref = "ktor" }      # ios
ktorfit-lib = { module = "de.jensklingenberg.ktorfit:ktorfit-lib", version.ref = "ktorfit" }

# Room KMP driver
androidx-sqlite-bundled = { module = "androidx.sqlite:sqlite-bundled", version.ref = "sqlite" }

# multiplatform androidx
lifecycle-viewmodel-compose-mp = { module = "org.jetbrains.androidx.lifecycle:lifecycle-viewmodel-compose", version.ref = "lifecycleMultiplatform" }
lifecycle-runtime-compose-mp = { module = "org.jetbrains.androidx.lifecycle:lifecycle-runtime-compose", version.ref = "lifecycleMultiplatform" }
navigation-compose-mp = { module = "org.jetbrains.androidx.navigation:navigation-compose", version.ref = "navigationMultiplatform" }

kermit = { module = "co.touchlab:kermit", version.ref = "kermit" }

# build-logic plugin classpath deps
kotlinMultiplatform-gradlePlugin = { module = "org.jetbrains.kotlin:kotlin-gradle-plugin", version.ref = "kotlin" }
composeMultiplatform-gradlePlugin = { module = "org.jetbrains.compose:compose-gradle-plugin", version.ref = "composeMultiplatform" }
ktorfit-gradlePlugin = { module = "de.jensklingenberg.ktorfit:ktorfit-gradle-plugin", version.ref = "ktorfit" }
buildkonfig-gradlePlugin = { module = "com.codingfeline.buildkonfig:buildkonfig-gradle-plugin", version.ref = "buildkonfig" }

[plugins]
kotlin-multiplatform = { id = "org.jetbrains.kotlin.multiplatform", version.ref = "kotlin" }
compose-multiplatform = { id = "org.jetbrains.compose", version.ref = "composeMultiplatform" }
ktorfit = { id = "de.jensklingenberg.ktorfit", version.ref = "ktorfit" }
buildkonfig = { id = "com.codingfeline.buildkonfig", version.ref = "buildkonfig" }
```

> Pin `composeMultiplatform`, `kotlin`, and the `org.jetbrains.androidx.*` versions from a single
> CMP-compatible matrix — mismatches here are the most common build failure during migration.

## 2. `build-logic/build.gradle.kts` additions

```kotlin
dependencies {
    // existing: android, kotlin, compose-compiler, ksp, room gradle plugins …
    implementation(libs.kotlinMultiplatform.gradlePlugin)
    implementation(libs.composeMultiplatform.gradlePlugin)
    implementation(libs.ktorfit.gradlePlugin)
    implementation(libs.buildkonfig.gradlePlugin)
}
```

---

## 3. `-Pstack` switch helper (`build-logic/.../extensions/Stack.kt`)

```kotlin
package extensions

import org.gradle.api.Project

enum class Stack { LEGACY, KMP }

/** `-Pstack=kmp` selects the multiplatform stack; anything else (or absent) = legacy Android. */
val Project.stack: Stack
    get() = when (providers.gradleProperty("stack").orNull?.lowercase()) {
        "kmp" -> Stack.KMP
        else -> Stack.LEGACY
    }

val Project.isKmpStack: Boolean get() = stack == Stack.KMP
```

Set a default in `gradle.properties` (`stack=legacy`) so a plain `./gradlew` keeps building today's app.

---

## 4. `kmp-module-convention.gradle.kts` (base for every `shared` module)

```kotlin
package scripts

import com.android.build.gradle.LibraryExtension
import extensions.libs
import org.gradle.api.JavaVersion
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
}

configure<KotlinMultiplatformExtension> {
    jvmToolchain(21)

    androidTarget()
    jvm("desktop")
    iosArm64()
    iosSimulatorArm64()

    sourceSets.apply {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
        }
    }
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

`kotlinx-coroutines-core` needs a catalog entry (`io.ktor`… aside, you currently only declare
coroutines transitively). Add `kotlinx-coroutines-core` to the catalog.

---

## 5. `kmp-compose-convention.gradle.kts`

```kotlin
package scripts

import extensions.libs
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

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
            implementation(compose.components.resources)        // composeResources → Res.*
            implementation(compose.components.uiToolingPreview)
            implementation(libs.lifecycle.viewmodel.compose.mp)
            implementation(libs.lifecycle.runtime.compose.mp)
            implementation(libs.navigation.compose.mp)
        }
    }
}
```

Compose Multiplatform resources live in `src/commonMain/composeResources/{font,drawable,values}`
and generate the `Res` accessor automatically — replaces `R.font.*` / `R.drawable.*`.

> Verify `material3-adaptive` + `material3-adaptive-navigation-suite` availability for your CMP
> version before relying on `RnmNavigationSuiteScaffold` on iOS (see 007 open questions).

---

## 6. `kotlininject-convention.gradle.kts` (new DI stack)

```kotlin
package scripts

import extensions.libs
import org.gradle.kotlin.dsl.dependencies

plugins {
    id("com.google.devtools.ksp")
}

dependencies {
    add("commonMainImplementation", libs.kotlinInject.runtime)
    add("commonMainImplementation", libs.kotlinInjectAnvil.runtime)
    // KSP per compilation/target (kotlin-inject is compile-time on every target):
    add("kspCommonMainMetadata", libs.kotlinInject.compiler)
    add("kspAndroid", libs.kotlinInject.compiler)
    add("kspIosX64", libs.kotlinInject.compiler)
    add("kspIosArm64", libs.kotlinInject.compiler)
    add("kspIosSimulatorArm64", libs.kotlinInject.compiler)
    add("kspDesktop", libs.kotlinInject.compiler)
    // anvil compiler symmetrically:
    add("kspAndroid", libs.kotlinInjectAnvil.compiler)
    add("kspIosX64", libs.kotlinInjectAnvil.compiler)
    add("kspIosArm64", libs.kotlinInjectAnvil.compiler)
    add("kspIosSimulatorArm64", libs.kotlinInjectAnvil.compiler)
    add("kspDesktop", libs.kotlinInjectAnvil.compiler)
}
```

Applied **only to `di_kotlininject`** (and any KMP module that contributes anvil bindings). The
legacy `dagger-convention.gradle.kts` is **kept unchanged** and applied only to `di_dagger`
(androidMain-only) + `remote_retrofit`.

---

## 7. `room-kmp-convention.gradle.kts`

```kotlin
package scripts

import androidx.room.gradle.RoomExtension
import extensions.libs
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

plugins {
    id("androidx.room")
    id("com.google.devtools.ksp")
}

configure<RoomExtension> {
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    add("commonMainImplementation", libs.androidx.room.runtime)   // Room 2.7+ is KMP
    add("commonMainImplementation", libs.androidx.sqlite.bundled)
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspIosX64", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
    add("kspDesktop", libs.androidx.room.compiler)
}

// keep room.generateKotlin=true (set via ksp arg as today)
ksp { arg("room.generateKotlin", "true") }
```

Requires the KMP DB plumbing in code: `@ConstructedBy(RnmDatabaseConstructor::class)` on
`RnmDatabase`, an `expect object RnmDatabaseConstructor : RoomDatabaseConstructor<RnmDatabase>`, and
`expect fun dbFilePath(): String` actuals per platform (see checklist `database_room` row).

---

## 8. App wiring — pick the DI module by stack

In `composeApp/build.gradle.kts` (the migrated `app`):

```kotlin
import extensions.isKmpStack

kotlin {
    androidTarget()
    if (isKmpStack) {
        jvm("desktop")
        iosArm64(); iosSimulatorArm64()
    }
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core_ui"))
            implementation(project(":design_system"))
            implementation(project(":dependencies"))
            // all feature modules…
            if (isKmpStack) {
                implementation(project(":di_kotlininject"))
                implementation(project(":remote_ktorfit"))
            }
        }
        androidMain.dependencies {
            if (!isKmpStack) {
                implementation(project(":di_dagger"))
                implementation(project(":remote_retrofit"))
            }
            implementation(libs.androidx.activity.compose)
            implementation(libs.androidx.core.splashscreen)
        }
    }
}
```

The auto-include-all-base-modules logic in today's `application-convention` is replaced by this
explicit, stack-aware dependency block (the implicit scan can't express "legacy XOR kmp").

---

## 9. `settings.gradle.kts` — don't configure the inactive stack

Keep the directory auto-discovery, but skip the other stack's modules so a `stack=kmp` build never
tries to configure Dagger/Retrofit (which can't link on iOS), and vice-versa:

```kotlin
val stack = (extra.properties["stack"] as? String ?: providers.gradleProperty("stack").orNull)
    ?.lowercase() ?: "legacy"

val legacyOnly = setOf("remote_retrofit", "di_dagger")
val kmpOnly = setOf("remote_ktorfit", "di_kotlininject")
val skip = if (stack == "kmp") legacyOnly else kmpOnly

file("$rootDir/sources").listFiles()?.filter { it.isDirectory }?.forEach { source ->
    source.listFiles()?.filter { it.isModule() && it.name !in skip }?.forEach { module ->
        include(":${module.name}")
        project(":${module.name}").projectDir = module
    }
}
```

(`isModule()` is the existing helper.) Pass the property on the command line
(`./gradlew :composeApp:assembleDebug -Pstack=kmp`) or set `stack=legacy` in `gradle.properties`
as the default.

---

## 10. What stays untouched (legacy stack)

- `android-convention`, `android-module-convention`, `dagger-convention` — **unchanged**, still used
  by the `stack=legacy` modules `remote_retrofit` and `di_dagger`.
- `application-convention`, `compose-ui-convention`, `room-convention` — **deleted (2026-07-25)**.
  This section originally predicted they would survive as legacy-stack plugins. They did not: Plan 08
  made `app` a composeApp under `kmp-application-convention` (which is stack-agnostic and serves
  `-Pstack=legacy` too), and Plans 05–07c moved the last Compose/Room consumers onto
  `kmp-compose-convention` / `room-kmp-convention`. All three ended with zero consumers and were removed.
- `secrets-gradle-plugin` — Android-only; the new stack reads config via **BuildKonfig**
  (`com.codingfeline.buildkonfig`) so the base URL is available in `commonMain`.
- The `Project.libs` catalog-accessor hack ([TECH-DEBT #4](../TECH-DEBT.md)) is reused as-is by the
  new plugins.
