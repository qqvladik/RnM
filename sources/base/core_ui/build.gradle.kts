plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-compose-convention")
    alias(libs.plugins.atomicfu)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":design_system"))
            implementation(project(":core"))                   // Logger seam
            implementation(libs.lifecycle.viewmodel.mp)        // MviViewModel: ViewModel + viewModelScope
            implementation(libs.lifecycle.runtime.compose.mp)  // MviContainer: collectAsStateWithLifecycle
            implementation(libs.lifecycle.viewmodel.compose.mp) // rememberFeatureViewModel: viewModel{} + createSavedStateHandle
            implementation(libs.navigation.compose.mp)         // navigation SPI: FeatureEntry / entries / NavHostControllerExt
            implementation(libs.coil.kt.compose)               // coil3 AsyncImage (multiplatform)
            implementation(libs.atomicfu)                      // SideEffects
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
        androidMain.dependencies {
            implementation(libs.coil.kt.network.okhttp)        // legacy Android image fetcher (was applyCoil())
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

// Deterministic package for the generated resource accessor, so commonMain imports `Res` by a fixed path.
compose.resources {
    publicResClass = true
    packageOfResClass = "pl.mankevich.coreui.resources"
    generateResClass = always
}
