plugins {
    id("scripts.kmp-module-convention")
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.kotlinx.serialization.json)
            implementation(project(":core"))
            api(libs.navigation.compose.mp)       // *Entry: NavDeepLink/navDeepLink + extends core_ui's TypesafeComposableFeatureEntry
            implementation(project(":core_ui"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
