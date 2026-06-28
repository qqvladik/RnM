plugins {
    id("scripts.kmp-module-convention")
}

kotlin {
    compilerOptions {
        freeCompilerArgs.addAll(
            "-opt-in=kotlinx.coroutines.ExperimentalCoroutinesApi",
            "-opt-in=androidx.paging.ExperimentalPagingApi",
        )
    }
    sourceSets {
        commonMain.dependencies {
            api(project(":data_api"))
            implementation(project(":core"))
            implementation(project(":database_api"))
            implementation(project(":remote_api"))
            implementation(libs.androidx.paging.common)
        }
    }
}
