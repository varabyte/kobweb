package com.varabyte.kobweb.gradle.worker.tasks

import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ProjectLayout
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import javax.inject.Inject

/**
 * Checks that a worker's bundler wrote its script where Kobweb asked it to.
 *
 * Without this check, the worker's jar would silently ship without its script, and the problem would only show up when
 * a site using the worker failed to load it.
 */
@DisableCachingByDefault(because = "Only checks files that other tasks produce")
abstract class KobwebVerifyBundleTask : DefaultTask() {
    @get:Inject
    abstract val projectLayout: ProjectLayout

    @get:Input
    abstract val bundlerName: Property<String>

    /** Where Kobweb told the bundler to write the worker's script. */
    @get:Internal
    abstract val bundleFile: RegularFileProperty

    @TaskAction
    fun verify() {
        val bundleFile = bundleFile.get().asFile
        if (!bundleFile.exists()) {
            val expectedScript = bundleFile.relativeTo(projectLayout.projectDirectory.asFile).invariantSeparatorsPath
            throw GradleException(
                "e: This worker's bundler (${bundlerName.get()}) didn't write its script to \"$expectedScript\". " +
                    "Bundlers must write their script to the path Kobweb passes them in " +
                    "`KobwebBundlerContext.outputFile`."
            )
        }
    }
}
