import com.varabyte.kobweb.gradle.worker.util.configAsKobwebWorker

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlinx.serialization)
    id("com.varabyte.kobweb.worker")
    // Bundle with esbuild rather than webpack, so the playground exercises a worker loaded as an ES module
    id("com.varabyte.kobwebx.bundlers.esbuild")
}

group = "playground.worker"
version = "1.0-SNAPSHOT"

kobweb {
    kspProcessorDependency.set("com.varabyte.kobweb:worker-processor")
}

kotlin {
    configAsKobwebWorker("countdown-worker")
    sourceSets {
        jsMain.dependencies {
            api(libs.kotlinx.serialization.json)
            implementation("com.varabyte.kobweb:kobweb-worker")
            implementation("com.varabyte.kobwebx:kobwebx-serialization-kotlinx")
            implementation("com.varabyte.kobweb:browser-ext")
        }
    }
}
