plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.serialization")
    id("com.google.devtools.ksp")
}

kotlin {
    jvmToolchain(21)

    jvm("desktop")
    // iOS targets are declared so the multiplatform structure is real; they only *compile* on
    // macOS/CI. On Windows only the desktop target is built (`:app:run`).
    iosX64()
    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            implementation(libs.coroutines.core)
            implementation(libs.serialization.json)
            implementation(libs.ktor.core)
            implementation(libs.ktor.contentNegotiation)
            implementation(libs.ktor.json)
            implementation(libs.ktor.logging)
            implementation(libs.kotlinInject.runtime)
        }
        val desktopMain by getting {
            dependencies {
                implementation(libs.ktor.okhttp)
            }
        }
        iosMain.dependencies {
            implementation(libs.ktor.darwin)
        }
    }
}

// kotlin-inject's KSP processor, per built target.
dependencies {
    add("kspDesktop", libs.kotlinInject.compiler)
    add("kspIosX64", libs.kotlinInject.compiler)
    add("kspIosArm64", libs.kotlinInject.compiler)
    add("kspIosSimulatorArm64", libs.kotlinInject.compiler)
}
