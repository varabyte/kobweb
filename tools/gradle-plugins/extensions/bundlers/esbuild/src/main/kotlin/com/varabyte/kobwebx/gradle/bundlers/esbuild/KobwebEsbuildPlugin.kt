package com.varabyte.kobwebx.gradle.bundlers.esbuild

import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlerPlugin
import com.varabyte.kobweb.gradle.core.extensions.BundlerSettingsBlock
import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundlerBlock
import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundlers
import com.varabyte.kobwebx.gradle.bundlers.node.setUpNodeBundler
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType

/**
 * Lets a Kobweb project bundle its JS with esbuild, and makes [EsbuildBundlers] its default (see
 * `kobweb.bundlers.default`).
 *
 * The bundler can be configured via `kobweb { bundlers { esbuild { ... } } }`.
 */
@Suppress("unused") // Found by Gradle via reflection
class KobwebEsbuildPlugin : KobwebBundlerPlugin() {
    override fun onApply(project: Project) {
        project.setUpNodeBundler(EsbuildBlock::class.java, EsbuildBundlers)
    }
}

/** Settings for the esbuild bundler, configured via `kobweb { bundlers { esbuild { ... } } }`. */
abstract class EsbuildBlock : NodeBundlerBlock(defaultVersion = "0.28.2")

val BundlerSettingsBlock.esbuild: EsbuildBlock
    get() = extensions.getByType<EsbuildBlock>()

/**
 * Bundlers that use [esbuild](https://esbuild.github.io/), which builds much faster than webpack.
 *
 * Requires [KobwebEsbuildPlugin].
 */
object EsbuildBundlers : NodeBundlers<EsbuildBundleTask>("esbuild", EsbuildBundleTask::class.java)
