package com.varabyte.kobwebx.gradle.markdown.tasks

import com.varabyte.kobweb.common.lang.packageFromFile
import com.varabyte.kobweb.project.common.toPath
import com.varabyte.kobwebx.frontmatter.FrontMatterElement
import com.varabyte.kobwebx.gradle.markdown.MarkdownBlock
import com.varabyte.kobwebx.gradle.markdown.MarkdownEntry
import com.varabyte.kobwebx.gradle.markdown.MarkdownFeatures
import com.varabyte.kobwebx.gradle.markdown.frontmatter.FrontMatterBlock
import com.varabyte.kobwebx.gradle.markdown.util.RouteUtils
import com.varabyte.kobwebx.gradle.markdown.util.visitFiles
import org.commonmark.node.AbstractVisitor
import org.commonmark.node.CustomBlock
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.TaskAction
import org.gradle.kotlin.dsl.getByType
import java.io.File
import javax.inject.Inject
import kotlin.io.path.invariantSeparatorsPathString

private class MarkdownVisitor : AbstractVisitor() {
    var frontMatterElement: FrontMatterElement? = null
    override fun visit(customBlock: CustomBlock) {
        if (customBlock is FrontMatterBlock) {
            frontMatterElement = customBlock.frontMatterNode.element
        }
    }
}

@CacheableTask
abstract class ProcessMarkdownTask @Inject constructor(markdownBlock: MarkdownBlock) :
    MarkdownTask(
        markdownBlock,
        "Runs the `process` callback registered in the markdown block (which gives the user a chance to generate additional files around all of the markdown resources)"
    ) {
    @Nested
    val markdownFeatures = markdownBlock.extensions.getByType<MarkdownFeatures>()

    @Nested
    @Optional
    val markdownProcess = markdownBlock.process

    @get:Input
    abstract val publicPath: Property<String>

    @OutputDirectory
    fun getGenSrcDir() = markdownBlock.getGenJsSrcRoot("process")

    private fun getGenResDirRoot() = markdownBlock.getGenJsResRoot("process")

    @OutputDirectory
    fun getGenResPublicDir() = getGenResDirRoot().map { it.dir("public") }

    @OutputDirectory
    fun getGenResMarkdownDir() = getGenResDirRoot().map { it.dir("markdown") }

    @TaskAction
    fun execute() {
        getGenSrcDir().get().asFile.clearDirectory()
        getGenResPublicDir().get().asFile.clearDirectory()
        getGenResMarkdownDir().get().asFile.clearDirectory()
        val process = markdownProcess.orNull ?: return
        val parser = markdownFeatures.createParser()
        val markdownEntries = buildList {
            markdownFolders.get().forEach { markdownFolder ->
                markdownFolder.files.visitFiles {
                    val pkgBase = markdownFolder.resolvedTargetPackage
                    val srcPath = pkgBase.toPath().resolve(relativePath.toString())
                    srcPath.toRelativePagePath()?.let { relativePagePath ->
                        val mdFile = file
                        val visitor = MarkdownVisitor()

                        parser
                            .parse(mdFile.readText())
                            .accept(visitor)

                        val fmElement = visitor.frontMatterElement ?: FrontMatterElement.EmptyMap
                        val funName = fmElement["funName"]?.singleOrNull()
                            ?: "${mdFile.capitalizedNameWithoutExtension}Page"
                        add(
                            MarkdownEntry(
                                filePath = relativePagePath.invariantSeparatorsPathString,
                                frontMatter = fmElement,
                                route = RouteUtils.getRoute(relativePagePath.toFile(), fmElement).toString(),
                                fqn = "${srcPath.packageFromFile()}.$funName",
                            )
                        )
                    }
                }
            }
        }
        val processScope = MarkdownBlock.ProcessScope()
        processScope.process(markdownEntries)

        fun MarkdownBlock.ProcessScope.OutputFile.generateInto(root: File) {
            File(root, filePath).apply {
                parentFile.mkdirs()
                writeText(content)
            }
        }
        processScope.markdownOutputs.forEach { outputFile ->
            outputFile.generateInto(getGenResMarkdownDir().get().asFile)
        }
        processScope.kotlinOutputs.forEach { outputFile ->
            outputFile.generateInto(getGenSrcDir().get().asFile)
        }
        processScope.publicResourceOutputs.forEach { outputFile ->
            outputFile.generateInto(getGenResPublicDir().get().asFile.resolve(publicPath.get()))
        }
    }
}
