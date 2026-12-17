pluginManagement { repositories { google(); mavenCentral(); gradlePluginPortal() } }
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral(); maven("https://jitpack.io") }
    versionCatalogs {
        create("libs") { from(files("vendor/cloudstream/gradle/libs.versions.toml")) }
    }
}
rootProject.name = "Akashavani"
include(":app")
include(":cloudstream-api")
project(":cloudstream-api").projectDir = file("vendor/cloudstream/library")
