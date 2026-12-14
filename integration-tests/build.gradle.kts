plugins {
    id("kobweb-compilation-settings")
    alias(libs.plugins.kotlin.jvm)
}

// Every project that applies `com.varabyte.kobweb.internal.publish`. Add new published projects here too, or test
// projects that use them will fail to resolve them.
//
// The list is written out by hand because finding these projects automatically would mean inspecting other projects'
// plugins, which Gradle's Isolated Projects feature forbids.
val publishedProjects = listOf(
    projects.backend.io,
    projects.backend.kobwebApi,
    projects.backend.serverPlugin,
    projects.common.clientServerInternal,
    projects.common.frameworkAnnotations,
    projects.common.kobwebCommon,
    projects.common.kobwebSerialization,
    projects.common.kobwebxFrontmatter,
    projects.common.kobwebxSerializationKotlinx,
    projects.frontend.browserExt,
    projects.frontend.composeHtmlExt,
    projects.frontend.kobwebCompose,
    projects.frontend.kobwebCore,
    projects.frontend.kobwebSilk,
    projects.frontend.kobwebWorker,
    projects.frontend.kobwebWorkerInterface,
    projects.frontend.kobwebxMarkdown,
    projects.frontend.silkFoundation,
    projects.frontend.silkIconsFa,
    projects.frontend.silkIconsLucide,
    projects.frontend.silkIconsMdi,
    projects.frontend.silkIconsMs,
    projects.frontend.silkWidgets,
    projects.frontend.silkWidgetsKobweb,
    projects.tools.gradlePlugins.application,
    projects.tools.gradlePlugins.core,
    projects.tools.gradlePlugins.extensions.bundlers.esbuild,
    projects.tools.gradlePlugins.extensions.bundlers.node,
    projects.tools.gradlePlugins.extensions.bundlers.rolldown,
    projects.tools.gradlePlugins.extensions.bundlers.rollup,
    projects.tools.gradlePlugins.extensions.markdown,
    projects.tools.gradlePlugins.library,
    projects.tools.gradlePlugins.worker,
    projects.tools.icons.metadata,
    projects.tools.ksp.kspExt,
    projects.tools.ksp.siteProcessors,
    projects.tools.ksp.workerProcessor,
    projects.tools.processorCommon,
)

// Where `publishToMavenLocal` writes, as Gradle resolves it (e.g. honoring `-Dmaven.repo.local`). This project doesn't
// resolve anything from Maven Local itself, so the repo is removed again right away.
val mavenLocalUrl = repositories.mavenLocal().let { repo ->
    repositories.remove(repo)
    repo.url
}

// These tests are slow (they publish all of Kobweb, then run full Gradle builds), so they live in their own suite,
// which `check` doesn't run.
@Suppress("UnstableApiUsage")
testing {
    suites {
        register<JvmTestSuite>("integrationTest") {
            useJUnit()
            dependencies {
                implementation(gradleTestKit())
                implementation("org.jetbrains.kotlin:kotlin-test-junit")
                implementation(libs.truthish)
            }
            targets.configureEach {
                testTask.configure {
                    dependsOn(publishedProjects.map { "${it.path}:publishToMavenLocal" })

                    val projectsDir = file("src/integrationTest/projects")
                    systemProperty("kobweb.integrationTests.projectsDir", projectsDir.absolutePath)
                    systemProperty("kobweb.integrationTests.repo", mavenLocalUrl.toString())
                    systemProperty("kobweb.integrationTests.version.kobweb", libs.versions.kobweb.framework.get())
                    systemProperty("kobweb.integrationTests.version.kotlin", libs.versions.kotlin.get())
                    systemProperty("kobweb.integrationTests.version.composeRuntime", libs.versions.compose.runtime.get())
                    systemProperty("kobweb.integrationTests.version.composeHtml", libs.versions.compose.html.get())

                    // The tests read the projects at runtime, so Gradle can't otherwise tell when they change
                    inputs.dir(projectsDir)
                    // What really matters is the Kobweb that was just published, which Gradle can't see as an input,
                    // so always rerun
                    outputs.upToDateWhen { false }
                    outputs.doNotCacheIf("Tests the artifacts just published to Maven Local") { true }
                }
            }
        }
    }
}
