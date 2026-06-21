// Plugin versions declared once here (apply false), applied without version in modules.
plugins {
    id("org.jetbrains.kotlin.multiplatform") version "2.1.10" apply false
    id("org.jetbrains.compose") version "1.7.3" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.1.10" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.1.10" apply false
    id("com.google.devtools.ksp") version "2.1.10-1.0.31" apply false
    // NOTE: Ktorfit dropped from the spike — ktorfit >= 2.4 requires KSP2 (>= 2.0.2), but Kotlin
    // 2.1.10 ships KSP 1.0.31, and the older ktorfit-ksp line never published a -1.0.31 build.
    // The spike uses plain Ktor instead (the ADR's listed alternative). To use Ktorfit in
    // remote_ktorfit, enable KSP2 or align the Kotlin/KSP/ktorfit matrix. See spike/README.md.
}
