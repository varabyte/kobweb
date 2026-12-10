package com.varabyte.kobwebx.gradle.bundlers.rollup

import com.varabyte.kobwebx.gradle.bundlers.node.NodeBundleTask
import org.gradle.api.file.FileSystemOperations
import org.gradle.api.tasks.CacheableTask
import org.gradle.process.ExecOperations
import javax.inject.Inject

/** Bundles a Kotlin/JS executable into a single ES module script using Rollup. */
@CacheableTask
abstract class RollupBundleTask @Inject constructor(
    execOperations: ExecOperations,
    fileSystemOperations: FileSystemOperations,
) : NodeBundleTask(execOperations, fileSystemOperations) {
    // language=javascript
    override val script = """
        import { rollup } from "rollup";
        import { nodeResolve } from "@rollup/plugin-node-resolve";
        import commonjs from "@rollup/plugin-commonjs";
        import terser from "@rollup/plugin-terser";
        const bundle = await rollup({
            input: kobwebContext.entryFile,
            plugins: [
                nodeResolve({ browser: true }),
                commonjs(),
                ...(kobwebContext.mode === "production" ? [terser()] : []),
            ],
        });
        await bundle.write({
            file: kobwebContext.outputFile,
            format: "es",
            sourcemap: true,
            inlineDynamicImports: true,
        });
        await bundle.close();
    """.trimIndent()
}
