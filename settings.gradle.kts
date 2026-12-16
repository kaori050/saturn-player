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
        maven("https://jitpack.io") {
            content {
                includeGroup("com.github.anilbeesetti.nextlib")
                includeGroup("com.github.TeamNewPipe")
                includeGroup("com.github.teamnewpipe")
            }
        }
    }
}
rootProject.name = "x-player-for-phone"
include(":app")
