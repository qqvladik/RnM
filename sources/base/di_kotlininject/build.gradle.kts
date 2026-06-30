plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kotlininject-convention")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(project(":core"))
            implementation(project(":core_ui"))
            implementation(project(":dependencies"))

            implementation(project(":data"))
            implementation(project(":data_api"))
            implementation(project(":domain"))
            implementation(project(":domain_api"))
            implementation(project(":database_room"))
            implementation(project(":database_api"))
            implementation(project(":remote_api"))
            implementation(project(":remote_ktorfit"))

            implementation(project(":characters_list"))
            implementation(project(":character_detail"))
            implementation(project(":episodes_list"))
            implementation(project(":episode_detail"))
            implementation(project(":locations_list"))
            implementation(project(":location_detail"))

            implementation(project(":characters_list_api"))
            implementation(project(":character_detail_api"))
            implementation(project(":episodes_list_api"))
            implementation(project(":episode_detail_api"))
            implementation(project(":locations_list_api"))
            implementation(project(":location_detail_api"))

            implementation(libs.lifecycle.viewmodel.mp)   // ViewModel, SavedStateHandle
            implementation(libs.androidx.room.runtime)    // Room.databaseBuilder in the actuals
            implementation(libs.ktor.client.core)         // HttpClient type in NetworkKiModule
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
