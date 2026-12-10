@file:Suppress("LeakingThis") // Following official Gradle guidance

package com.varabyte.kobwebx.gradle.bundlers.rollup

import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlerPlugin
import com.varabyte.kobweb.gradle.core.extensions.BundlerSettingsBlock
import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundlerBlock
import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundlers
import com.varabyte.kobwebx.gradle.bundlers.node.setUpNodeBundler
import org.gradle.api.Project
import org.gradle.api.provider.Property
import org.gradle.kotlin.dsl.getByType

/**
 * Lets a Kobweb project bundle its JS with Rollup, and makes [RollupBundlers] its default (see
 * `kobweb.bundlers.default`).
 *
 * The bundler can be configured via `kobweb { bundlers { rollup { ... } } }`.
 */
@Suppress("unused") // Found by Gradle via reflection
class KobwebRollupPlugin : KobwebBundlerPlugin() {
    override fun onApply(project: Project) {
        project.setUpNodeBundler(RollupBlock::class.java, RollupBundlers)
    }
}

/**
 * Settings for the Rollup bundler, configured via `kobweb { bundlers { rollup { ... } } }`.
 *
 * Rollup relies on additional plugins to bundle npm packages and to minify. These are released separately from Rollup
 * itself, each supporting a range of supported Rollup versions. Each has its own version setting.
 */
abstract class RollupBlock : NodeBundlerBlock(defaultVersion = "4.70.2") {
    /** The version of `@rollup/plugin-node-resolve`, which lets Rollup find npm packages. */
    abstract val nodeResolveVersion: Property<String>

    /** The version of `@rollup/plugin-commonjs`, which lets Rollup bundle npm packages written as CommonJS modules. */
    abstract val commonjsVersion: Property<String>

    /** The version of `@rollup/plugin-terser`, which minifies production bundles. */
    abstract val terserVersion: Property<String>

    override val extraNpmPackages
        get() = mapOf(
            "@rollup/plugin-node-resolve" to nodeResolveVersion,
            "@rollup/plugin-commonjs" to commonjsVersion,
            "@rollup/plugin-terser" to terserVersion,
        )

    init {
        nodeResolveVersion.convention("16.0.3")
        commonjsVersion.convention("29.1.0")
        terserVersion.convention("1.1.0")
    }
}

val BundlerSettingsBlock.rollup: RollupBlock
    get() = extensions.getByType<RollupBlock>()

/**
 * Bundlers that use [Rollup](https://rollupjs.org/).
 *
 * Requires [KobwebRollupPlugin].
 */
object RollupBundlers : NodeBundlers<RollupBundleTask>("rollup", RollupBundleTask::class.java)
