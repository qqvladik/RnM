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
