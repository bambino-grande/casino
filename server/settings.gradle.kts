pluginManagement {
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        mavenCentral()
    }
}

rootProject.name = "kazik-server"

listOf(
    "common",
    "contracts",
    "identity-service",
    "wallet-service",
    "payments-service",
    "games-service",
    "rewards-service",
    "e2e-tests",
).filter { file(it).isDirectory }
    .forEach { include(it) }
