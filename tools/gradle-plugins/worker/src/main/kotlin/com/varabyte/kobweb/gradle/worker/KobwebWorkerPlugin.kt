package com.varabyte.kobweb.gradle.worker

import com.varabyte.kobweb.gradle.core.KobwebCorePlugin
import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlerContext
import com.varabyte.kobweb.gradle.core.extensions.kobwebBlock
import com.varabyte.kobweb.gradle.core.kmp.JsTarget
import com.varabyte.kobweb.gradle.core.kmp.buildTargets
import com.varabyte.kobweb.gradle.core.ksp.addKspArgument
import com.varabyte.kobweb.gradle.core.ksp.addKspArguments
import com.varabyte.kobweb.gradle.core.ksp.addKspDependency
import com.varabyte.kobweb.gradle.core.ksp.applyKspPlugin
import com.varabyte.kobweb.gradle.core.ksp.configureKspTask
import com.varabyte.kobweb.gradle.core.util.KobwebVersionUtil
import com.varabyte.kobweb.gradle.core.util.configureHackWorkaroundSinceWebpackTaskIsBrokenInContinuousMode
import com.varabyte.kobweb.gradle.core.util.generateModuleMetadataFor
import com.varabyte.kobweb.gradle.core.util.suggestKobwebProjectName
import com.varabyte.kobweb.gradle.worker.extensions.createWorkerBlock
import com.varabyte.kobweb.gradle.worker.extensions.worker
import com.varabyte.kobweb.gradle.worker.tasks.KobwebGenerateWorkerMetadataTask
import com.varabyte.kobweb.gradle.worker.tasks.KobwebVerifyBundleTask
import com.varabyte.kobweb.ksp.KOBWEB_METADATA_WORKER_SUBFOLDER
import com.varabyte.kobweb.ksp.KSP_WORKER_FQCN_KEY
import com.varabyte.kobweb.ksp.KSP_WORKER_OUTPUT_PATH_KEY
import com.varabyte.kobweb.ksp.KSP_WORKER_SCRIPT_TYPE_KEY
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.Sync
import org.gradle.jvm.tasks.Jar
import org.gradle.kotlin.dsl.assign
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.gradle.language.jvm.tasks.ProcessResources
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrTarget
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpack

@Suppress("unused") // Used by Gradle
class KobwebWorkerPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.pluginManager.apply(KobwebCorePlugin::class.java)
        project.applyKspPlugin()
        project.tasks.withType<KotlinWebpack>().configureHackWorkaroundSinceWebpackTaskIsBrokenInContinuousMode()

        project.kobwebBlock.apply {
            kspProcessorDependency.convention("com.varabyte.kobweb:kobweb-ksp-worker-processor:${KobwebVersionUtil.version}")
            createWorkerBlock(project)
        }

        val kobwebGenerateWorkerMetadataTask =
            project.tasks.register("kobwebGenerateWorkerMetadata", KobwebGenerateWorkerMetadataTask::class.java)

        project.buildTargets.withType<KotlinJsIrTarget>().configureEach {
            val jsTarget = JsTarget(this)

            // Bundlers always write to a path Kobweb chooses - apps need this for a better conf.yaml experience.
            // Workers have no conf.yaml entry, so any path would do, but we mimic apps for consistency.
            val bundleFile = project.layout.buildDirectory.file(
                // Workers are (at the moment) always bundled for production, even when the site runs in dev mode. The
                // script ships inside this module's jar, which can't know which environment the consuming site will
                // run in.
                project.kobwebBlock.worker.name.map { "kobweb/bundle/prod/$it.js" }
            )
            // `by lazy`, here, as resolving may have Gradle side effects (like registering tasks) so it should only
            // happen once.
            val bundler by lazy {
                project.kobwebBlock.worker.bundler.get().resolve(KobwebBundlerContext(project, bundleFile))
            }

            project.addKspDependency(jsTarget)
            // The generated code that starts the worker needs to know how the browser must load its script. Passed
            // lazily, since resolving the bundler may register tasks, which Gradle forbids while configuring KSP's task.
            project.addKspArgument(KSP_WORKER_SCRIPT_TYPE_KEY, project.provider { bundler.scriptType.name.lowercase() })
            project.configureKspTask(jsTarget) {
                project.addKspArguments(
                    KSP_WORKER_OUTPUT_PATH_KEY to "${project.suggestKobwebProjectName()}/${project.kobwebBlock.worker.name.get()}.js",
                )
                if (project.kobwebBlock.worker.fqcn.isPresent) {
                    project.addKspArguments(
                        KSP_WORKER_FQCN_KEY to project.kobwebBlock.worker.fqcn.get(),
                    )
                }
            }
            project.generateModuleMetadataFor(jsTarget)
            project.tasks.named<ProcessResources>(jsTarget.processResources) {
                from(kobwebGenerateWorkerMetadataTask)
            }

            val verifyWorkerBundle = project.tasks.register<KobwebVerifyBundleTask>("kobwebVerifyWorkerBundle") {
                dependsOn(project.provider { bundler.task })
                bundlerName = project.provider { bundler.name }
                this.bundleFile = bundleFile
            }

            val copyWorkerJsOutput = project.tasks.register<Sync>("kobwebCopyWorkerJsOutput") {
                val genResDir = project.layout.buildDirectory.dir("generated/kobweb/worker/output")

                dependsOn(verifyWorkerBundle)
                // NOTE: I originally also included the .js.map file, but it doesn't seem to get loaded by the browser,
                // and meanwhile its presence causes the Kotlin/JS compiler to spit out a huuuuuuge warning. So for now
                // I'm leaving it out, but we may revisit this decision later.
                from(bundleFile)

                val suggestedProjectName = project.suggestKobwebProjectName()
                eachFile {
                    path = "$KOBWEB_METADATA_WORKER_SUBFOLDER/$suggestedProjectName/$path"
                }
                into(genResDir)
            }

            // Use the "Jar" task instead of "ProcessResources" because the bundler task runs AFTER the
            // jsProcessResources task.
            project.tasks.named<Jar>(jsTarget.jar) {
                from(copyWorkerJsOutput)
            }
        }
    }
}
