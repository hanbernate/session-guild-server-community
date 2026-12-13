rootProject.name = "guild-server"

pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    // A single place owns repositories. A module that needs an extra repository
    // must add it here so the enterprise build can mirror it as one unit.
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

include("guild-api")
include("guild-server-community")
