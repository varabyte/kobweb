package com.varabyte.kobweb.gradle.core.bundler

import com.varabyte.kobweb.gradle.core.kmp.jsTarget

/** The default bundler, using the webpack tasks registered by the Kotlin Gradle Plugin. */
object WebpackBundlers : KobwebBundlers {
    override val dev = KobwebBundlerResolver { project ->
        KobwebBundler("webpack", project.tasks.named(project.jsTarget.browserDevelopmentWebpack))
    }
    override val prod = KobwebBundlerResolver { project ->
        KobwebBundler("webpack", project.tasks.named(project.jsTarget.browserProductionWebpack))
    }
}
