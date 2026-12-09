package com.varabyte.kobwebx.gradle.bundlers.esbuild

import com.varabyte.kobweb.gradle.core.bundler.KobwebBundler
import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlerContext
import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlerResolver
import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlers
import com.varabyte.kobweb.gradle.core.bundler.ScriptType
import com.varabyte.kobweb.gradle.core.kmp.JsTarget
import com.varabyte.kobweb.gradle.core.kmp.buildTargets
import com.varabyte.kobweb.gradle.core.util.toDisplayString
import com.varabyte.kobweb.server.api.ServerEnvironment
import org.gradle.api.GradleException
import org.gradle.kotlin.dsl.assign
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrTarget
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin
import org.jetbrains.kotlin.gradle.targets.js.npm.npmProject
import org.jetbrains.kotlin.gradle.tasks.IncrementalSyncTask
import java.io.File

/**
 * Bundlers that use [esbuild](https://esbuild.github.io/), which builds much faster than webpack.
 *
 * Requires the `com.varabyte.kobwebx.bundlers.esbuild` plugin.
 */
object EsbuildBundlers : KobwebBundlers {
    override val dev = KobwebBundlerResolver { context -> context.toEsbuildBundler(ServerEnvironment.DEV) }
    override val prod = KobwebBundlerResolver { context -> context.toEsbuildBundler(ServerEnvironment.PROD) }
}

private fun KobwebBundlerContext.toEsbuildBundler(env: ServerEnvironment): KobwebBundler {
    if (!project.plugins.hasPlugin(KobwebEsbuildPlugin::class.java)) {
        throw GradleException("e: To bundle with esbuild, apply the `$ESBUILD_PLUGIN_ID` plugin to ${project.path}.")
    }

    val taskName = "kobwebEsbuild${env.toDisplayString()}Bundle"
    val task = if (taskName in project.tasks.names) {
        project.tasks.named<EsbuildBundleTask>(taskName)
    } else {
        val outputFile = outputFile
        project.tasks.register<EsbuildBundleTask>(taskName) {
            description = "Bundles this project's ${env.name.lowercase()} JS using esbuild"

            // KGP's npm and Node.js APIs only work once it has finished setting up the JS target, so query them here,
            // when the task is configured
            val kotlinTarget = project.buildTargets.withType<KotlinJsIrTarget>().single()
            val jsTarget = JsTarget(kotlinTarget)
            val npmProject = kotlinTarget.compilations.getByName("main").npmProject

            val compileSyncTaskName = when (env) {
                ServerEnvironment.DEV -> jsTarget.developmentExecutableCompileSync
                ServerEnvironment.PROD -> jsTarget.productionExecutableCompileSync
            }
            // This task doesn't read the sync task's output. However, KGP runs the sync after compiling
            // (via `finalizedBy`), at no particular time. And during a Kobweb export, which builds dev and then prod,
            // the dev sync could run _after_ the prod sync (we've actually seen this!), replacing the files KGP's prod
            // webpack is bundling with dev ones. Depending on it here (as KGP's own webpack tasks do) makes the sync
            // task run before this task runs instead.
            dependsOn(compileSyncTaskName)
            dependsOn(":kotlinNpmInstall")
            nodeExecutable = NodeJsPlugin.apply(project).executable
            esbuildPackageJson = npmProject.nodeModulesDir.map { it.file("esbuild/package.json") }
            kotlinFiles.from(project.tasks.named<IncrementalSyncTask>(compileSyncTaskName).get().from)
            entryFileName = npmProject.main.map { File(it).name }
            nodeModulesDir = npmProject.nodeModulesDir
            minify = env == ServerEnvironment.PROD
            this.outputFile = outputFile
            sourceMapFile = project.layout.file(outputFile.map { it.asFile.resolveSibling("${it.asFile.name}.map") })
        }
    }
    return KobwebBundler("esbuild", ScriptType.MODULE, task)
}
