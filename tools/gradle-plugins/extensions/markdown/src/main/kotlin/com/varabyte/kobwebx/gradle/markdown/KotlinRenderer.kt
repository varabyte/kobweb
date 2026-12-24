package com.varabyte.kobwebx.gradle.markdown

import com.varabyte.kobweb.common.collect.TypedMap
import com.varabyte.kobweb.gradle.core.util.Reporter
import com.varabyte.kobweb.project.common.FqNameShortcut
import com.varabyte.kobweb.project.common.PackageName
import com.varabyte.kobweb.project.common.PackageShortcut
import com.varabyte.kobwebx.frontmatter.FrontMatterElement
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.FootnoteBackReference
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.FootnoteSection
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.ResolvedFootnoteReference
import com.varabyte.kobwebx.gradle.markdown.ext.kobwebcall.KobwebCall
import com.varabyte.kobwebx.gradle.markdown.ext.kobwebcall.KobwebCallBlock
import com.varabyte.kobwebx.gradle.markdown.frontmatter.FrontMatterBlock
import com.varabyte.kobwebx.gradle.markdown.handlers.MarkdownHandlers
import com.varabyte.kobwebx.gradle.markdown.handlers.NodeScope
import com.varabyte.kobwebx.gradle.markdown.report.MarkdownLocation
import com.varabyte.kobwebx.gradle.markdown.report.MarkdownReporter
import com.varabyte.kobwebx.gradle.markdown.report.at
import com.varabyte.kobwebx.gradle.markdown.util.NodeCache
import com.varabyte.kobwebx.gradle.markdown.util.RouteUtils
import com.varabyte.kobwebx.gradle.markdown.util.escapeQuotes
import com.varabyte.kobwebx.gradle.markdown.util.locationOf
import com.varabyte.kobwebx.gradle.markdown.visitors.FootnoteDefinitionVisitor
import com.varabyte.kobwebx.gradle.markdown.visitors.FootnoteReferenceResolverVisitor
import com.varabyte.kobwebx.gradle.markdown.visitors.KobwebCallBlockVisitor
import org.commonmark.ext.footnotes.FootnoteDefinition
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
import org.commonmark.node.Document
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
 * A Markdown renderer that generates a Kobweb source file given an input Markdown file.
 *
 * @property projectGroup The group of the project, which is used to resolve package shortcuts, e.g. "com.mysite"
 * @property nodeCache Cache which allows us to look up nodes by their relative path.
 * @property defaultRoot The default root layout to use if not specified in the Markdown file. If null, and no root is
 *   specified by the Markdown file, then no outer root node will be added to the page.
 * @property imports A list of additional imports to include at the top of the generated file.
 * @property handlers A set of handlers that can be used to customize how different Markdown nodes are rendered.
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
    }

    override fun render(node: Node, output: Appendable) {
        // Each render produces a whole page, which only makes sense for the full parsed file
        require(node is Document) { "Expected a parsed Markdown document, got: ${node::class.simpleName}" }

        val documentMetadata = nodeCache.metadata.getValue(node)

        node.accept(SoftLineBreakConversionVisitor())
        node.accept(TextMergingVisitor())
        val footnoteDefinitionVisitor = FootnoteDefinitionVisitor()
        node.accept(footnoteDefinitionVisitor)
        node.accept(FootnoteReferenceResolverVisitor(footnoteDefinitionVisitor.definitions, documentMetadata, reporter))

        val frontMatterData = with(FrontMatterVisitor()) {
            node.accept(this)
            this.data
        }
        frontMatterData?.reportWrongTypes(
            reporter.at(MarkdownLocation(documentMetadata.sourceFile, documentMetadata.sourceFilePath))
        )

        output.append(
            buildString {
                appendLine("package ${documentMetadata.`package`}")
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

                if (documentMetadata.routeWithSlug != null && dependsOnMarkdownArtifact) {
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
                        append("\"${documentMetadata.sourceFilePath.invariantSeparatorsPathString}\"")
                        append(", ")
                        append(fmElementStr)
                        append(")")
                    }
                    appendLine("${indent}ctx.data.add($mdCtx)")
                    --indentCount
                    appendLine("}")
                    appendLine()
                }

                documentMetadata.routeWithSlug?.let { routeWithSlug ->
                    val route = RouteUtils.getRoute(routeWithSlug, frontMatterData?.routeOverride)
                    // `@Page` appends the Kotlin file's name to a route that ends in a slash, unless we say "index"
                    appendLine("@Page(\"$route${if (route.hasTrailingSlash) "index" else ""}\")")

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
        RenderVisitor(output, documentMetadata, frontMatterData).visitAndFinish(node)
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

    /** Soft breaks between lines should just become spaces. */
    private class SoftLineBreakConversionVisitor : AbstractVisitor() {
        override fun visit(softLineBreak: SoftLineBreak) {
            val space = Text(" ")
            space.sourceSpans = softLineBreak.sourceSpans
            softLineBreak.insertAfter(space)
            softLineBreak.unlink()
        }
    }

    /** Avoid a bunch of unnecessary calls to Text functions by merging all sibling text strings together. */
    private class TextMergingVisitor : AbstractVisitor() {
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
        private object Keys {
            const val ROOT = "root"
            const val LAYOUT = "layout"
            const val IMPORTS = "imports"
            const val FUN_NAME = "funName"
            const val ROUTE_OVERRIDE = "routeOverride"
        }

        companion object {
            private val STRING_KEYS = setOf(Keys.ROOT, Keys.LAYOUT, Keys.FUN_NAME, Keys.ROUTE_OVERRIDE)
            private val ALL_KOBWEB_KEYS = STRING_KEYS + Keys.IMPORTS
        }

        val root: String? get() = raw.map[Keys.ROOT]?.scalarOrNull()
        val layout: String? get() = raw.map[Keys.LAYOUT]?.scalarOrNull()
        val funName: String? get() = raw.map[Keys.FUN_NAME]?.scalarOrNull()
        val imports: List<String> get() = raw.map[Keys.IMPORTS]?.scalarList() ?: emptyList()
        val routeOverride: String? get() = raw.map[Keys.ROUTE_OVERRIDE]?.scalarOrNull()

        // Hide front matter data from the user that is meant to be consumed by the renderer
        fun filterUserData(): FrontMatterElement.ValueMap {
            return FrontMatterElement.ValueMap(raw.map.filterKeys { it !in ALL_KOBWEB_KEYS })
        }

        /**
         * Report keys read by the renderer whose values have the wrong type.
         *
         * Such values are otherwise ignored without a word, and unquoted YAML makes them easy to write by accident. For
         * example, `routeOverride: {id}` is a map, not a string.
         */
        fun reportWrongTypes(reporter: Reporter) {
            fun FrontMatterElement.typeName() = when (this) {
                is FrontMatterElement.Scalar -> "string"
                is FrontMatterElement.ValueList -> "list"
                is FrontMatterElement.ValueMap -> "map"
            }

            STRING_KEYS.forEach { key ->
                val value = raw.map[key] ?: return@forEach
                if (value !is FrontMatterElement.Scalar) {
                    reporter.error("Front matter `$key` must be a string, but YAML parsed it as a ${value.typeName()}. Wrap the value in quotes to keep it as text.")
                }
            }

            // An empty `imports:` is YAML null, which the parser turns into an empty string, so treat it as no imports
            val imports = raw.map[Keys.IMPORTS]
            if (imports != null && imports !is FrontMatterElement.ValueList && imports.scalarOrNull()?.isEmpty() != true) {
                reporter.error("Front matter `${Keys.IMPORTS}` must be a list of strings, but YAML parsed it as a ${imports.typeName()}. Write each import as a list item, e.g. `${Keys.IMPORTS}: [\".components.widgets.*\"]`.")
            }
        }
    }

    /** Read data out of the front matter block (if present) */
    private class FrontMatterVisitor : AbstractVisitor() {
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
        private val documentMetadata: NodeCache.Metadata.Entry,
        frontMatterData: FrontMatterData?
    ) :
        AbstractVisitor() {
        private val onFinish = Stack<() -> Unit>()

        private val fileLocation = MarkdownLocation(documentMetadata.sourceFile, documentMetadata.sourceFilePath)
        private fun Node.toLocation() = documentMetadata.locationOf(this)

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
                val layoutSource = if (frontMatterData.layout != null) {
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
            val children = scope.childrenOverride ?: sequence {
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
                val destinationPath = documentMetadata.sourceFilePath.resolveSibling(linkPath).normalize().toString()
                val destinationNode = nodeCache.getRelative(destinationPath.removePrefix("/"))
                if (destinationNode != null) {
                    // Only Markdown files under the pages package get a route. Others (e.g. a component written in
                    // Markdown) are only usable from code, so there's nothing for a link to point at.
                    val destinationRouteWithSlug = nodeCache.metadata.getValue(destinationNode).routeWithSlug
                        ?: error("Markdown file link '${link.destination}' in '${documentMetadata.sourceFilePath}' links to a Markdown file which is not a page (its package is not under the pages package), so it has no route to link to.")

                    // Retrieve the destination's route override, if present
                    val frontMatterData = with(FrontMatterVisitor()) {
                        destinationNode.accept(this)
                        this.data
                    }

                    val route = RouteUtils.getRoute(destinationRouteWithSlug, frontMatterData?.routeOverride)
                    if (route.isDynamic) {
                        error("Markdown file link '${link.destination}' links to file with dynamic route override. This is not supported!")
                    }

                    link.destination = "$route$linkSuffix"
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

                is ResolvedFootnoteReference -> doVisit(customNode, handlers.footnoteReference)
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
                        if (call.appendBrace) {
                            ++indentCount
                            visitor.childrenNodes?.forEach { node -> node.accept(this) }
                            --indentCount
                            output.appendLine("$indent}")
                        }
                    }
                }

                is FootnoteSection -> doVisit(customBlock, handlers.footnoteSection)
                is FootnoteDefinition -> doVisit(customBlock, handlers.footnoteDefinition)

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
