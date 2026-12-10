package com.varabyte.kobwebx.gradle.bundlers.node

import com.varabyte.kobweb.gradle.core.KobwebCorePlugin
import com.varabyte.kobweb.gradle.core.extensions.bundlers
import com.varabyte.kobweb.gradle.core.extensions.kobwebBlock
import com.varabyte.kobweb.gradle.core.kmp.JsTarget
import com.varabyte.kobweb.gradle.core.kmp.buildTargets
import com.varabyte.kobweb.gradle.core.kmp.kotlin
import org.gradle.api.Project
import org.gradle.api.provider.Provider
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrTarget

/**
 * Sets up a Node.js-based bundler plugin once the Kobweb core plugin is applied.
 *
 * This registers [blockClass] as `kobweb.bundlers.<bundlerName>`, installs the bundler's npm packages at the versions
 * it configures (see [NodeBundlerBlock.version] and `NodeBundlerBlock.extraNpmPackages`), and makes [bundlers] this
 * project's default (see `kobweb.bundlers.default`).
 *
 * Taking over the default means most users can apply a single bundler plugin and be done. If several are applied, the
 * last one wins, and users can always choose explicitly via `kobweb.bundlers.default` or `kobweb.app.bundlers`.
 */
fun <B : NodeBundlerBlock> Project.setUpNodeBundler(blockClass: Class<B>, bundlers: NodeBundlers<*>) {
    plugins.withType(KobwebCorePlugin::class.java) {
        val block = kobwebBlock.bundlers.extensions.create(bundlers.bundlerName, blockClass)
        addBundlerNpmDependency(bundlers.npmPackageName, block.version)
        block.extraNpmPackagesToInstall.forEach { [npmPackageName, version] ->
            addBundlerNpmDependency(npmPackageName, version)
        }
        kobwebBlock.bundlers.default.set(bundlers)
    }
}

private fun Project.addBundlerNpmDependency(npmPackageName: String, version: Provider<String>) {
    buildTargets.withType<KotlinJsIrTarget>().configureEach { target ->
        kotlin.sourceSets.named(JsTarget(target).mainSourceSet) { sourceSet ->
            sourceSet.dependencies { npmDev(npmPackageName, version) }
        }
    }
}
