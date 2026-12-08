package com.varabyte.kobweb.gradle.application.tasks

import com.varabyte.kobweb.project.conf.KobwebConf
import com.varabyte.kobweb.server.api.ServerEnvironment
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ProjectLayout
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.TaskAction
import org.gradle.work.DisableCachingByDefault
import javax.inject.Inject

class KobwebVerifyBundleConfInputs(
    @get:Input val devScript: String,
    @get:Input val prodScript: String,
) {
    constructor(kobwebConf: KobwebConf) : this(
        devScript = kobwebConf.server.files.dev.script,
        prodScript = kobwebConf.server.files.prod.script,
    )
}

/**
 * Checks that a bundler wrote the site's script where conf.yaml tells the Kobweb server to find it.
 *
 * Without this check, a mismatch would only show up later, as a page failing to load or a failed export.
 */
@DisableCachingByDefault(because = "Only checks files that other tasks produce")
abstract class KobwebVerifyBundleTask @Inject constructor(
    @get:Nested val confInputs: KobwebVerifyBundleConfInputs,
) : DefaultTask() {
    @get:Inject
    abstract val projectLayout: ProjectLayout

    /** Which bundle (and so which conf.yaml script path) this checks. */
    @get:Input
    abstract val environment: Property<ServerEnvironment>

    @get:Input
    abstract val bundlerName: Property<String>

    /** Where Kobweb told the bundler to write the site's script. */
    @get:Internal
    abstract val bundleFile: RegularFileProperty

    @TaskAction
    fun verify() {
        val projectDir = projectLayout.projectDirectory.asFile
        val confScript = when (environment.get()) {
            ServerEnvironment.DEV -> confInputs.devScript
            ServerEnvironment.PROD -> confInputs.prodScript
        }
        val bundleFile = bundleFile.get().asFile
        val expectedScript = bundleFile.relativeTo(projectDir).invariantSeparatorsPath
        val env = environment.get().name.lowercase() // Matches conf.yaml's names, e.g. `server.files.dev`
        val bundlerName = bundlerName.get()

        if (projectDir.resolve(confScript).normalize() != bundleFile.normalize()) {
            throw GradleException(
                "e: Your .kobweb/conf.yaml $env script (\"$confScript\") doesn't match where this site's $env " +
                    "bundler ($bundlerName) writes its script. Set `server.files.$env.script` to \"$expectedScript\"."
            )
        }
        if (!bundleFile.exists()) {
            throw GradleException(
                "e: This site's $env bundler ($bundlerName) didn't produce its script at \"$expectedScript\"."
            )
        }
    }
}
