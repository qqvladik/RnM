plugins {
    id("scripts.kmp-module-convention")
    id("scripts.kmp-dagger-android-convention") // TEMPORARY: androidMain Dagger shim, removed in Plan 07
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(libs.androidx.paging.common)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
