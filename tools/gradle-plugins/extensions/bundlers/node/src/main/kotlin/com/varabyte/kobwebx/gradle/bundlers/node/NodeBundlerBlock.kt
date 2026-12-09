@file:Suppress("LeakingThis") // Following official Gradle guidance

package com.varabyte.kobwebx.gradle.bundlers.node

import org.gradle.api.provider.Property

/**
 * Settings shared by all Node.js-based bundlers.
 *
 * For example, `kobweb { bundlers { esbuild { version = "0.28.2" } } }`.
 *
 * Implementers should extend this, optionally adding more properties, and pass their subclass to [setUpNodeBundler],
 * which registers it. A typed accessor lets build scripts reach it:
 *
 * ```
 * abstract class MyBundlerBlock : NodeBundlerBlock(defaultVersion = "1.2.3")
 *
 * val BundlerSettingsBlock.myBundler: MyBundlerBlock
 *     get() = extensions.getByType<MyBundlerBlock>()
 * ```
 *
 * @param defaultVersion The version of the bundler's npm package that Kobweb was tested against.
 */
abstract class NodeBundlerBlock(defaultVersion: String) {
    /**
     * The version of the bundler's npm package.
     *
     * This defaults to the version Kobweb was tested against. Other versions may work, but bundlers can change their JS
     * APIs between versions.
     */
    abstract val version: Property<String>

    init {
        version.convention(defaultVersion)
    }
}
