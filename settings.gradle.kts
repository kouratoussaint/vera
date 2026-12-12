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
// Vera Mobile (M0) : protocole de liaison commun à Vera et au téléphone
include(":core:sync")
include(":feature:greeting")
include(":feature:speed")
include(":feature:assistant")
include(":feature:followup")
include(":feature:obd")
include(":feature:launcher")
// Vera Mobile : appli compagnon pour le téléphone (ADR 0041)
include(":mobile")
