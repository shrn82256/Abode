// Resolve Android tooling and restrict vendor repositories to vendor packages.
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
        for (repo in listOf("maven-releases", "maven-commercial-releases")) {
            maven("https://maven-other.tuya.com/repository/$repo/") {
                content { includeGroupByRegex("com[.](thingclips|tuya).*") }
            }
        }
    }
}

rootProject.name = "Abode"

include(":app")
