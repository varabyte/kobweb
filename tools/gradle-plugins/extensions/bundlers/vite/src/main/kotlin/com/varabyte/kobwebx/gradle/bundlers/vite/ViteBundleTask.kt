package com.varabyte.kobwebx.gradle.bundlers.vite

import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundleTask
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.tasks.CacheableTask
import org.gradle.process.ExecOperations
import javax.inject.Inject

/** Bundles a Kotlin/JS executable into a single ES module script using Vite. */
@CacheableTask
abstract class ViteBundleTask @Inject constructor(
    execOperations: ExecOperations,
    fileSystemOperations: FileSystemOperations,
) : NodeBundleTask(execOperations, fileSystemOperations) {
    // Vite normally builds an app from an index.html file, but Kobweb generates its own, so Vite is pointed at the
    // Kotlin/JS entry file instead and asked for a single output file with a fixed name.
    // language=javascript
    override val script = """
        import path from "node:path";
        import { build } from "vite";
        const [entryFile, outputFile, production] = process.argv.slice(2);
        await build({
            configFile: false,
            // Also sets `process.env.NODE_ENV`
            mode: production === "true" ? "production" : "development",
            root: path.dirname(entryFile),
            publicDir: false,
            logLevel: "warn",
            build: {
                outDir: path.dirname(outputFile),
                emptyOutDir: false,
                copyPublicDir: false,
                modulePreload: false,
                minify: production === "true",
                sourcemap: true,
                // Kotlin/JS output is one big module, so Vite's "large chunk" warning would always fire
                chunkSizeWarningLimit: Number.MAX_SAFE_INTEGER,
                rolldownOptions: {
                    input: entryFile,
                    output: {
                        format: "es",
                        entryFileNames: path.basename(outputFile),
                        codeSplitting: false,
                    },
                },
            },
        });
    """.trimIndent()
}
