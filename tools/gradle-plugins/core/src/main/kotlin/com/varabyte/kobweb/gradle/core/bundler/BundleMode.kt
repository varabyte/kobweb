package com.varabyte.kobweb.gradle.core.bundler

/** Whether a bundle is for development or production. */
enum class BundleMode {
    DEV,
    PROD,
}

/** The mode's full name, as used in task names, e.g. "Development" in `kobwebDevelopmentAppBundle`. */
fun BundleMode.toDisplayString() = when (this) {
    BundleMode.DEV -> "Development"
    BundleMode.PROD -> "Production"
}
