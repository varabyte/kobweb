import com.varabyte.kobweb.gradle.application.util.configAsKobwebApplication
import com.varabyte.kobweb.gradle.core.bundler.WebpackBundlers
import com.varabyte.kobwebx.gradle.bundlers.esbuild.EsbuildBundlers
import com.varabyte.kobwebx.gradle.markdown.handlers.SilkCalloutBlockquoteHandler

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.compiler)
    id("com.varabyte.kobweb.application")
    id("com.varabyte.kobwebx.markdown")
    id("com.varabyte.kobwebx.bundlers.esbuild")
    alias(libs.plugins.kotlinx.serialization)
}

group = "playground.site"
version = "1.0-SNAPSHOT"

kobweb {
    app {
        // Mix bundlers, so the playground exercises both: esbuild rebuilds quickly during development, and webpack
        // still produces the production script, which takes longer but results in the smallest size.
        bundlers {
            dev = EsbuildBundlers.dev
            prod = WebpackBundlers.prod
        }
        index {
            interceptUrls {
                enableSelfHosting()
            }
        }
    }
    markdown {
        defaultLayout.set(".components.layouts.MarkdownLayout")
        imports.add("playground.sitelib.components.widgets.*")
        features.footnotes.set(true)
        process.set { markdownEntries ->
            generateMarkdown("markdown/listing.md", buildString {
                // Disable the layout for this page; it looks weird when centered
                appendLine("""
                    ---
                    layout:
                    ---
                """.trimIndent()
                )
                appendLine("# Listing Index")
                markdownEntries.sortedBy { it.route }.forEach { entry ->
                    appendLine("* [${entry.filePath}](${entry.route})")
                }
            })
        }
        handlers.blockquote.set(SilkCalloutBlockquoteHandler(labels = mapOf("QUOTE" to "")))
    }
    kspProcessorDependency.set("com.varabyte.kobweb:site-processors")
}

val generateTestMarkdownTask = tasks.register("generateTestMarkdown") {
    description = "Generates dummy markdown to make sure that the `addSource` method on a task works."
    // $name here to create a unique output directory just for this task
    val genOutputDir = layout.buildDirectory.dir("generated/$name/src/jsMain/resources/markdown")

    outputs.dir(genOutputDir)

    doLast {
        genOutputDir.get().file("markdown/GenerateTest.md").asFile.apply {
            parentFile.mkdirs()
            writeText("""
                # HELLO WORLD
            """.trimIndent()
            )

            println("Generated $absolutePath")
        }
    }
}

kobweb.markdown.addSource(generateTestMarkdownTask)
kobweb.markdown.addSource(project.layout.projectDirectory.dir("src/jsMain/resources/markdown-src"), ".")

kotlin {
    configAsKobwebApplication(includeServer = true)

    sourceSets {
        jsMain.dependencies {
            implementation(libs.compose.runtime)
            implementation(libs.compose.html.core)
            implementation(libs.kotlinx.serialization.json)
            implementation("com.varabyte.kobweb:kobweb-core")
            implementation("com.varabyte.kobweb:kobweb-silk")
            implementation("com.varabyte.kobwebx:silk-icons-fa")
            implementation("com.varabyte.kobwebx:silk-icons-lucide")
            implementation("com.varabyte.kobwebx:silk-icons-mdi")
            implementation("com.varabyte.kobwebx:silk-icons-ms")
            implementation("com.varabyte.kobwebx:kobwebx-markdown")
            implementation("com.varabyte.kobwebx:kobwebx-serialization-kotlinx")
            implementation(project(":sitelib"))
            implementation(project(":workers:countdown"))
        }
        jvmMain.dependencies {
            implementation("com.varabyte.kobweb:kobweb-api")
            implementation(project(":sitelib"))
        }
    }
}
