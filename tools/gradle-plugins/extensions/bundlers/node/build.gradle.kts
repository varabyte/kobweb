plugins {
    id("kobweb-compilation-settings")
    alias(libs.plugins.kotlin.jvm)
    `java-library`
    id("com.varabyte.kobweb.internal.publish")
}

group = "com.varabyte.kobwebx.gradle"
version = libs.versions.kobweb.framework.get()

dependencies {
    compileOnly(gradleApi())
    compileOnly(gradleKotlinDsl())
    // Get access to Kotlin/JS targets, npm dependencies, and Node.js
    compileOnly(kotlin("gradle-plugin"))

    // Compile only - the core plugin should exist at runtime, provided by the Application (or Worker) plugin, which
    // bundler plugins must be applied alongside.
    compileOnly(projects.tools.gradlePlugins.core)
    // For ServerEnvironment enum (core provides it at runtime). Part of our API (see NodeBundleTask.environment), so
    // bundler plugins need it to compile too.
    compileOnlyApi(projects.common.kobwebCommon)
}

kobwebPublication {
    artifactName.set("Kobwebx Node Bundlers")
    artifactId.set("kobwebx-bundlers-node")
    description.set("Code shared by Kobweb's Node.js-based bundler plugins")
}
