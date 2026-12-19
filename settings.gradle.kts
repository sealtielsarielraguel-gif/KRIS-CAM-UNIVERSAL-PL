pluginManagement {
  repositories {
    google {
      content {
        includeGroupByRegex("com\\.android.*")
        includeGroupByRegex("com\\.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
    mavenCentral()
    gradlePluginPortal()
  }
}

// Foojay toolchain auto-resolution is not needed: CI pins JDK 21 explicitly,
// and this project does not declare Java/Kotlin toolchains. Avoid resolving
// an unnecessary settings plugin before the Android build can start.

dependencyResolutionManagement {
  repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
  repositories {
    google()
    // Mirror Maven Central to reduce transient HTTP 429 responses from repo.maven.apache.org.
    maven {
      url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
    }
    mavenCentral()
  }
}

rootProject.name = "KRIS CAM UNIVERSAL PL"

include(":app")
