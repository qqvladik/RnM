plugins {
    id("scripts.android-module-convention")
    id("scripts.dagger-convention")
}

// di_dagger is the ONLY legacy module (besides remote_retrofit) that knows Dagger exists. It holds
// the entire @Component/@Module/multibinding graph relocated out of every impl/feature module's
// androidMain shim (ADR 007 §3). androidMain-only, com.android.library — legacy stack is Android-only.
dependencies {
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
    implementation(project(":remote_retrofit"))

    implementation(project(":characters_list"))
    implementation(project(":character_detail"))
    implementation(project(":episodes_list"))
    implementation(project(":episode_detail"))
    implementation(project(":locations_list"))
    implementation(project(":location_detail"))

    implementation(libs.lifecycle.viewmodel.mp)   // DaggerViewModelFactory: ViewModel + SavedStateHandle
    implementation(libs.androidx.room.runtime)     // RoomModule: Room.databaseBuilder + useWriterConnection (driver-based transactions)
}
