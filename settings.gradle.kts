pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
    }
    versionCatalogs {
        create("libs") {
            from(files("app/gradle/libs.versions.toml"))
        }
    }
}

rootProject.name = "recyclens"

include(":shared")
include(":androidApp")
project(":shared").projectDir = file("app/shared")
project(":androidApp").projectDir = file("app/androidApp")
