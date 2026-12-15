pluginManagement {
    includeBuild("build-logic")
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
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        // NewPipe Extractor and its nanojson fork are only published on JitPack.
        exclusiveContent {
            forRepository { maven("https://jitpack.io") { name = "JitPack" } }
            filter { includeGroup("com.github.TeamNewPipe") }
        }
    }
}

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

rootProject.name = "SimplePipe"

include(":app")
include(":baselineprofile")
include(":core:backup")
include(":core:data")
include(":core:database")
include(":core:designsystem")
include(":core:extractor")
include(":core:player")
include(":core:ui")
include(":feature:channel")
include(":feature:feed")
include(":feature:library")
include(":feature:player")
include(":feature:playlist")
include(":feature:search")
include(":feature:settings")
include(":feature:subscriptions")
