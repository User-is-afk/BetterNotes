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

rootProject.name = "BetterNotes"

include(
    ":app",
    ":core-model",
    ":core-storage",
    ":design",
    ":ink",
    ":editor",
    ":library",
    ":settings",
    ":pdf",
    ":backup",
    ":browser",
    ":chatgpt",
)
