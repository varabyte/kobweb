package com.varabyte.kobwebx.gradle.bundlers.esbuild

import com.varabyte.kobweb.gradle.core.KobwebCorePlugin
import com.varabyte.kobweb.gradle.core.extensions.bundlers
import com.varabyte.kobweb.gradle.core.extensions.kobwebBlock
import com.varabyte.kobweb.gradle.core.kmp.JsTarget
import com.varabyte.kobweb.gradle.core.kmp.buildTargets
import com.varabyte.kobweb.gradle.core.kmp.kotlin
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.assign
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrTarget

internal const val ESBUILD_PLUGIN_ID = "com.varabyte.kobwebx.bundlers.esbuild"

/**
 * Lets a Kobweb project bundle its JS with esbuild, and makes [EsbuildBundlers] its default (see
 * `kobweb.bundlers.default`).
 *
 * The esbuild npm package's version can be configured via `kobweb { bundlers { esbuild { version = ... } } }`.
 */
@Suppress("unused") // Found by Gradle via reflection
class KobwebEsbuildPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.plugins.withType<KobwebCorePlugin> {
            val esbuildBlock = project.kobwebBlock.bundlers.extensions.create<EsbuildBlock>("esbuild")

            project.buildTargets.withType<KotlinJsIrTarget>().configureEach {
                project.kotlin.sourceSets.named(JsTarget(this).mainSourceSet) {
                    dependencies { npmDev("esbuild", esbuildBlock.version) }
                }
            }

            project.kobwebBlock.bundlers.default = EsbuildBundlers
        }
    }
}
