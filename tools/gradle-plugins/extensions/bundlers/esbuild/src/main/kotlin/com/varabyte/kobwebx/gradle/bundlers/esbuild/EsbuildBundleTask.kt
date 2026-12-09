package com.varabyte.kobwebx.gradle.bundlers.esbuild

import org.gradle.api.DefaultTask
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputDirectory
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.process.ExecOperations
import javax.inject.Inject

/** Bundles a Kotlin/JS executable into a single ES module script by running esbuild via Node.js. */
@CacheableTask
abstract class EsbuildBundleTask @Inject constructor(private val execOperations: ExecOperations) : DefaultTask() {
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

    /** The Kotlin/JS compiler's output, as staged by the Kotlin Gradle Plugin for npm. */
    @get:InputDirectory
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val kotlinOutputDir: DirectoryProperty

    /** The executable's entry file, inside [kotlinOutputDir]. */
    @get:Internal
    abstract val entryFile: RegularFileProperty

    /** A file whose directory npm packages are resolved from, the same way the Kotlin Gradle Plugin's webpack does. */
    @get:Internal
    abstract val resolveFrom: RegularFileProperty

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

        val script = temporaryDir.resolve("esbuild.mjs")
        // language=javascript
        script.writeText(
            """
                import { createRequire } from "node:module";
                const [resolveFrom, entryFile, outputFile, minify] = process.argv.slice(2);
                const esbuild = createRequire(resolveFrom)("esbuild");
                await esbuild.build({
                    entryPoints: [entryFile],
                    outfile: outputFile,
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
                resolveFrom.get().asFile.absolutePath,
                entryFile.get().asFile.absolutePath,
                output.absolutePath,
                minify.get().toString(),
            )
        }
    }
}
