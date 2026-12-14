package com.varabyte.kobweb.integrationtests

import org.gradle.testkit.runner.GradleRunner
import org.junit.rules.TemporaryFolder
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement
import java.io.File

/**
 * A rule that gives each test a fresh copy of one of the projects under `src/integrationTest/projects`.
 *
 * The copy lives in its own folder, which is deleted when the test finishes.
 *
 * For example:
 *
 * ```
 * @get:Rule
 * val kobwebProject = ProjectFixture("kobweb-project") // src/integrationTest/projects/kobweb-project
 *
 * @Test
 * fun `site generates code`() {
 *     kobwebProject.runner(":site:kobwebGenAll").build()
 *     val mainFile = kobwebProject.projectDir.resolve("site/build/generated/kobweb/app/src/jsMain/kotlin/main.kt")
 *     // ...
 * }
 * ```
 */
class ProjectFixture(private val name: String) : TestRule {
    companion object {
        // Set by the integration test task. The test projects' settings files read these as Gradle properties. They go
        // in the copy's `gradle.properties` rather than on the command line, so a test calling
        // `GradleRunner.withArguments` can't drop them.
        private val FORWARDED_PROPERTIES = listOf(
            "kobweb.integrationTests.repo",
            "kobweb.integrationTests.version.kobweb",
            "kobweb.integrationTests.version.kotlin",
            "kobweb.integrationTests.version.composeRuntime",
            "kobweb.integrationTests.version.composeHtml",
        )
    }

    private val tempFolder = TemporaryFolder()

    val projectDir: File get() = tempFolder.root

    override fun apply(base: Statement, description: Description): Statement {
        val copyThenRun = object : Statement() {
            override fun evaluate() {
                File(System.getProperty("kobweb.integrationTests.projectsDir"), name).copyRecursively(projectDir)
                projectDir.resolve("gradle.properties").appendText(buildString {
                    appendLine()
                    FORWARDED_PROPERTIES.forEach { name -> appendLine("$name=${System.getProperty(name)}") }
                })
                base.evaluate()
            }
        }
        return tempFolder.apply(copyThenRun, description)
    }

    /**
     * Creates a runner that builds this project against the Kobweb artifacts published for these tests.
     *
     * It uses the Gradle that is running the tests, although a test can call [GradleRunner.withGradleVersion] to
     * choose another.
     */
    fun runner(vararg arguments: String): GradleRunner {
        return GradleRunner.create()
            .withProjectDir(projectDir)
            // Stack traces make failures in a nested Gradle build much easier to diagnose
            .withArguments(*arguments, "--stacktrace")
            .forwardOutput()
    }
}
