pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
}

// Standalone, isolated from the root RnM build (not referenced by the root settings.gradle.kts),
// so the legacy Android app keeps building untouched. See docs/decisions/007-kmp-migration.md.
rootProject.name = "rnm-kmp-spike"

include(":network")
include(":app")
