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

rootProject.name = "dayform"

include(":app")
include(":core:api")
include(":core:eventbus")
include(":core:registry")
include(":core:ui")
include(":core:kernel")
include(":plugins:tasks")
include(":plugins:calendar")
include(":plugins:growth")
include(":plugins:journal")
