@file:Suppress("LeakingThis") // Following official Gradle guidance

package com.varabyte.kobweb.gradle.core.extensions

import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlers
import com.varabyte.kobweb.gradle.core.bundler.WebpackBundlers
import org.gradle.api.plugins.ExtensionAware
import org.gradle.api.provider.Property
import org.gradle.kotlin.dsl.create

/**
 * A block for configuring any bundlers this project can use.
 *
 * For example, `kobweb { bundlers { esbuild { ... } } }`.
 *
 * This block is mostly empty by default (besides [default]). Bundler plugins are expected to add their own settings
 * blocks here when applied.
 *
 * Only projects that bundle JS (applications and workers) have this block, where it will be generated as
 * `kobweb.bundlers` in both. Code elsewhere can access it via `extensions.getByType<BundlerSettingsBlock>()`.
 */
abstract class BundlerSettingsBlock : ExtensionAware {
    companion object {
        /** Adds this block to [kobwebBlock], for plugins of projects that bundle JS. */
        fun createIn(kobwebBlock: KobwebBlock): BundlerSettingsBlock {
            return kobwebBlock.extensions.create<BundlerSettingsBlock>("bundlers")
        }
    }

    /**
     * The bundlers this project uses, unless `kobweb.app.bundlers` or `kobweb.worker.bundler` choose otherwise.
     *
     * This defaults to [WebpackBundlers], the bundler the Kotlin Gradle Plugin has always used, though applying a
     * bundler plugin changes it to that plugin's bundler.
     */
    abstract val default: Property<KobwebBundlers>

    init {
        default.convention(WebpackBundlers)
    }
}
