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
