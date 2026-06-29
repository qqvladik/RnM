plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-compose-convention")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.lifecycle.viewmodel.mp)         // SavedStateHandle
            implementation(libs.lifecycle.runtime.compose.mp)   // collectAsStateWithLifecycle
            implementation(libs.coil.kt.compose)                // coil3 AsyncImage (multiplatform)

            api(project(":character_detail_api"))
            implementation(project(":characters_list_api"))
            implementation(project(":location_detail_api"))
            implementation(project(":episode_detail_api"))
            implementation(project(":dependencies"))
        }
    }
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.animation.ExperimentalSharedTransitionApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
        )
    }
}
