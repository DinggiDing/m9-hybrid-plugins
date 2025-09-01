pluginManagement {
    repositories { gradlePluginPortal(); google(); mavenCentral() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "M9HybridPlugins"
include(":app")
include(":core:plugin-api")
include(":core:registry")
include(":core:repo")
include(":core:store")
include(":plugins:healthconnect")
include(":plugins:samsunghealth")
include(":plugins:sensor")
include(":plugins:external-sample")
include(":plugins:manual")
