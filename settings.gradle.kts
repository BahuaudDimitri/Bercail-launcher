pluginManagement {
    includeBuild("build-logic")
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

rootProject.name = "bercail"

include(":app")
include(":core:domain")
include(":core:designsystem")
include(":core:testing")
include(":data:settings")
include(":data:apps")
include(":data:media")
include(":data:messages")
include(":data:agenda")
include(":data:update")
include(":data:weather")
include(":data:companion")
include(":feature:home")
include(":feature:search")
include(":feature:settings")
include(":feature:companion")
include(":architecture")
