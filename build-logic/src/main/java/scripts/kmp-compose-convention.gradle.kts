package scripts

import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.getByType
import org.jetbrains.compose.ComposeExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension

// Compose Multiplatform base for a `shared-compose` module. Applies the Compose compiler + the
// org.jetbrains.compose plugin and puts the CMP UI artifacts on commonMain. Applied ON TOP OF
// kmp-module-convention (which declares the targets). Does NOT add lifecycle/navigation — those are
// core_ui-only (Plan 06b). The typed `compose { }` accessor is not generated for precompiled script
// plugins, so we resolve the ComposeExtension explicitly.
plugins {
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

val compose = extensions.getByType<ComposeExtension>().dependencies

configure<KotlinMultiplatformExtension> {
    sourceSets.apply {
        commonMain.dependencies {
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)   // CMP 1.10+ no longer brings material icons transitively via compose.material3
            implementation(compose.components.resources)        // generates the `Res` accessor
            implementation(compose.components.uiToolingPreview)  // CMP @Preview
        }
    }
}
