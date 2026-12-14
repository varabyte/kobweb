// The integration tests pass in the repo Kobweb was just published to, and the versions it was built with, as Gradle
// properties, so this project always tests the current Kobweb build.

pluginManagement {
    repositories {
        // Only Kobweb comes from this repo, so nothing else stale there can leak into the test
        maven(providers.gradleProperty("kobweb.integrationTests.repo").get()) {
            content { includeGroupByRegex("com\\.varabyte\\..*") }
        }
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        maven(providers.gradleProperty("kobweb.integrationTests.repo").get()) {
            content { includeGroupByRegex("com\\.varabyte\\..*") }
        }
        mavenCentral()
        google()
    }

    versionCatalogs {
        create("libs") {
            version("kobweb", providers.gradleProperty("kobweb.integrationTests.version.kobweb").get())
            version("kotlin", providers.gradleProperty("kobweb.integrationTests.version.kotlin").get())
            version("compose-runtime", providers.gradleProperty("kobweb.integrationTests.version.composeRuntime").get())
            version("compose-html", providers.gradleProperty("kobweb.integrationTests.version.composeHtml").get())

            library("compose-runtime", "androidx.compose.runtime", "runtime").versionRef("compose-runtime")
            library("compose-html-core", "org.jetbrains.compose.html", "html-core").versionRef("compose-html")
            library("kobweb-api", "com.varabyte.kobweb", "kobweb-api").versionRef("kobweb")
            library("kobweb-core", "com.varabyte.kobweb", "kobweb-core").versionRef("kobweb")
            library("kobweb-worker", "com.varabyte.kobweb", "kobweb-worker").versionRef("kobweb")
            library("kobwebx-markdown", "com.varabyte.kobwebx", "kobwebx-markdown").versionRef("kobweb")

            plugin("kotlin-multiplatform", "org.jetbrains.kotlin.multiplatform").versionRef("kotlin")
            plugin("compose-compiler", "org.jetbrains.kotlin.plugin.compose").versionRef("kotlin")
            plugin("kobweb-application", "com.varabyte.kobweb.application").versionRef("kobweb")
            plugin("kobweb-library", "com.varabyte.kobweb.library").versionRef("kobweb")
            plugin("kobweb-worker", "com.varabyte.kobweb.worker").versionRef("kobweb")
            plugin("kobwebx-markdown", "com.varabyte.kobwebx.markdown").versionRef("kobweb")
        }
    }
}

rootProject.name = "kitchen-sink"

include(":site")
include(":sitelib")
include(":worker")
