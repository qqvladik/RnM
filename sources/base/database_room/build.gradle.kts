plugins {
    id("scripts.kmp-module-convention")
    id("scripts.room-kmp-convention")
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
    }
}
