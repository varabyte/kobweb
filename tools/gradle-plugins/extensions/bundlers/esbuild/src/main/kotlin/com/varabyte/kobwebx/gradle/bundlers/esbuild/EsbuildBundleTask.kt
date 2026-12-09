package com.varabyte.kobwebx.gradle.bundlers.esbuild

import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundleTask
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.tasks.CacheableTask
import org.gradle.process.ExecOperations
import javax.inject.Inject

/** Bundles a Kotlin/JS executable into a single ES module script using esbuild. */
@CacheableTask
abstract class EsbuildBundleTask @Inject constructor(
    execOperations: ExecOperations,
    fileSystemOperations: FileSystemOperations,
) : NodeBundleTask(execOperations, fileSystemOperations) {
    // language=javascript
    override val script = """
        import * as esbuild from "esbuild";
        const [entryFile, outputFile, production] = process.argv.slice(2);
        await esbuild.build({
            entryPoints: [entryFile],
            outfile: outputFile,
            bundle: true,
            format: "esm",
            platform: "browser",
            minify: production === "true",
            sourcemap: true,
            logLevel: "warning",
        });
    """.trimIndent()
}
