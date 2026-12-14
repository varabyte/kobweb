package com.varabyte.kobweb.integrationtests

import com.varabyte.truthish.assertThat
import com.varabyte.truthish.assertions.contains
import com.varabyte.truthish.assertions.isEqualTo
import com.varabyte.truthish.assertions.isTrue
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.Rule
import kotlin.test.Test

// Kobweb's Gradle plugins are compiled for the Kotlin version pinned in `kobweb-gradle-plugin-compatibility` (currently
// 2.2), and Gradle runs plugin code on the Kotlin it embeds. Gradle 9.0.0 is the first release that embeds Kotlin 2.2,
// which makes it the oldest Gradle we support. If that pin moves, update the version here to match.
// See also: https://docs.gradle.org/current/userguide/compatibility.html#kotlin
private fun GradleRunner.withOldestSupportedGradle() = withGradleVersion("9.0.0")

class GradleCompatibilityTest {
    @get:Rule
    val kitchenSinkProject = ProjectFixture("kitchen-sink")
    private val site = kitchenSinkProject.app(":site")

    @Test
    fun `site builds on the oldest supported Gradle`() {
        val result = kitchenSinkProject.assembleRunner().withOldestSupportedGradle().build()

        assertThat(result.task(":site:assemble")?.outcome).isEqualTo(TaskOutcome.SUCCESS)

        val siteBuildDir = kitchenSinkProject.projectDir.resolve("site/build")
        val mainFile = siteBuildDir.resolve("generated/kobweb/app/src/jsMain/kotlin/main.kt").readText()
        assertThat(mainFile).contains("com.example.pages.HomePage")
        assertThat(mainFile).contains("com.example.pages.AboutPage")
        assertThat(mainFile).contains("com.example.pages.docs.GuidePage")
        assertThat(mainFile).contains("com.example.sitelib.pages.LibraryPage")

        val apisFile = siteBuildDir.resolve("generated/kobweb/app/src/jvmMain/kotlin/ApisFactoryImpl.kt").readText()
        assertThat(apisFile).contains("com.example.api.hello")

        val workerScript =
            siteBuildDir.resolve("processedResources/js/main/public/_kobweb/workers/com-example-worker/uppercase-worker.js")
        assertThat(workerScript.exists()).isTrue()
    }

    @Test
    fun `site exports on the oldest supported Gradle`() {
        site.exportRunner().withOldestSupportedGradle()
            .buildThenCleanUp(site.stopRunner().withOldestSupportedGradle()) { result ->
                assertThat(result.task(":site:kobwebExport")?.outcome).isEqualTo(TaskOutcome.SUCCESS)
            }

        val siteDir = kitchenSinkProject.projectDir.resolve("site/.kobweb/site")
        assertThat(siteDir.resolve("pages/index.html").exists()).isTrue()
        assertThat(siteDir.resolve("pages/about.html").readText()).contains("This page was written in")
        assertThat(siteDir.resolve("pages/docs/guide.html").readText()).contains("<p>Hello, world!</p>")
        assertThat(siteDir.resolve("pages/library.html").readText()).contains("<p>Hello, library!</p>")
        assertThat(siteDir.resolve("system/site.jar").exists()).isTrue()
        assertThat(siteDir.resolve("resources/_kobweb/workers/com-example-worker/uppercase-worker.js").exists()).isTrue()
    }
}
