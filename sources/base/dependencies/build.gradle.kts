plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-compose-convention")   // staticCompositionLocalOf (compose.runtime)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":core"))         // re-exported util/Constants used by features
            api(project(":core_ui"))      // NavigationProvider + ViewModelFactory
            api(project(":domain_api"))   // DomainProvider + use-case interfaces
        }
    }
}
