package com.varabyte.kobwebx.gradle.markdown

import com.varabyte.kobweb.common.collect.TypedMap
import com.varabyte.kobweb.common.navigation.Route
import com.varabyte.kobweb.project.common.FqNameShortcut
import com.varabyte.kobweb.project.common.PackageName
import com.varabyte.kobweb.project.common.PackageShortcut
import com.varabyte.kobwebx.frontmatter.FrontMatterElement
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.FootnoteBackReference
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.FootnoteListSection
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.ReferencedFootnoteDefinition
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.NumberedFootnoteReference
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.moveFootnotesToPageEnd
import com.varabyte.kobwebx.gradle.markdown.ext.kobwebcall.KobwebCall
import com.varabyte.kobwebx.gradle.markdown.ext.kobwebcall.KobwebCallBlock
import com.varabyte.kobwebx.gradle.markdown.ext.kobwebcall.KobwebCallBlockVisitor
import com.varabyte.kobwebx.gradle.markdown.frontmatter.FrontMatterBlock
import com.varabyte.kobwebx.gradle.markdown.handlers.JB_DOM
import com.varabyte.kobwebx.gradle.markdown.handlers.MarkdownHandlers
import com.varabyte.kobwebx.gradle.markdown.handlers.NodeScope
import com.varabyte.kobwebx.gradle.markdown.report.MarkdownLocation
import com.varabyte.kobwebx.gradle.markdown.report.MarkdownReporter
import com.varabyte.kobwebx.gradle.markdown.report.at
import com.varabyte.kobwebx.gradle.markdown.util.NodeCache
import com.varabyte.kobwebx.gradle.markdown.util.UniqueIdAllocator
import com.varabyte.kobwebx.gradle.markdown.util.escapeQuotes
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableBody
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.node.AbstractVisitor
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.CustomBlock
import org.commonmark.node.CustomNode
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.Image
import org.commonmark.node.IndentedCodeBlock
import org.commonmark.node.Link
import org.commonmark.node.ListBlock
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.SoftLineBreak
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text
import org.commonmark.node.ThematicBreak
import org.commonmark.renderer.Renderer
import org.gradle.api.provider.Provider
import java.util.*
import kotlin.io.path.invariantSeparatorsPathString

/** One level of indentation in generated code. */
internal const val INDENT = "    "

/**
 * A markdown renderer that generates a Kobweb source file given an input markdown file.
 *
 * @property projectGroup The group of the project, which is used to resolve package shortcuts, e.g. "com.mysite"
 * @property nodeCache Cache which allows us to look up nodes by their relative path.
 * @property defaultRoot The default root layout to use if not specified in the markdown file. If null, and no root is
 *   specified by the markdown file, then no outer root node will be added to the page.
 * @property imports A list of additional imports to include at the top of the generated file.
 * @property handlers A set of handlers that can be used to customize how different markdown nodes are rendered.
 * @property funName The name of the page function that will be generated.
 * @property reporter A reporter that can be used to log warnings and errors.
 */
