plugins {
    id("kobweb-compilation-settings")
    alias(libs.plugins.kotlin.jvm)
    id("kobweb-gradle-portal")
    id("com.varabyte.kobweb.internal.publish")
}

group = "com.varabyte.kobwebx.gradle"
version = libs.versions.kobweb.framework.get()

dependencies {
    implementation(projects.tools.gradlePlugins.extensions.bundlers.node)

    // Compile only - the core plugin should exist at runtime, provided by the Application (or Worker) plugin, which
    // this plugin must be applied alongside.
    compileOnly(projects.tools.gradlePlugins.core)
}

gradlePlugin {
    plugins {
        create("kobwebxBundlersEsbuild") {
            id = "com.varabyte.kobwebx.bundlers.esbuild"
            displayName = "Kobwebx esbuild Bundler Plugin"
            description = "Lets a Kobweb project bundle its JS with esbuild."
            implementationClass = "com.varabyte.kobwebx.gradle.bundlers.esbuild.KobwebEsbuildPlugin"

            kobwebPublication {
                artifactName.set(this@create.displayName)
                description.set(this@create.description)
            }
        }
    }
}
