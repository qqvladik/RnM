plugins {
    id("scripts.kmp-module-convention")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":model"))
            implementation(libs.androidx.paging.common)
        }
    }
}
