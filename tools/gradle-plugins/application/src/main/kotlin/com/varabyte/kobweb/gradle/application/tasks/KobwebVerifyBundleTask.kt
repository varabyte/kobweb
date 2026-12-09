package com.varabyte.kobweb.gradle.application.tasks

import com.varabyte.kobweb.gradle.application.util.htmlAttribute
import com.varabyte.kobweb.gradle.core.bundler.BundleMode
import com.varabyte.kobweb.gradle.core.bundler.ScriptType
import com.varabyte.kobweb.project.conf.KobwebConf
import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.ProjectLayout
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.Optional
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
 * Verifies that the output of bundler tasks is valid and consistent with the state of the Kobweb project.
 *
 * Bundlers can be provided by third-party code, so we verify that they didn't make a mistake.
 *
 * This includes calling out actionable items when:
 * * a bundler didn't write the site's output script where conf.yaml expects it.
 * * the user explicitly set a script type in `kobweb.app.index.scriptAttributes` that conflicts with the bundler's
 *   script type.
 * * a production bundler didn't write the source map.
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
    abstract val mode: Property<BundleMode>

    @get:Input
    abstract val bundlerName: Property<String>

    @get:Input
    abstract val bundlerScriptType: Property<ScriptType>

    /** The script type the user set via `kobweb.app.index.scriptAttributes`, if any. */
    @get:Input
    @get:Optional
    abstract val userScriptType: Property<String>

    /** Where Kobweb told the bundler to write the site's script. */
    @get:Internal
    abstract val bundleFile: RegularFileProperty

    /** Whether the bundler must also have written a source map next to the script. */
    @get:Input
    abstract val requireSourceMap: Property<Boolean>

    @TaskAction
    fun verify() {
        val projectDir = projectLayout.projectDirectory.asFile
        val confScript = when (mode.get()) {
            BundleMode.DEV -> confInputs.devScript
            BundleMode.PROD -> confInputs.prodScript
        }
        val bundleFile = bundleFile.get().asFile
        val expectedScript = bundleFile.relativeTo(projectDir).invariantSeparatorsPath
        val env = mode.get().name.lowercase() // Matches conf.yaml's names, e.g. `server.files.dev`
        val bundlerName = bundlerName.get()

        if (projectDir.resolve(confScript).normalize() != bundleFile.normalize()) {
            throw GradleException(
                "e: Your .kobweb/conf.yaml $env script (\"$confScript\") doesn't match where this site's $env " +
                    "bundler ($bundlerName) writes its script. Set `server.files.$env.script` to \"$expectedScript\"."
            )
        }
        if (!bundleFile.exists()) {
            throw GradleException(
                "e: This site's $env bundler ($bundlerName) didn't write its script to \"$expectedScript\". " +
                    "Bundlers must write their script to the path Kobweb passes them in " +
                    "`KobwebBundlerContext.outputFile`."
            )
        }
        if (requireSourceMap.get() && !bundleFile.resolveSibling("${bundleFile.name}.map").exists()) {
            throw GradleException(
                "e: This site's $env bundler ($bundlerName) didn't write a source map to \"$expectedScript.map\". " +
                    "Bundlers must write one next to their script, as exports include it. (To export without one, " +
                    "set `kobweb.app.export.includeSourceMap` to false.)"
            )
        }

        val requiredType = bundlerScriptType.get().htmlAttribute
        val userType = userScriptType.orNull
        if (requiredType != null && userType != null && userType != requiredType) {
            throw GradleException(
                "e: `kobweb.app.index.scriptAttributes` sets the site script's type to \"$userType\", but this site's " +
                    "$env bundler ($bundlerName) requires type=\"$requiredType\". Remove the \"type\" entry."
            )
        }
    }
}
