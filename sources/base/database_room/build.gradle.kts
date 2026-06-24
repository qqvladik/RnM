plugins {
    id("scripts.kmp-module-convention")
    id("scripts.room-kmp-convention")
    id("scripts.kmp-dagger-android-convention") // TEMPORARY: androidMain Dagger shim, removed in Plan 07
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":database_api"))
            implementation(project(":core"))
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
        androidMain.dependencies {
            // TEMPORARY: withTransaction for the androidMain Transaction shim; removed in Plan 07.
            implementation(libs.androidx.room.ktx)
        }
    }
}
