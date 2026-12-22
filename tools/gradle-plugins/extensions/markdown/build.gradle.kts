plugins {
    id("kobweb-compilation-settings")
    alias(libs.plugins.kotlin.jvm)
    id("kobweb-gradle-portal")
    id("com.varabyte.kobweb.internal.publish")
}

group = "com.varabyte.kobwebx.gradle"
version = libs.versions.kobweb.framework.get()

dependencies {
    // Get access to Kotlin multiplatform source sets
    compileOnly(kotlin("gradle-plugin"))

    implementation(libs.bundles.commonmark)
    implementation(libs.jsoup)
    implementation(libs.kaml)

    implementation(projects.common.kobwebCommon)
    implementation(projects.common.kobwebxFrontmatter) {
        // Dokka interferes with fetching the expected JVM configuration from multiplatform resources
        //youtrack.jetbrains.com/issue/KT-72019/DGP-v2-Gradle-resolution-uses-dokka-configurations-instead-of-jvmRuntimeElements
        targetConfiguration ="jvmRuntimeElements"
    }

    // Compile only - the plugin itself should exist at runtime, provided by either the
    // Library or Application plugin.
    compileOnly(projects.tools.gradlePlugins.core)

    testImplementation(kotlin("test"))
    testImplementation(libs.truthish)
    // Tests construct plugin classes directly, so they need at runtime what the Kobweb plugins otherwise provide
    testImplementation(projects.tools.gradlePlugins.core)
    // Provided by Gradle in real builds
    testRuntimeOnly(gradleKotlinDsl())
}

gradlePlugin {
    plugins {
        create("kobwebxMarkdown") {
            id = "com.varabyte.kobwebx.markdown"
            displayName = "Kobwebx Markdown Plugin"
            description = "Adds markdown support to a Kobweb project."
            implementationClass = "com.varabyte.kobwebx.gradle.markdown.KobwebMarkdownPlugin"

            kobwebPublication {
                artifactName.set(this@create.displayName)
                description.set(this@create.description)
            }
        }
    }
}
