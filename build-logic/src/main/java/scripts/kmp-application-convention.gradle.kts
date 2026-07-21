package scripts

import com.android.build.api.dsl.ApplicationExtension
import extensions.KMP_ONLY_MODULES
import extensions.LEGACY_ONLY_MODULES
import extensions.addComposeConfig
import extensions.isKmpStack
import extensions.libs
import org.gradle.api.JavaVersion
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.the
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

// The multiplatform replacement for `application-convention` (Plan 08). `app` is a KMP module whose
// android target is the ONLY target the legacy stack knows about: the legacy stack is Android-only by
// design (Dagger + Retrofit have no desktop/iOS story), so `jvm("desktop")` and the iOS targets are
// declared only under `-Pstack=kmp`. No source file moves in this task: `src/main` is re-pinned as the
// android target's source root (see the `androidMain` srcDir and the `android { sourceSets }` block),
// so the legacy sources keep compiling from where they already live.
//
// Applied INSTEAD OF `application-convention` + `android-convention` + `compose-ui-convention`:
// `android-convention` applies `org.jetbrains.kotlin.android`, which cannot coexist with
// `org.jetbrains.kotlin.multiplatform`, so its settings are inlined below.
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
    // Applied unconditionally so the plugin set does not depend on the stack. Only the legacy stack
    // registers a processor (Dagger, on `kspAndroid`); with no processor KSP is a no-op.
    id("com.google.devtools.ksp")
}

// The typed `compose { }` accessor is not generated for precompiled script plugins, so we resolve the
// ComposeExtension explicitly — same idiom as `kmp-compose-convention`.
val compose = extensions.getByType<ComposeExtension>().dependencies

configure<KotlinMultiplatformExtension> {
    jvmToolchain(21)

    androidTarget()
    if (isKmpStack) {
        jvm("desktop")
        iosArm64()
        iosSimulatorArm64()
    }

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets.apply {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.components.resources)
            implementation(compose.components.uiToolingPreview)
        }

        androidMain.configure {
            // KGP's androidSourceSetLayoutV2 re-roots the android target at `src/androidMain`, so the
            // existing `src/main/java` would silently stop being compiled. Keep it registered: the
            // Android entry point + manifest + res stay in `src/main` (see the `android { }` block).
            kotlin.srcDir("src/main/java")
            // Stack-selected extra srcDir on androidMain (NOT a Kotlin source set of its own, and not a
            // Gradle variant): the two stacks need different Android entry points. The directory is
            // populated in Task 3; an absent srcDir is harmless.
            kotlin.srcDir(if (isKmpStack) "src/androidKmpMain/kotlin" else "src/androidLegacyMain/kotlin")
        }
        androidMain.dependencies {
            implementation(libs.androidx.core.ktx)
            // Carried over from `compose-ui-convention`: previews stay renderable in release builds.
            implementation(compose.uiTooling)
        }

        if (isKmpStack) {
            named("desktopMain").dependencies {
                implementation(compose.desktop.currentOs)
            }
        }
    }
}

// Verbatim from `application-convention` + the inlined `android-convention` settings.
// TECH-DEBT #1 (`isMinifyEnabled = false` on release) is carried over untouched.
android {
    val appPackage = "pl.mankevich.rnm"
    namespace = appPackage
    compileSdk = 35

    defaultConfig {
        applicationId = appPackage
        minSdk = 23
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0" // X.Y.Z; X = Major, Y = minor, Z = Patch level

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }

    buildTypes {
        getByName("release") {
            isDebuggable = false
            isMinifyEnabled = false//TODO true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.getByName("debug")
        }

        getByName("debug") {
            isDebuggable = true
            isMinifyEnabled = false
        }
    }

    lint { disable += "EmptyNavDeepLink" }

    // androidSourceSetLayoutV2 points AGP's `main` source set at `src/androidMain`. This app keeps its
    // manifest/res/assets in `src/main` (no source moves in Plan 08 Task 1), so pin them back.
    sourceSets.getByName("main") {
        manifest.srcFile("src/main/AndroidManifest.xml")
        res.setSrcDirs(listOf("src/main/res"))
        resources.setSrcDirs(listOf("src/main/resources"))
        assets.setSrcDirs(listOf("src/main/assets"))
    }
}

// packaging excludes + vectorDrawables + buildFeatures.compose, as `compose-ui-convention` did.
the<ApplicationExtension>().addComposeConfig()

dependencies {
    // Same auto-discovery loop as `application-convention`, with one difference: the source set a
    // module lands on. Every module except the legacy-only ones is multiplatform, so it goes on
    // commonMainImplementation (which the android target inherits); `di_dagger` and `remote_retrofit`
    // are com.android.library and can only go on androidMain.
    val skipModules = if (isKmpStack) LEGACY_ONLY_MODULES else KMP_ONLY_MODULES
    file("${rootProject.projectDir}/sources").listFiles()
        ?.filter { it.isDirectory && !it.name.contains("api") }
        ?.forEach { source ->
            source.listFiles()?.filter { it.isModule() && it.name !in skipModules }?.forEach { module ->
                val configuration =
                    if (module.name in LEGACY_ONLY_MODULES) "androidMainImplementation"
                    else "commonMainImplementation"
                add(configuration, project(":${module.name}"))
            }
        }

    if (!isKmpStack) {
        // What `dagger-convention` did, re-expressed for a KMP module: there is no flat `ksp`
        // configuration, the processor is registered per target.
        add("androidMainImplementation", libs.dagger.core)
        add("kspAndroid", libs.dagger.compiler)
    }
}

fun File.isModule(): Boolean = this.isDirectory && this.listFiles()?.any { file ->
    file.name.contains("build.gradle")
} ?: false
