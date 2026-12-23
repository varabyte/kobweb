@file:Suppress("FunctionName")

package com.varabyte.kobwebx.gradle.markdown.tasks

import com.varabyte.kobwebx.gradle.markdown.MarkdownBlock
import com.varabyte.kobwebx.gradle.markdown.MarkdownFeatures
import com.varabyte.kobwebx.gradle.markdown.handlers.MarkdownHandlers
import com.varabyte.truthish.*
import com.varabyte.truthish.assertions.*
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.property
import org.gradle.kotlin.dsl.register
import org.gradle.testfixtures.ProjectBuilder
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class ConvertMarkdownTaskTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    /** Runs the task on a single Markdown file and returns the Kotlin file generated for it. */
    private fun convertMarkdown(markdown: String, filePath: String): File {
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
        markdownBlock.extensions.create<MarkdownHandlers>("handlers", project).useSilk.set(false)
        markdownBlock.extensions.create<MarkdownFeatures>("features")
        markdownBlock.addSource(markdownRoot)

        val task = project.tasks.register<ConvertMarkdownTask>("convert", markdownBlock).get()
        task.pagesPackage.set(pagesPackage)
        task.projectGroup.set("org.example")
        task.projectRoot.set("site")
        task.markdownFolders.set(markdownBlock.folders)
        task.dependsOnMarkdownArtifact.set(false)
        task.execute()

        return task.getGenDir().get().asFile.walk().single { it.isFile }
    }

    @Test
    fun `generates a page named after the markdown file`() {
        val file = convertMarkdown("Hello", filePath = "blog/Post.md")
        val code = file.readText()

        assertThat(file.name).isEqualTo("Post.kt")
        assertThat(code).contains("package org.example.pages.blog\n")
        assertThat(code).contains("@Page(\"/blog/post\")")
        assertThat(code).contains("fun PostPage() {")
    }

    @Test
    fun `hyphenated file name becomes a valid Kotlin name`() {
        val file = convertMarkdown("Hello", filePath = "blog/my-post.md")
        val code = file.readText()

        assertThat(file.name).isEqualTo("MyPost.kt")
        assertThat(code).contains("@Page(\"/blog/my-post\")")
        assertThat(code).contains("fun MyPostPage() {")
    }

    @Test
    fun `file name starting with a digit becomes a valid Kotlin name`() {
        val file = convertMarkdown("Hello", filePath = "blog/2024-recap.md")
        val code = file.readText()

        assertThat(file.name).isEqualTo("_2024Recap.kt")
        assertThat(code).contains("@Page(\"/blog/2024-recap\")")
        assertThat(code).contains("fun _2024RecapPage() {")
    }

    @Test
    fun `underscores in file names are kept in the Kotlin name`() {
        val file = convertMarkdown("Hello", filePath = "blog/my_post.md")
        val code = file.readText()

        assertThat(file.name).isEqualTo("My_post.kt")
        assertThat(code).contains("@Page(\"/blog/my-post\")")
        assertThat(code).contains("fun My_postPage() {")
    }
}
