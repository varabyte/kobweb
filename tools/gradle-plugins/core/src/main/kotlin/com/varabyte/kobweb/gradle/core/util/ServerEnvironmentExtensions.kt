package com.varabyte.kobweb.gradle.core.util

import com.varabyte.kobweb.server.api.ServerEnvironment

/** The environment's full name, as used in task names, e.g. "Development" in `kobwebDevelopmentAppBundle`. */
fun ServerEnvironment.toDisplayString() = when (this) {
    ServerEnvironment.DEV -> "Development"
    ServerEnvironment.PROD -> "Production"
}
