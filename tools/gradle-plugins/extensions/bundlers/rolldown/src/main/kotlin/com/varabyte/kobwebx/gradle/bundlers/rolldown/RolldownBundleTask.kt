package com.varabyte.kobwebx.gradle.bundlers.rolldown

import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundleTask
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.tasks.CacheableTask
import org.gradle.process.ExecOperations
import javax.inject.Inject

/** Bundles a Kotlin/JS executable into a single ES module script using Rolldown. */
@CacheableTask
abstract class RolldownBundleTask @Inject constructor(
    execOperations: ExecOperations,
    fileSystemOperations: FileSystemOperations,
) : NodeBundleTask(execOperations, fileSystemOperations) {
    // language=javascript
    override val script = """
        import { build } from "rolldown";
        await build({
            input: kobwebContext.entryFile,
            platform: "browser",
            logLevel: "warn",
            transform: {
                define: { "process.env.NODE_ENV": JSON.stringify(kobwebContext.mode) },
            },
            output: {
                file: kobwebContext.outputFile,
                format: "es",
                minify: kobwebContext.mode === "production",
                sourcemap: true,
                codeSplitting: false,
            },
        });
    """.trimIndent()
}
