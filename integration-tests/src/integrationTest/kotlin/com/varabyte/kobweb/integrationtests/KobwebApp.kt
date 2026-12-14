package com.varabyte.kobweb.integrationtests

import org.gradle.testkit.runner.GradleRunner

/**
 * A Kobweb application inside a [ProjectFixture], identified by its Gradle project path.
 *
 * Runners created through it target that project's tasks, so a build with several apps can address each one.
 */
class KobwebApp(private val project: ProjectFixture, val path: String) {
    init {
        require(path.startsWith(":")) { "Expected a Gradle project path like \":site\", got \"$path\"" }
    }

    /** Creates a runner for one of this app's tasks, e.g. `runner("kobwebExport")` runs `:site:kobwebExport`. */
    fun runner(task: String, vararg arguments: String): GradleRunner = project.runner("$path:$task", *arguments)
}

/** Returns the Kobweb application at [path], e.g. `":site"`. */
fun ProjectFixture.app(path: String) = KobwebApp(this, path)

/** How an exported site is laid out, matching the values `kobweb export --layout` accepts. */
enum class SiteLayout {
    FULLSTACK,
    STATIC,
}

/**
 * Creates a runner that exports the site, passing the same arguments the Kobweb CLI does for `kobweb export`.
 *
 * Export leaves its server running, so pair this with [stopRunner], for example using [buildThenCleanUp].
 */
fun KobwebApp.exportRunner(layout: SiteLayout = SiteLayout.FULLSTACK): GradleRunner = runner(
    "kobwebExport",
    "-PkobwebReuseServer=false",
    "-PkobwebEnv=DEV",
    "-PkobwebRunLayout=FULLSTACK",
    "-PkobwebBuildTarget=RELEASE",
    "-PkobwebExportLayout=$layout",
)

/** Creates a runner that stops this app's Kobweb server, if one is running. */
fun KobwebApp.stopRunner(): GradleRunner = runner("kobwebStop")
