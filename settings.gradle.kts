pluginManagement {
    repositories {
        google()
        maven("https://googleapis.com")
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        maven("https://googleapis.com")
        mavenCentral()
    }
}
rootProject.name = "GotifyWidgetApp"
include(":app")
