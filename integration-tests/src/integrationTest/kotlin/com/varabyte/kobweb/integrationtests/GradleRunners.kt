package com.varabyte.kobweb.integrationtests

import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner

/** Creates a runner that builds every project, the way `./gradlew assemble` does. */
fun ProjectFixture.assembleRunner(): GradleRunner = runner("assemble")

/**
 * Builds with this runner, passes the result to [block], and then always builds [cleanup], even if the build or the
 * block fails.
 *
 * For example, `site.exportRunner().buildThenCleanUp(site.stopRunner()) { result -> ... }` makes sure the export's
 * server is stopped.
 */
fun <T> GradleRunner.buildThenCleanUp(cleanup: GradleRunner, block: (BuildResult) -> T): T {
    try {
        return block(build())
    } finally {
        cleanup.build()
    }
}
