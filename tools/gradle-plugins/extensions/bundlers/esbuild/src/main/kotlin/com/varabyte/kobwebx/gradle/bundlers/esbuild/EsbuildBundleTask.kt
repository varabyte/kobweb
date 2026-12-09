package com.varabyte.kobwebx.gradle.bundlers.esbuild

import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

/** Bundles a Kotlin/JS executable into a single ES module script by running esbuild via Node.js. */
@CacheableTask
abstract class EsbuildBundleTask @Inject constructor(
    private val execOperations: ExecOperations,
    private val fileSystemOperations: FileSystemOperations,
) : DefaultTask() {
    /**
     * The Node.js executable to run, as downloaded by the Kotlin Gradle Plugin.
     *
     * Not an input, as it's a machine-specific absolute path. The esbuild version is tracked by [esbuildPackageJson].
     */
    @get:Internal
    abstract val nodeExecutable: Property<String>

    /** The `package.json` of the installed esbuild npm package, so a version change reruns this task. */
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val esbuildPackageJson: RegularFileProperty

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

    /** The `node_modules` folder npm packages are resolved from, as installed by the Kotlin Gradle Plugin. */
    @get:Internal
    abstract val nodeModulesDir: DirectoryProperty

    @get:Input
    abstract val minify: Property<Boolean>

    @get:OutputFile
    abstract val outputFile: RegularFileProperty

    /** The source map esbuild writes next to [outputFile]. */
    @get:OutputFile
    abstract val sourceMapFile: RegularFileProperty

    @TaskAction
    fun bundle() {
        val output = outputFile.get().asFile
        output.parentFile.mkdirs()

        val kotlinDir = temporaryDir.resolve("kotlin")
        fileSystemOperations.sync {
            from(kotlinFiles)
            into(kotlinDir)
            duplicatesStrategy = DuplicatesStrategy.WARN // Same as the Kotlin Gradle Plugin's own sync
        }

        val script = temporaryDir.resolve("esbuild.mjs")
        // language=javascript
        script.writeText(
            """
                import { createRequire } from "node:module";
                const [nodeModulesDir, entryFile, outputFile, minify] = process.argv.slice(2);
                const esbuild = createRequire(nodeModulesDir + "/")("esbuild");
                await esbuild.build({
                    entryPoints: [entryFile],
                    outfile: outputFile,
                    nodePaths: [nodeModulesDir],
                    bundle: true,
                    format: "esm",
                    platform: "browser",
                    minify: minify === "true",
                    sourcemap: true,
                    logLevel: "warning",
                });
            """.trimIndent()
        )

        execOperations.exec {
            commandLine(
                nodeExecutable.get(),
                script.absolutePath,
                nodeModulesDir.get().asFile.absolutePath,
                kotlinDir.resolve(entryFileName.get()).absolutePath,
                output.absolutePath,
                minify.get().toString(),
            )
        }
    }
}
