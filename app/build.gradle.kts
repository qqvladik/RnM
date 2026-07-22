import extensions.isKmpStack

plugins {
    id("scripts.kmp-application-convention")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    compilerOptions.freeCompilerArgs.add(
        "-opt-in=androidx.compose.animation.ExperimentalSharedTransitionApi"
    )

    sourceSets {
        commonMain.dependencies {
            implementation(libs.navigation.compose.mp)
            implementation(libs.kotlinx.serialization.json)
        }

        androidMain.dependencies {
            implementation(libs.androidx.core.splashscreen)
            implementation(libs.androidx.activity.compose)
        }
    }
}

// Desktop launcher wiring (Plan 08 Task 5). Guarded by `isKmpStack` for the same reason the
// `jvm("desktop")` target itself is: the legacy stack is Android-only, so under `-Pstack=legacy` the
// desktop source set and this DSL must not exist at all.
//
// Kept to the single setting `:app:run` needs — `mainClass`. No `nativeDistributions` packaging
// (targetFormats/MSI/DMG/DEB), no proguard, no icons: the deliverable is a runnable app, not an
// installer. Configured here rather than in the convention plugin because the `compose.desktop`
// DSL is not reachable through the ComposeExtension accessor a precompiled script plugin gets.
if (isKmpStack) {
    compose.desktop {
        application {
            mainClass = "pl.mankevich.rnm.presentation.MainKt"
        }
    }
}
