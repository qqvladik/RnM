plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-compose-convention")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.compose.material3.adaptive.navigationSuite)
        }
        @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
        desktopTest.dependencies {
            implementation(compose.uiTest)
            implementation(compose.desktop.currentOs)
            implementation(kotlin("test"))
        }
    }
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=androidx.compose.animation.ExperimentalSharedTransitionApi",
            "-opt-in=androidx.compose.material3.ExperimentalMaterial3Api",
            "-opt-in=androidx.compose.ui.ExperimentalComposeUiApi",
        )
    }
}

// Deterministic package for the generated resource accessor, so commonMain imports `Res` by a fixed path.
compose.resources {
    publicResClass = true
    packageOfResClass = "pl.mankevich.designsystem.resources"
    generateResClass = always
}
