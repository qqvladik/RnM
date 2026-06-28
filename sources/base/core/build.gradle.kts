plugins {
    id("scripts.kmp-module-convention")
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