class KotlinRenderer internal constructor(
    private val projectGroup: String,
    private val nodeCache: NodeCache,
    private val defaultLayout: String?,
    private val defaultRoot: String?,
    private val imports: List<String>,
    private val handlers: MarkdownHandlers,
    private val funName: String,
    // If true, we have access to the `MarkdownContext` class and CompositionLocal
    private val dependsOnMarkdownArtifact: Boolean,
    private val reporter: MarkdownReporter,
) : Renderer {
    private var indentCount = 0
    private val indent get() = INDENT.repeat(indentCount)

    // Flexible data which can be used by Node handlers however they need
    private val data = TypedMap().apply {
        set(MarkdownHandlers.DataKeys.ProjectGroup, projectGroup)
        set(MarkdownHandlers.DataKeys.PageIds, UniqueIdAllocator())
    }

    override fun render(node: Node, output: Appendable) {
        node.accept(SoftLineBreakConversionVisitor())
        if (handlers.generateHeaderIds.get()) node.accept(HeadingIdAllocationVisitor())
        node.moveFootnotesToPageEnd(generateId = { text -> handlers.allocateId(text, data) })
        node.accept(TextMergingVisitor())

        val frontMatterData = with(FrontMatterVisitor()) {
            node.accept(this)
            this.data
        }

        val metadataEntry = nodeCache.metadata.getValue(node)

        output.append(
            buildString {
                appendLine("package ${metadataEntry.`package`}")
                appendLine()
                appendLine("import androidx.compose.runtime.*")
                appendLine("import com.varabyte.kobweb.core.Page")
                appendLine("import com.varabyte.kobweb.core.data.*")
                appendLine("import com.varabyte.kobweb.core.layout.Layout")
                appendLine("import com.varabyte.kobweb.core.layout.NoLayout")
                appendLine("import com.varabyte.kobweb.core.init.InitRoute")
                appendLine("import com.varabyte.kobweb.core.init.InitRouteContext")
                if (dependsOnMarkdownArtifact) {
                    appendLine("import com.varabyte.kobwebx.frontmatter.*")
                    appendLine("import com.varabyte.kobwebx.markdown.*")
                }
                (imports + frontMatterData?.imports.orEmpty()).forEach { importPath ->
                    appendLine("import ${PackageName(projectGroup).resolveImport(importPath)}")
                }

                appendLine()

                if (metadataEntry.routeWithSlug != null && dependsOnMarkdownArtifact) {
                    appendLine("@InitRoute")
                    appendLine("fun init${frontMatterData?.funName ?: funName}(ctx: InitRouteContext) {")
                    ++indentCount

                    fun StringBuilder.appendElement(key: String, element: FrontMatterElement) {
                        when (element) {
                            is FrontMatterElement.Scalar -> {
                                append("addScalar(\"$key\", \"${element.scalar.escapeQuotes()}\"); ")
                            }

                            is FrontMatterElement.ValueList -> {
                                append("addList(\"$key\") { ")
                                element.list.mapNotNull { it.scalarOrNull() }.forEach { scalar ->
                                    append("addScalar(\"${scalar.escapeQuotes()}\"); ")
                                }
                                append("}; ")
                            }

                            is FrontMatterElement.ValueMap -> {
                                append("addMap(\"$key\") { ")
                                element.map.forEach { (key, value) ->
                                    appendElement(key, value)
                                }
                                append("}; ")
                            }
                        }
                    }

                    val fmElementStr = frontMatterData?.filterUserData()?.takeIf { it.map.isNotEmpty() }?.let { filteredUserData ->
                        buildString {
                            append("FrontMatterElement.Builder { ")
                            filteredUserData.map.forEach { (key, value) ->
                                appendElement(key, value)
                            }
                            append("}")
                        }
                    } ?: "FrontMatterElement.EmptyMap"

                    val mdCtx = buildString {
                        append("MarkdownContext(")
                        append("\"${metadataEntry.sourceFilePath.invariantSeparatorsPathString}\"")
                        append(", ")
                        append(fmElementStr)
                        append(")")
                    }
                    appendLine("${indent}ctx.data.add($mdCtx)")
                    --indentCount
                    appendLine("}")
                    appendLine()
                }

                metadataEntry.routeWithSlug?.let { routeWithSlug ->
                    append("@Page(\"")
                    append(frontMatterData?.routeOverride?.let {
                        if (it.startsWith("/")) it else metadataEntry.routeWithoutSlug + it
                    } ?: routeWithSlug)
                    appendLine("\")")

                    (frontMatterData?.layout ?: defaultLayout)?.let { layout ->
                        if (layout.isNotEmpty()) {
                            appendLine("@Layout(\"$layout\")")
                        } else {
                            appendLine("@NoLayout")
                        }
                    }
                }

                appendLine("@Composable")
                appendLine("fun ${frontMatterData?.funName ?: funName}() {")
            }
        )

        indentCount++
        RenderVisitor(output, metadataEntry, frontMatterData).visitAndFinish(node)
        indentCount--

        assert(indentCount == 0)
        output.appendLine("}")
    }

    override fun render(node: Node): String {
        return buildString {
            render(node, this)
        }
    }

    private fun RenderVisitor.visitAndFinish(node: Node) {
        node.accept(this)
        finish()
    }

    private inner class HeadingIdAllocationVisitor : AbstractVisitor() {
        override fun visit(heading: Heading) {
            val _ = handlers.headingId(heading, data)
        }
    }

    /** Soft breaks between lines should just become spaces. */
    private inner class SoftLineBreakConversionVisitor : AbstractVisitor() {
        override fun visit(softLineBreak: SoftLineBreak) {
            val space = Text(" ")
            space.sourceSpans = softLineBreak.sourceSpans
            softLineBreak.insertAfter(space)
            softLineBreak.unlink()
        }
    }

    /** Avoid a bunch of unnecessary calls to Text functions by merging all sibling text strings together. */
    private inner class TextMergingVisitor : AbstractVisitor() {
        override fun visit(text: Text) {
            (text.previous as? Text)?.let { textPrev ->
                val merged = Text(textPrev.literal + text.literal)
                merged.sourceSpans = textPrev.sourceSpans + text.sourceSpans
                textPrev.insertBefore(merged)
                textPrev.unlink()
                text.unlink()
            }
        }
    }

    private class FrontMatterData(val raw: FrontMatterElement.ValueMap) {
        val root: String? get() = raw.map["root"]?.scalarOrNull()
        val layout: String? get() = raw.map["layout"]?.scalarOrNull()
        val funName: String? get() = raw.map["funName"]?.scalarOrNull()
        val imports: List<String>? get() = raw.map["imports"]?.scalarList() ?: emptyList()
        val routeOverride: String? get() = raw.map["routeOverride"]?.scalarOrNull()

        // Hide front matter data from the user that is meant to be consumed by the renderer
        fun filterUserData(): FrontMatterElement.ValueMap {
            return FrontMatterElement.ValueMap(raw.map.filterKeys {
                it != "root" &&
                    it != "layout" &&
                    it != "funName" &&
                    it != "imports" &&
                    it != "routeOverride"
            })
        }
    }

    /** Read data out of the front matter block (if present) */
    private inner class FrontMatterVisitor : AbstractVisitor() {
        var data: FrontMatterData? = null
            private set

        override fun visit(customBlock: CustomBlock) {
            if (customBlock is FrontMatterBlock) {
                data = FrontMatterData(customBlock.frontMatterNode.element)
            }
        }
    }

    private inner class RenderVisitor(
        private val output: Appendable,
        private val metadataEntry: NodeCache.Metadata.Entry,
        frontMatterData: FrontMatterData?
    ) :
        AbstractVisitor() {
        private val onFinish = Stack<() -> Unit>()

        private val fileLocation = MarkdownLocation(metadataEntry.sourceFile, metadataEntry.sourceFilePath)
        private fun Node.toLocation(): MarkdownLocation {
            val span = sourceSpans.firstOrNull() ?: return fileLocation
            return MarkdownLocation(
                metadataEntry.sourceFile,
                metadataEntry.sourceFilePath,
                MarkdownLocation.Position(line = span.lineIndex + 1, column = span.columnIndex + 1),
            )
        }

        fun finish() {
            onFinish.forEach { action -> action() }
        }

        init {
            // If "root" is set in the YAML block, that represents a top-level composable which should wrap
            // everything else.
            // A user is expected either to specify a layout (the new way) or a root (the old way), but not both.
            // Even if you can conceive of a case where you might want to specify both, it would probably be cleaner
            // if you updated the layout instead.
            val hasLayout = (frontMatterData?.layout ?: defaultLayout) != null
            // Only warn about a root from front matter. A build script `defaultRoot` being overridden by a page's
            // layout is expected while a site migrates from roots to layouts one page at a time.
            if (hasLayout && !frontMatterData?.root.isNullOrBlank()) {
                val layoutSource = if (frontMatterData?.layout != null) {
                    "the front matter also sets `layout`"
                } else {
                    "the build script sets `markdown.defaultLayout`"
                }
                reporter.warn(fileLocation, "Front matter sets `root`, but it is ignored because $layoutSource. Consider deleting the unused `root` value.")
            }
            val root = (frontMatterData?.root ?: defaultRoot)?.takeUnless { hasLayout }?.takeUnless { it.isBlank() }
            if (root != null) {
                visit(KobwebCall(root, appendBrace = true))
                ++indentCount
            }

            onFinish += {
                if (root != null) {
                    --indentCount
                    output.appendLine("$indent}")
                }
            }
        }

        private fun <N : Node> doVisit(node: N, composableCall: Provider<NodeScope.(N) -> String>) {
            // Handlers only see their own node, so their reports are about that node's location
            val scope = NodeScope(reporter.at(node.toLocation()), data, indentCount)
            composableCall.get().invoke(scope, node).takeIf { it.isNotBlank() }?.let { code ->
                // Remove leading indentation and trailing newlines (if any) because we add them ourselves
                doVisit(node, code.trim(), scope)
            }
        }

        private fun doVisit(node: Node, code: String, scope: NodeScope) {
            val children = scope.childrenOverride ?: sequence<Node> {
                var curr: Node? = node.firstChild
                while (curr != null) {
                    yield(curr)
                    curr = curr.next
                }
            }.toList()

            if (code.last() == '}' && !code.contains('{')) {
                --indentCount
            }
            output.append("$indent$code")
            // If this is a single line call (no children), we need to explicitly add the "()" parens if not already
            // done by the caller. Otherwise, we'll do "composableCall { ... }", which is really calling a function with
            // a lambda.
            if (code.last().isLetterOrDigit() && children.isEmpty()) {
                output.append("()")
            } else if (code.last() == '{') {
                ++indentCount
            }

            if (children.isNotEmpty()) {
                output.appendLine(" {")
                ++indentCount
                children.forEach { child -> child.accept(this) }
                --indentCount
                output.appendLine("$indent}")
            } else {
                output.appendLine()
            }
        }

        override fun visit(blockQuote: BlockQuote) {
            doVisit(blockQuote, handlers.blockquote)
        }

        override fun visit(code: Code) {
            doVisit(code, handlers.inlineCode)
        }

        override fun visit(emphasis: Emphasis) {
            doVisit(emphasis, handlers.em)
        }

        override fun visit(fencedCodeBlock: FencedCodeBlock) {
            doVisit(fencedCodeBlock, handlers.code)
        }

        override fun visit(hardLineBreak: HardLineBreak) {
            doVisit(hardLineBreak, handlers.br)
        }

        override fun visit(heading: Heading) {
            doVisit(heading, handlers.heading)
        }

        override fun visit(thematicBreak: ThematicBreak) {
            doVisit(thematicBreak, handlers.hr)
        }

        override fun visit(htmlInline: HtmlInline) {
            doVisit(htmlInline, handlers.inlineTag)
        }

        override fun visit(htmlBlock: HtmlBlock) {
            doVisit(htmlBlock, handlers.html)
        }

        override fun visit(image: Image) {
            doVisit(image, handlers.img)
        }

        override fun visit(indentedCodeBlock: IndentedCodeBlock) {
            // Delegate to fenced code blocks, which (as far as I can tell) are a superset of indented code blocks
            val fenced = FencedCodeBlock().apply { literal = indentedCodeBlock.literal }
            visit(fenced)
        }

        override fun visit(link: Link) {
            // Relative links to other Markdown files, if they are present, get converted to their corresponding
            // generated routes, e.g. "[link](a/b.md)" -> "[link](a/b)". This isn't as simple as dropping the ".md"
            // extension however -- some pages override their route (e.g. "b.md" actually routes to "c/d"), and we
            // handle that here as well. We intentionally avoid absolute links
            // (e.g. "[link](http://path/to/example.md)"), since in that case, the user is explicitly linking to an
            // external resource.
            // A query or fragment (e.g. "b.md#intro") isn't part of the file path, so set it aside and re-append it
            val suffixStart = link.destination.indexOfAny(charArrayOf('?', '#')).takeIf { it >= 0 }
                ?: link.destination.length
            val linkPath = link.destination.substring(0, suffixStart)
            val linkSuffix = link.destination.substring(suffixStart)
            if (linkPath.endsWith(".md") && !linkPath.contains("://")) {
                val destinationPath = metadataEntry.sourceFilePath.resolveSibling(linkPath).normalize().toString()
                val destinationNode = nodeCache.getRelative(destinationPath.removePrefix("/"))
                if (destinationNode != null) {
                    // Only Markdown files under the pages package get a route. Others (e.g. a component written in
                    // Markdown) are only usable from code, so there's nothing for a link to point at.
                    val destinationRouteWithSlug = nodeCache.metadata.getValue(destinationNode).routeWithSlug
                        ?: error("Markdown file link '${link.destination}' in '${metadataEntry.sourceFilePath}' links to a Markdown file which is not a page (its package is not under the pages package), so it has no route to link to.")

                    // Retrieve the destination's route override, if present
                    val frontMatterData = with(FrontMatterVisitor()) {
                        destinationNode.accept(this)
                        this.data
                    }

                    val route = Route(frontMatterData?.routeOverride ?: destinationRouteWithSlug)
                    if (route.isDynamic) {
                        error("Markdown file link '${link.destination}' links to file with dynamic route override. This is not supported!")
                    }

                    link.destination = route.resolve(destinationPath) + linkSuffix
                }
            }

            doVisit(link, handlers.a)
        }

        override fun visit(listItem: ListItem) {
            doVisit(listItem, handlers.li)
        }

        override fun visit(bulletList: BulletList) {
            doVisit(bulletList, handlers.ul)
        }

        override fun visit(orderedList: OrderedList) {
            doVisit(orderedList, handlers.ol)
        }

        override fun visit(paragraph: Paragraph) {
            // Detect:
            // <ul>
            //   <li><p>Markdown wraps list item text in paragraphs -- yes, it's surprising</p></li>
            fun Paragraph.isInTightList() = (parent?.parent as? ListBlock)?.isTight ?: false
            if (paragraph.isInTightList()) {
                visitChildren(paragraph)
            } else {
                doVisit(paragraph, handlers.p)
            }
        }

        override fun visit(strongEmphasis: StrongEmphasis) {
            doVisit(strongEmphasis, handlers.strong)
        }

        override fun visit(text: Text) {
            doVisit(text, handlers.text)
        }

        override fun visit(customNode: CustomNode) {
            when (customNode) {
                is KobwebCall -> {
                    output.appendLine("$indent${customNode.toFqn(projectGroup)}")
                }

                is NumberedFootnoteReference -> doVisit(customNode, handlers.footnoteReferenceLink)
                is FootnoteBackReference -> doVisit(customNode, handlers.footnoteBackReference)

                is TableHead -> visit(customNode)
                is TableBody -> visit(customNode)
                is TableRow -> visit(customNode)
                is TableCell -> visit(customNode)

                else -> {
                    val unhandledNodeName = customNode::class.simpleName!!
                    reporter.warn(customNode.toLocation(), "Unhandled Markdown custom node: $unhandledNodeName. Consider reporting this at: https://github.com/varabyte/kobweb/issues/new?labels=bug&template=bug_report.md&title=Unhandled%20Markdown%20node%20%22$unhandledNodeName%22")
                }
            }
        }

        private fun visit(table: TableBlock) {
            doVisit(table, handlers.table)
        }

        private fun visit(tableHead: TableHead) {
            doVisit(tableHead, handlers.thead)
        }

        private fun visit(tableBody: TableBody) {
            doVisit(tableBody, handlers.tbody)
        }

        private fun visit(tableRow: TableRow) {
            doVisit(tableRow, handlers.tr)
        }

        private fun visit(tableCell: TableCell) {
            if (tableCell.isHeader) {
                doVisit(tableCell, handlers.th)
            } else {
                doVisit(tableCell, handlers.td)
            }
        }

        override fun visit(customBlock: CustomBlock) {
            when (customBlock) {
                is KobwebCallBlock -> {
                    val visitor = KobwebCallBlockVisitor()
                    customBlock.accept(visitor)
                    visitor.call?.let { call ->
                        visit(call)
                        visitor.childrenNodes?.let { children ->
                            ++indentCount
                            children.forEach { node -> node.accept(this) }
                            --indentCount
                            output.appendLine("$indent}")
                        }
                    }
                }

                is FootnoteListSection -> doVisit(customBlock, handlers.footnoteListSection)
                is ReferencedFootnoteDefinition -> {
                    val scope = NodeScope(reporter.at(customBlock.toLocation()), data, indentCount)
                    val id = with(handlers) { customBlock.id.escapeSingleQuotedText() }
                    doVisit(customBlock, "$JB_DOM.Li(attrs = { id(\"$id\") })", scope)
                }

                is FrontMatterBlock -> {
                    // No-op. We don't need to do anything here because we already handled parsing front matter earlier.
                }

                is TableBlock -> visit(customBlock)

                else -> {
                    val unhandledBlockName = customBlock::class.simpleName!!
                    reporter.warn(customBlock.toLocation(), "Unhandled Markdown custom block: $unhandledBlockName. Consider reporting this at: https://github.com/varabyte/kobweb/issues/new?labels=bug&template=bug_report.md&title=Unhandled%20Markdown%20block%20%22$unhandledBlockName%22")
                }
            }
        }
    }
}

/**
 * Resolve an import path (which may use a package shortcut) relative to this package.
 *
 * An import path is either a fully qualified name (e.g. ".components.widgets.Button") or a package followed by a
 * wildcard (e.g. ".components.widgets.*"), and either can be followed by an alias (e.g. "... as MyButton").
 */
private fun PackageName.resolveImport(importPath: String): String {
    val path = importPath.substringBefore(" as ")
    val alias = importPath.removePrefix(path)
    val resolvedPath = if (path.endsWith("*")) {
        val pkg = path.removeSuffix("*").removeSuffix(".").ifEmpty { "." }
        "${resolve(PackageShortcut(pkg))}.*"
    } else {
        resolve(FqNameShortcut(path)).value
    }
    return resolvedPath + alias
}
