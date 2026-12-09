package com.varabyte.kobwebx.gradle.bundlers.node

import com.varabyte.kobweb.gradle.core.bundler.BundleMode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

/**
 * Bundles a Kotlin/JS executable into a single ES module script by running a JS bundler via Node.js.
 *
 * Subclasses provide the [script] that calls their bundler's JS API.
 *
 * Paths involved, using a project named `my-site` bundling for production as an example:
 * - `build/js/packages/my-site/kotlin/`: where the Kotlin Gradle Plugin syncs compiled JS for its webpack, shared by
 *   development and production builds. Not used here, see [kotlinFiles].
 * - `build/js/packages/my-site/kobweb/<task name>/`: the [stagingDir], holding this task's own copy of the compiled JS
 *   in `kotlin/`, plus the generated script.
 * - `build/js/node_modules/`: npm packages, including the bundler itself, installed by the Kotlin Gradle Plugin.
 * - `build/kobweb/bundle/prod/my-site.js`: the final bundle ([outputFile]), at a path Kobweb chooses.
 */
abstract class NodeBundleTask @Inject constructor(
    private val execOperations: ExecOperations,
    private val fileSystemOperations: FileSystemOperations,
) : DefaultTask() {
    /**
     * The Node.js executable to run, as downloaded by the Kotlin Gradle Plugin.
     *
     * Not an input, as it's a machine-specific absolute path. The bundler version is tracked by [npmLockFiles].
     */
    @get:Internal
    abstract val nodeExecutable: Property<String>

    /**
     * The Kotlin Gradle Plugin's npm lockfile, which records the version of every installed npm package, so that
     * updating the bundler or any npm dependency the bundle includes reruns this task.
     *
     * A collection, as the plugin writes `yarn.lock` or `package-lock.json` depending on its package manager. Only the
     * one that exists counts.
     */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.NAME_ONLY)
    abstract val npmLockFiles: ConfigurableFileCollection

    /**
     * The Kotlin/JS compiler's output plus processed resources, i.e. what the Kotlin Gradle Plugin syncs for npm.
     *
     * This task copies them into its own folder rather than reading the plugin's, since the plugin syncs development
     * and production output into the same folder, which would race when one build bundles both.
     */
    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val kotlinFiles: ConfigurableFileCollection

    /** The name of the executable's entry file within [kotlinFiles], e.g. `my-site.mjs`. */
    @get:Input
    abstract val entryFileName: Property<String>

    /**
     * Where this task stages its files before bundling.
     *
     * Must be inside the Kotlin Gradle Plugin's npm project folder, so that npm packages (including the bundler itself)
     * resolve the standard Node.js way, by walking up parent folders until reaching `node_modules`.
     */
    @get:Internal
    abstract val stagingDir: DirectoryProperty

    /** The mode to bundle for, which [script] decides how to honor, e.g. by minifying for production. */
    @get:Input
    abstract val mode: Property<BundleMode>

    /** The bundle to write, at the path Kobweb chooses (see `KobwebBundlerContext.outputFile`). */
    @get:OutputFile
    abstract val outputFile: RegularFileProperty

    /** The source map the bundler writes next to [outputFile]. */
    @get:OutputFile
    abstract val sourceMapFile: RegularFileProperty

    /**
     * The ES module script that runs the bundler.
     *
     * Kobweb defines a `kobwebContext` object before the script runs, holding the values in [KobwebContext], which
     * scripts should reference.
     *
     * IMPORTANT: The script must write a source map next to the output file, since Kobweb serves it alongside the
     * script. The export process copies it (see `kobweb.app.export.includeSourceMap`), failing if it's missing.
     */
    @get:Internal
    protected abstract val script: String

    @TaskAction
    fun bundle() {
        val output = outputFile.get().asFile
        output.parentFile.mkdirs()

        val stagingDir = stagingDir.get().asFile
        val kotlinDir = stagingDir.resolve("kotlin")
        fileSystemOperations.sync { spec ->
            spec.from(kotlinFiles)
            spec.into(kotlinDir)
            spec.duplicatesStrategy = DuplicatesStrategy.WARN // Same as the Kotlin Gradle Plugin's own sync
        }

        val kobwebContext = KobwebContext(
            entryFile = kotlinDir.resolve(entryFileName.get()).absolutePath,
            outputFile = output.absolutePath,
            mode = mode.get(),
        )
        val scriptFile = stagingDir.resolve("bundle.mjs")
        // Scripts expect every value to be present, even ones we might add later with defaults
        val json = Json { encodeDefaults = true }
        scriptFile.writeText("const kobwebContext = ${json.encodeToString(kobwebContext)};\n$script")

        execOperations.exec { spec ->
            spec.commandLine(nodeExecutable.get(), scriptFile.absolutePath)
        }
    }

    /**
     * The values available to [script] as its `kobwebContext` object, e.g. `kobwebContext.outputFile`.
     *
     * They're grouped in one object, rather than declared as separate variables, to avoid the chance of clashing with
     * a script's own declarations.
     *
     * @property entryFile The Kotlin/JS file to bundle, which imports the rest of the compiled code.
     * @property outputFile Where to write the final bundle.
     * @property mode The mode to bundle for, which scripts see as `"development"` or `"production"` (see [BundleMode]).
     */
    @Serializable
    class KobwebContext internal constructor(
        val entryFile: String,
        val outputFile: String,
        val mode: BundleMode,
    )
}
