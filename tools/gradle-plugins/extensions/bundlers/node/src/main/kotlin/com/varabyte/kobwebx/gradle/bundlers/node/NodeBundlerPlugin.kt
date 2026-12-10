package com.varabyte.kobwebx.gradle.bundlers.node

import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlerPlugin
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
 * A base class for plugins that add a Node.js-based bundler.
 *
 * For example:
 * ```
 * class MyBundlerPlugin : NodeBundlerPlugin(MyBundlerBlock::class.java, MyBundlers)
 * ```
 *
 * When applied, this registers [blockClass] as `kobweb.bundlers.<bundlerName>`, installs the bundler's npm packages at
 * the versions it configures (see [NodeBundlerBlock.version] and `NodeBundlerBlock.extraNpmPackages`), and makes
 * [bundlers] the project's default (see `kobweb.bundlers.default`).
 *
 * Taking over the default means most users can apply a single bundler plugin and be done. If several are applied, the
 * last one wins, and users can always choose explicitly via `kobweb.bundlers.default` or `kobweb.app.bundlers`.
 */
abstract class NodeBundlerPlugin(
    private val blockClass: Class<out NodeBundlerBlock>,
    private val bundlers: NodeBundlers<*>,
) : KobwebBundlerPlugin() {
    final override fun onApply(project: Project) {
        val bundlerSettings = project.kobwebBlock.extensions.getByType<BundlerSettingsBlock>()
        val block = bundlerSettings.extensions.create(bundlers.bundlerName, blockClass)
        project.addBundlerNpmDependency(bundlers.npmPackageName, block.version)
        block.extraNpmPackagesToInstall.forEach { [npmPackageName, version] ->
            project.addBundlerNpmDependency(npmPackageName, version)
        }
        bundlerSettings.default.set(bundlers)
    }
}

private fun Project.addBundlerNpmDependency(npmPackageName: String, version: Provider<String>) {
    buildTargets.withType<KotlinJsIrTarget>().configureEach { target ->
        kotlin.sourceSets.named(JsTarget(target).mainSourceSet) { sourceSet ->
            sourceSet.dependencies { npmDev(npmPackageName, version) }
        }
    }
}
