package scripts

import com.android.build.gradle.LibraryExtension
import extensions.libs
import org.gradle.api.JavaVersion
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
}

configure<KotlinMultiplatformExtension> {
    jvmToolchain(21)

    androidTarget()        // publishes the variant legacy com.android.library modules consume
    jvm("desktop")
    iosArm64()
    iosSimulatorArm64()

    compilerOptions {
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }

    sourceSets.apply {
        commonMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
        }
    }
}

configure<LibraryExtension> {
    compileSdk = 35
    // namespace must mirror the package, same rule as android-module-convention
    namespace = "pl.mankevich.${name.replace("_", "")}"
    defaultConfig { minSdk = 23 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
    lint { disable += "EmptyNavDeepLink" }
}
