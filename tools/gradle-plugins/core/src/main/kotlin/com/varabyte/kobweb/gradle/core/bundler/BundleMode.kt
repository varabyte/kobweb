package com.varabyte.kobweb.gradle.core.bundler

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Whether a bundle is for development or production.
 *
 * Serialized as "development" or "production", because this is how bundlers (e.g., webpack and vite) tend to name their
 * modes.
 */
@Serializable
enum class BundleMode {
    @SerialName("development")
    DEV,

    @SerialName("production")
    PROD,
}

/** The mode's full name, as used in task names, e.g. "Development" in `kobwebDevelopmentAppBundle`. */
fun BundleMode.toDisplayString() = when (this) {
    BundleMode.DEV -> "Development"
    BundleMode.PROD -> "Production"
}
