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
        await esbuild.build({
            entryPoints: [kobwebContext.entryFile],
            outfile: kobwebContext.outputFile,
            bundle: true,
            format: "esm",
            platform: "browser",
            minify: kobwebContext.mode === "production",
            sourcemap: true,
            logLevel: "warning",
        });
    """.trimIndent()
}
