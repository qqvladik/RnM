plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-compose-convention")
    id("scripts.kmp-dagger-android-convention") // TEMPORARY: androidMain Dagger shim, removed in Plan 07
    alias(libs.plugins.atomicfu)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":design_system"))
            implementation(project(":core"))               // Logger seam
            implementation(libs.lifecycle.viewmodel.mp)        // MviViewModel: ViewModel + viewModelScope
            implementation(libs.lifecycle.runtime.compose.mp)  // MviContainer: collectAsStateWithLifecycle
            implementation(libs.coil.kt.compose)               // coil3 AsyncImage (multiplatform)
            implementation(libs.atomicfu)                      // SideEffects
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            // TEMPORARY shim (removed Plan 07): navigation SPI + Dagger ViewModel factory + image fetcher.
            implementation(libs.androidx.navigation.compose)       // FeatureEntry / entries / NavHostControllerExt
            implementation(libs.lifecycle.viewmodel.compose.mp)    // daggerViewModel: viewModel{} + createSavedStateHandle
            implementation(libs.coil.kt.network.okhttp)            // legacy Android image fetcher (was applyCoil())
        }
    }
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.animation.ExperimentalSharedTransitionApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.foundation.layout.ExperimentalLayoutApi",
            "-opt-in=androidx.compose.ui.ExperimentalComposeUiApi",
        )
    }
}
