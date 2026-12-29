pluginManagement {
  resolutionStrategy {
    eachPlugin {
      if (requested.id.id == "io.github.takahirom.roborazzi") {
        // Resolve the published plugin implementation from Maven Central directly,
        // avoiding a separate plugin-marker lookup while retaining the same version.
        useModule("io.github.takahirom.roborazzi:roborazzi-gradle-plugin:${requested.version}")
      }
    }
  }
  repositories {
    google {
      content {
        includeGroupByRegex("com.android.*")
        includeGroupByRegex("com.google.*")
        includeGroupByRegex("androidx.*")
      }
    }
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

rootProject.name = "AbuAhmed Diesel Station Pro"
include(":app")
