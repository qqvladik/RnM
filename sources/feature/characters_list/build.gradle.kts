plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-compose-convention")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.lifecycle.viewmodel.mp)         // SavedStateHandle, viewModelScope
            implementation(libs.lifecycle.runtime.compose.mp)   // collectAsStateWithLifecycle
            implementation(libs.androidx.paging.common)         // PagingData, cachedIn
            implementation(libs.androidx.paging.compose)        // collectAsLazyPagingItems, LazyPagingItems, itemKey

            api(project(":characters_list_api"))
            implementation(project(":character_detail_api"))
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
