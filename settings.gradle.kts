pluginManagement {
    includeBuild("build-logic")
    repositories {
        gradlePluginPortal()
        google()
        mavenCentral()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "RnM"
include(":app")

val stack = providers.gradleProperty("stack").orNull?.lowercase() ?: "legacy"
val skipModules = if (stack == "kmp") setOf("remote_retrofit", "di_dagger") else setOf("remote_ktorfit", "di_kotlininject")

file("${rootProject.projectDir}/sources").listFiles()?.filter { it.isDirectory }
    ?.forEach { source ->
        source.listFiles()?.filter { it.isModule() && it.name !in skipModules }?.forEach { module ->
            include(":${module.name}")
            project(":${module.name}").projectDir = module
        }
    }

fun File.isModule(): Boolean = this.isDirectory && this.listFiles()?.any { file ->
    file.name.contains("build.gradle")
} ?: false
