package com.varabyte.kobweb.gradle.core.bundler

import com.varabyte.kobweb.gradle.core.kmp.jsTarget
import org.gradle.api.tasks.Copy
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpack

/** The default bundler, using the webpack tasks registered by the Kotlin Gradle Plugin. */
object WebpackBundlers : KobwebBundlers {
    override val dev = KobwebBundlerResolver { context ->
        context.toWebpackBundler(context.project.jsTarget.browserDevelopmentWebpack)
    }
    override val prod = KobwebBundlerResolver { context ->
        context.toWebpackBundler(context.project.jsTarget.browserProductionWebpack)
    }
}

// KGP reads its webpack tasks' output settings early (while Gradle builds its task graph, before Kobweb resolves its
// bundlers), so we can't redirect webpack itself. Instead, copy its output to where Kobweb wants it.
private fun KobwebBundlerContext.toWebpackBundler(webpackTaskName: String): KobwebBundler {
    val webpackTask = project.tasks.named<KotlinWebpack>(webpackTaskName)
    val webpackScript = webpackTask.flatMap { it.outputDirectory.file(it.mainOutputFileName) }

    // If the webpack task already writes to where the output should be, then no followup copy is needed.
    if (webpackScript.get().asFile == outputFile.get().asFile) {
        return KobwebBundler("webpack", ScriptType.CLASSIC, webpackTask)
    }

    val copyTaskName = "kobwebCopy${webpackTaskName.replaceFirstChar { it.uppercase() }}Output"
    val copyTask = if (copyTaskName in project.tasks.names) {
        project.tasks.named<Copy>(copyTaskName)
    } else {
        val outputFile = outputFile
        project.tasks.register<Copy>(copyTaskName) {
            dependsOn(webpackTask)
            from(webpackScript) { rename { outputFile.get().asFile.name } }
            // The script refers to its source map as `<webpack's file name>.map`, which only matches if the file names
            // do. They do in practice, since both come from the JS target's module name.
            from(webpackScript.map { it.asFile.resolveSibling("${it.asFile.name}.map") }) {
                rename { "${outputFile.get().asFile.name}.map" }
            }
            into(outputFile.map { it.asFile.parentFile })
        }
    }
    return KobwebBundler("webpack", ScriptType.CLASSIC, copyTask)
}
