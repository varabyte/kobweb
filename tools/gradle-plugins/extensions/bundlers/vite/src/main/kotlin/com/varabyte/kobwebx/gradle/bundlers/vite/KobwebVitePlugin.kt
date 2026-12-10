package com.varabyte.kobwebx.gradle.bundlers.vite

import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlerPlugin
import com.varabyte.kobweb.gradle.core.extensions.BundlerSettingsBlock
import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundlerBlock
import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundlers
import com.varabyte.kobwebx.gradle.bundlers.node.setUpNodeBundler
import org.gradle.api.Project
import org.gradle.kotlin.dsl.getByType

/**
 * Lets a Kobweb project bundle its JS with Vite, and makes [ViteBundlers] its default (see `kobweb.bundlers.default`).
 *
 * The bundler can be configured via `kobweb { bundlers { vite { ... } } }`.
 */
@Suppress("unused") // Found by Gradle via reflection
class KobwebVitePlugin : KobwebBundlerPlugin() {
    override fun onApply(project: Project) {
        project.setUpNodeBundler(ViteBlock::class.java, ViteBundlers)
    }
}

/**
 * Settings for the Vite bundler, configured via `kobweb { bundlers { vite { ... } } }`.
 *
 * Kobweb requires Vite 8 or newer, which bundles with Rolldown.
 */
abstract class ViteBlock : NodeBundlerBlock(defaultVersion = "8.4.2")

val BundlerSettingsBlock.vite: ViteBlock
    get() = extensions.getByType<ViteBlock>()

/**
 * Bundlers that use [Vite](https://vite.dev/), which builds much faster than webpack.
 *
 * Requires [KobwebVitePlugin].
 */
object ViteBundlers : NodeBundlers<ViteBundleTask>("vite", ViteBundleTask::class.java)
