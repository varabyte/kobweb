@file:Suppress("FunctionName")

package com.varabyte.kobwebx.gradle.markdown.tasks

import com.varabyte.kobwebx.gradle.markdown.MarkdownBlock
import com.varabyte.kobwebx.gradle.markdown.MarkdownEntry
import com.varabyte.kobwebx.gradle.markdown.MarkdownFeatures
import com.varabyte.truthish.*
import com.varabyte.truthish.assertions.*
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.property
import org.gradle.kotlin.dsl.register
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProcessMarkdownTaskTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Runs the task on a single Markdown file and returns the entry that the `process` callback receives for it. */
    private fun processMarkdown(markdown: String, filePath: String): MarkdownEntry {
        val project = ProjectBuilder.builder().withProjectDir(tempFolder.root).build()
        val markdownRoot = project.layout.projectDirectory.dir("markdown")
        markdownRoot.file(filePath).asFile.apply {
            parentFile.mkdirs()
            writeText(markdown.trimIndent())
        }

        val pagesPackage = project.objects.property<String>().value(".pages")
        val markdownBlock = project.extensions.create<MarkdownBlock>(
            "markdown",
            project.providers,
            project.objects,
            project.provider { "generated" },
            pagesPackage,
        )
        markdownBlock.extensions.create<MarkdownFeatures>("features")
        markdownBlock.addSource(markdownRoot)

        val entries = mutableListOf<MarkdownEntry>()
        markdownBlock.process.set { entries.addAll(it) }

        val task = project.tasks.register<ProcessMarkdownTask>("process", markdownBlock).get()
        task.pagesPackage.set(pagesPackage)
        task.projectGroup.set("org.example")
        task.markdownFolders.set(markdownBlock.folders)
        task.publicPath.set("public")
        task.execute()

        return entries.single()
    }

    @Test
    fun `entry describes the generated page`() {
        val entry = processMarkdown("Hello", filePath = "blog/Post.md")

        assertThat(entry.filePath).isEqualTo("blog/Post.md")
        assertThat(entry.route).isEqualTo("/blog/post")
        assertThat(entry.fqn).isEqualTo("org.example.pages.blog.PostPage")
    }

    @Test
    fun `entry for a hyphenated file name has a valid Kotlin name`() {
        val entry = processMarkdown("Hello", filePath = "blog/my-post.md")

        assertThat(entry.route).isEqualTo("/blog/my-post")
        assertThat(entry.fqn).isEqualTo("org.example.pages.blog.MyPostPage")
    }

    @Test
    fun `entry respects the front matter's route override`() {
        val entry = processMarkdown(
            """
            ---
            routeOverride: index
            ---

            Hello
            """,
            filePath = "blog/Post.md",
        )

        assertThat(entry.route).isEqualTo("/blog/")
    }

    @Test
    fun `entry respects the front matter's function name`() {
        val entry = processMarkdown(
            """
            ---
            funName: MyPost
            ---

            Hello
            """,
            filePath = "blog/Post.md",
        )

        assertThat(entry.fqn).isEqualTo("org.example.pages.blog.MyPost")
    }
}
