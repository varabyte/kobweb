package com.varabyte.kobwebx.gradle.bundlers.node

import com.varabyte.kobweb.gradle.core.extensions.BundlerSettingsBlock
import com.varabyte.kobweb.gradle.core.extensions.kobwebBlock
import com.varabyte.kobweb.gradle.core.kmp.JsTarget
import com.varabyte.kobweb.gradle.core.kmp.buildTargets
import com.varabyte.kobweb.gradle.core.kmp.kotlin
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrTarget

/**
 * Sets up a Node.js-based bundler plugin.
 *
 * This should only be called after an application or worker plugin has been applied, as only those kinds of projects
 * have the [BundlerSettingsBlock] that this needs.
 *
 * This registers [blockClass] as `kobweb.bundlers.<bundlerName>`, installs the bundler's npm packages at the versions
 * it configures (see [NodeBundlerBlock.version] and `NodeBundlerBlock.extraNpmPackages`), and makes [bundlers] this
 * project's default (see `kobweb.bundlers.default`).
 *
 * Taking over the default means most users can apply a single bundler plugin and be done. If several are applied, the
 * last one wins, and users can always choose explicitly via `kobweb.bundlers.default` or `kobweb.app.bundlers`.
 */
fun <B : NodeBundlerBlock> Project.setUpNodeBundler(blockClass: Class<B>, bundlers: NodeBundlers<*>) {
    val bundlerSettings = kobwebBlock.extensions.getByType<BundlerSettingsBlock>()
    val block = bundlerSettings.extensions.create(bundlers.bundlerName, blockClass)
    addBundlerNpmDependency(bundlers.npmPackageName, block.version)
    block.extraNpmPackagesToInstall.forEach { [npmPackageName, version] ->
        addBundlerNpmDependency(npmPackageName, version)
    }
    bundlerSettings.default.set(bundlers)
}

private fun Project.addBundlerNpmDependency(npmPackageName: String, version: Provider<String>) {
    buildTargets.withType<KotlinJsIrTarget>().configureEach { target ->
        kotlin.sourceSets.named(JsTarget(target).mainSourceSet) { sourceSet ->
            sourceSet.dependencies { npmDev(npmPackageName, version) }
        }
    }
}
