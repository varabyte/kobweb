plugins {
    alias(libs.plugins.kotlin.multiplatform) apply false
    alias(libs.plugins.compose.compiler) apply false
    id("com.varabyte.kobweb.application") apply false
    id("com.varabyte.kobweb.library") apply false
    id("com.varabyte.kobweb.worker") apply false
    id("com.varabyte.kobwebx.markdown") apply false
    id("com.varabyte.kobwebx.bundlers.esbuild") apply false
    id("com.varabyte.kobwebx.bundlers.rolldown") apply false
}
