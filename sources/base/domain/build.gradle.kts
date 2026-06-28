plugins {
    id("scripts.kmp-module-convention")
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(project(":domain_api"))
            implementation(project(":core"))
            implementation(project(":data_api"))
            implementation(libs.androidx.paging.common)
        }
        commonTest.dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
