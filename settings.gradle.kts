pluginManagement {
    repositories {
        google()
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

rootProject.name = "vera"

include(":app")
include(":core:nlu")
include(":core:voice")
include(":core:support")
include(":feature:greeting")
include(":feature:speed")
include(":feature:assistant")
include(":feature:followup")
include(":feature:obd")
include(":feature:launcher")
