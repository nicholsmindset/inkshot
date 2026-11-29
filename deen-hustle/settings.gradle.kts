pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Google's official Maven Central mirror, used only for Robolectric: Maven Central
        // rate-limits (HTTP 429) its 165 MB nativeruntime jar on some CI/cloud networks.
        maven("https://maven-central.storage-download.googleapis.com/maven2") {
            name = "GoogleMavenCentralMirror"
            content { includeGroup("org.robolectric") }
        }
        mavenCentral()
    }
}

rootProject.name = "DeenHustle"

include(":core", ":data", ":alarms", ":app")
