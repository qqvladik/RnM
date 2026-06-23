package scripts

import extensions.libs
import org.gradle.kotlin.dsl.dependencies

// TEMPORARY (Plan 04 → removed in Plan 07): wires Dagger into a KMP module's ANDROID target only,
// so commonMain/desktopMain/iosMain stay framework-free. Applied by core/data/domain alongside
// kmp-module-convention while the Dagger graph still lives in their androidMain source sets.
plugins {
    id("com.google.devtools.ksp")
}

dependencies {
    add("androidMainImplementation", libs.dagger.core)
    add("kspAndroid", libs.dagger.compiler)
}
