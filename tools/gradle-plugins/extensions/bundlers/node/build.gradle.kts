plugins {
    id("kobweb-compilation-settings")
    alias(libs.plugins.kotlin.jvm)
    id("com.varabyte.kobweb.internal.publish")
    alias(libs.plugins.kotlinx.serialization)
}

group = "com.varabyte.kobwebx.gradle"
version = libs.versions.kobweb.framework.get()

dependencies {
    compileOnly(gradleApi())
    compileOnly(gradleKotlinDsl())
    // Get access to Kotlin/JS targets, npm dependencies, and Node.js
    compileOnly(kotlin("gradle-plugin"))

    implementation(libs.kotlinx.serialization.json)

    // Compile only - the core plugin should exist at runtime, provided by the Application (or Worker) plugin, which
    // bundler plugins must be applied alongside.
    compileOnly(projects.tools.gradlePlugins.core)
}

kobwebPublication {
    artifactName.set("Kobwebx Node Bundlers")
    artifactId.set("kobwebx-bundlers-node")
    description.set("Code shared by Kobweb's Node.js-based bundler plugins")
}
