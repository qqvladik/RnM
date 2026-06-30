package scripts

import extensions.libs
import org.gradle.kotlin.dsl.dependencies

// Applied ONLY to di_kotlininject (and, post-legacy-retirement, any anvil-contributing module).
// kotlin-inject's KSP processor runs per target — the generated `Component::class.create()` is a
// per-platform artifact (spike finding #3). Applied on top of kmp-module-convention.
plugins {
    id("com.google.devtools.ksp")
}

dependencies {
    add("commonMainImplementation", libs.kotlinInject.runtime)
    add("kspAndroid", libs.kotlinInject.compiler)
    add("kspDesktop", libs.kotlinInject.compiler)
    add("kspIosX64", libs.kotlinInject.compiler)
    add("kspIosArm64", libs.kotlinInject.compiler)
    add("kspIosSimulatorArm64", libs.kotlinInject.compiler)
}
