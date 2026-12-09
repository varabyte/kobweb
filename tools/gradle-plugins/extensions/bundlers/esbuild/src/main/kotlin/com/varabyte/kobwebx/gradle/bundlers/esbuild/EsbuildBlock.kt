@file:Suppress("LeakingThis") // Following official Gradle guidance

package com.varabyte.kobwebx.gradle.bundlers.esbuild

import com.varabyte.kobweb.gradle.core.extensions.BundlerSettingsBlock
import org.gradle.api.provider.Property
import org.gradle.kotlin.dsl.getByType

/** Settings for the esbuild bundler, configured via `kobweb { bundlers { esbuild { ... } } }`. */
abstract class EsbuildBlock {
    /**
     * The version of the `esbuild` npm package to bundle with.
     *
     * Kobweb was tested against the default version. Other 0.x versions may work, but esbuild can change its JS API
     * between minor versions.
     */
    abstract val version: Property<String>

    init {
        version.convention("0.28.2")
    }
}

val BundlerSettingsBlock.esbuild: EsbuildBlock
    get() = extensions.getByType<EsbuildBlock>()
