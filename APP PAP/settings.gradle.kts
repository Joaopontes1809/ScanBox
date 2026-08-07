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

rootProject.name = "App"
include(":app")

// ==== Toolchain Download Repository (para Java 11) ====
gradle.settingsEvaluated {
    val javaToolchainRepository = "https://services.gradle.org/distributions/"
    System.setProperty("org.gradle.java.installations.auto-download", "true")
    System.setProperty("org.gradle.java.installations.auto-download-repo", javaToolchainRepository)
}
