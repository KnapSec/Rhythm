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
        mavenCentral()
    }
}

rootProject.name = "Rhythm"

include(":app")

// Pure Kotlin/JVM modules. They deliberately do NOT apply the Android plugin, so an
// accidental `import android.*` fails to compile rather than quietly making the
// scheduling logic untestable without a device.
include(":core:model")
include(":core:schedule")

// Persistence. Android-flavoured because Room and DataStore need a Context.
include(":data")
