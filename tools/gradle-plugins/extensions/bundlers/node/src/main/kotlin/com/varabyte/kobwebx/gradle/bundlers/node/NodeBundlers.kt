package com.varabyte.kobwebx.gradle.bundlers.node

import com.varabyte.kobweb.gradle.core.bundler.BundleMode
import com.varabyte.kobweb.gradle.core.bundler.KobwebBundler
import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlerContext
import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlerResolver
import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlers
import com.varabyte.kobweb.gradle.core.bundler.ScriptType
import com.varabyte.kobweb.gradle.core.bundler.toDisplayString
import com.varabyte.kobweb.gradle.core.extensions.BundlerSettingsBlock
import com.varabyte.kobweb.gradle.core.extensions.kobwebBlock
import com.varabyte.kobweb.gradle.core.kmp.JsTarget
import com.varabyte.kobweb.gradle.core.kmp.buildTargets
import org.gradle.api.GradleException
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrTarget
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsPlugin
import org.jetbrains.kotlin.gradle.targets.js.nodejs.NodeJsRootPlugin
import org.jetbrains.kotlin.gradle.targets.js.npm.npmProject
import org.jetbrains.kotlin.gradle.tasks.IncrementalSyncTask
import java.io.File

/**
 * Development and production bundlers that run a Node.js-based bundler, paired with their [NodeBundleTask].
 *
 * This should be declared as a global object. For example:
 * ```
 * object MyBundlers : NodeBundlers<MyBundleTask>("myBundler", MyBundleTask::class.java)
 * ```
 *
 * These only work in projects where a plugin has called [setUpNodeBundler] with them.
 *
 * @param bundlerName A short identifier for the bundler, which names its settings block and tasks, so it must be a
 *   valid Java identifier, e.g. "esbuild" results in `kobweb.bundlers.esbuild` and `kobwebEsbuildDevelopmentBundle`.
 * @param npmPackageName The npm package that provides the bundler, if it differs from [bundlerName], e.g.
 *   "@rspack/core".
 */
abstract class NodeBundlers<T : NodeBundleTask>(
    internal val bundlerName: String,
    private val taskClass: Class<T>,
    internal val npmPackageName: String = bundlerName,
) : KobwebBundlers {
    override val dev = KobwebBundlerResolver { context -> context.toBundler(BundleMode.DEV) }
    override val prod = KobwebBundlerResolver { context -> context.toBundler(BundleMode.PROD) }

    init {
        require(
            bundlerName.isNotEmpty() && Character.isJavaIdentifierStart(bundlerName.first()) &&
                bundlerName.drop(1).all(Character::isJavaIdentifierPart)
        ) {
            "Bundler name \"$bundlerName\" must be a valid Java identifier, e.g. \"esbuild\" or \"vite\"."
        }
    }

    private fun KobwebBundlerContext.toBundler(mode: BundleMode): KobwebBundler {
        // setUpNodeBundler registers the settings block, so its absence means the bundler's plugin wasn't applied
        if (project.kobwebBlock.extensions.getByType<BundlerSettingsBlock>().extensions.findByName(bundlerName) == null) {
            throw GradleException("e: To bundle with $bundlerName, apply its bundler plugin to ${project.path}.")
        }

        return KobwebBundler(bundlerName, ScriptType.MODULE, bundleTask(mode))
    }

    /** Returns the task that bundles this project's JS for [mode], registering it on first use. */
    private fun KobwebBundlerContext.bundleTask(mode: BundleMode): TaskProvider<T> {
        val taskName = "kobweb${bundlerName.replaceFirstChar { it.uppercase() }}${mode.toDisplayString()}Bundle"
        if (taskName in project.tasks.names) return project.tasks.named(taskName, taskClass)

        val outputFile = outputFile
        return project.tasks.register(taskName, taskClass) { task -> with(task) {
            description = "Bundles this project's ${mode.name.lowercase()} JS using $bundlerName"

            // KGP's npm and Node.js APIs only work once it has finished setting up the JS target, so query them here,
            // when the task is configured
            val kotlinTarget = project.buildTargets.withType<KotlinJsIrTarget>().single()
            val jsTarget = JsTarget(kotlinTarget)
            val npmProject = kotlinTarget.compilations.getByName("main").npmProject

            val compileSyncTaskName = when (mode) {
                BundleMode.DEV -> jsTarget.developmentExecutableCompileSync
                BundleMode.PROD -> jsTarget.productionExecutableCompileSync
            }
            // This task doesn't read the sync task's output. However, KGP runs the sync after compiling
            // (via `finalizedBy`), at no particular time. And during a Kobweb export, which builds dev and then prod,
            // the dev sync could run _after_ the prod sync (we've actually seen this!), replacing the files KGP's prod
            // webpack is bundling with dev ones. Depending on it here (as KGP's own webpack tasks do) makes the sync
            // task run before this task runs instead.
            dependsOn(compileSyncTaskName)
            val nodeJsRoot = NodeJsRootPlugin.apply(project.rootProject)
            dependsOn(nodeJsRoot.npmInstallTaskProvider)
            // Like KGP's own tasks that use npm packages (e.g. webpack), depend on the package manager's post-install
            // tasks too, e.g. storing the lockfile into `kotlin-js-store/`. Otherwise, builds that bundle without webpack
            // would never run them. Without a stored lockfile, installs aren't pinned and, after a clean, take much
            // longer, as every package has to get resolved again.
            dependsOn(nodeJsRoot.packageManagerExtension.flatMap { it.postInstallTasks })
            nodeExecutable.set(NodeJsPlugin.apply(project).executable)
            npmLockFiles.from(
                npmProject.nodeModulesDir.map { it.asFile.resolveSibling("yarn.lock") },
                npmProject.nodeModulesDir.map { it.asFile.resolveSibling("package-lock.json") },
            )
            kotlinFiles.from(project.tasks.named(compileSyncTaskName, IncrementalSyncTask::class.java).get().from)
            entryFileName.set(npmProject.main.map { File(it).name })
            stagingDir.set(npmProject.dir.map { it.dir("kobweb/$taskName") })
            this.mode.set(mode)
            this.outputFile.set(outputFile)
            sourceMapFile.set(project.layout.file(outputFile.map { it.asFile.resolveSibling("${it.asFile.name}.map") }))
        } }
    }
}
