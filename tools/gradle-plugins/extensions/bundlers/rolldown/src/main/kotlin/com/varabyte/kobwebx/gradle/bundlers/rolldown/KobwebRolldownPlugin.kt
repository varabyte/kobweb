package com.varabyte.kobwebx.gradle.bundlers.rolldown

import com.varabyte.kobweb.gradle.core.extensions.BundlerSettingsBlock
import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundlerBlock
import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundlerPlugin
import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundlers
import org.gradle.kotlin.dsl.getByType

/**
 * Lets a Kobweb project bundle its JS with Rolldown, and makes [RolldownBundlers] its default (see
 * `kobweb.bundlers.default`).
 *
 * The bundler can be configured via `kobweb { bundlers { rolldown { ... } } }`.
 */
@Suppress("unused") // Found by Gradle via reflection
class KobwebRolldownPlugin : NodeBundlerPlugin(RolldownBlock::class.java, RolldownBundlers)

/** Settings for the Rolldown bundler, configured via `kobweb { bundlers { rolldown { ... } } }`. */
abstract class RolldownBlock : NodeBundlerBlock(defaultVersion = "1.5.0")

val BundlerSettingsBlock.rolldown: RolldownBlock
    get() = extensions.getByType<RolldownBlock>()

/**
 * Bundlers that use [Rolldown](https://rolldown.rs/), the bundler behind Vite, which builds much faster than webpack.
 *
 * Requires [KobwebRolldownPlugin].
 */
object RolldownBundlers : NodeBundlers<RolldownBundleTask>("rolldown", RolldownBundleTask::class.java)
