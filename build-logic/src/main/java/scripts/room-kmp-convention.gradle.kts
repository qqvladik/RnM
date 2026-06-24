package scripts

import androidx.room.gradle.RoomExtension
import com.google.devtools.ksp.gradle.KspExtension
import extensions.libs
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

// Room 2.7 KMP for a `shared` module: applies the Room + KSP plugins, puts room-runtime and the
// bundled SQLite driver on commonMain, and runs the Room KSP compiler on every target (android,
// desktop, all three iOS) so the generated DAO impls + the RnmDatabaseConstructor `actual` exist
// per platform. Replaces the android-only `room-convention` for database_room. Room does NOT need
// kspCommonMainMetadata (unlike kotlin-inject) — it generates per-target actuals.
plugins {
    id("androidx.room")
    id("com.google.devtools.ksp")
}

configure<RoomExtension> {
    schemaDirectory("$projectDir/schemas")
}

configure<KspExtension> {
    arg("room.generateKotlin", "true")
}

dependencies {
    add("commonMainImplementation", libs.androidx.room.runtime)
    add("commonMainImplementation", libs.androidx.sqlite.bundled)
    add("kspAndroid", libs.androidx.room.compiler)
    add("kspDesktop", libs.androidx.room.compiler)
    add("kspIosX64", libs.androidx.room.compiler)
    add("kspIosArm64", libs.androidx.room.compiler)
    add("kspIosSimulatorArm64", libs.androidx.room.compiler)
}
