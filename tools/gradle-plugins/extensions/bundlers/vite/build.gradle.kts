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
        create("kobwebxBundlersVite") {
            id = "com.varabyte.kobwebx.bundlers.vite"
            displayName = "Kobwebx Vite Bundler Plugin"
            description = "Lets a Kobweb project bundle its JS with Vite."
            implementationClass = "com.varabyte.kobwebx.gradle.bundlers.vite.KobwebVitePlugin"

            kobwebPublication {
                artifactName.set(this@create.displayName)
                description.set(this@create.description)
            }
        }
    }
}
