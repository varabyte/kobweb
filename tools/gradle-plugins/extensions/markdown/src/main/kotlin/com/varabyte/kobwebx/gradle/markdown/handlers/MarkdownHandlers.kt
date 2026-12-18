@file:Suppress("LeakingThis") // Following official Gradle guidance

package com.varabyte.kobwebx.gradle.markdown.handlers

import com.varabyte.kobweb.common.collect.Key
import com.varabyte.kobweb.common.collect.TypedMap
import com.varabyte.kobweb.gradle.core.util.Reporter
import com.varabyte.kobweb.gradle.core.util.getJsDependencyResults
import com.varabyte.kobweb.gradle.core.util.hasDependencyNamed
import com.varabyte.kobwebx.gradle.markdown.INDENT
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.FootnoteBackReference
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.FootnoteSection
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.ResolvedFootnoteReference
import com.varabyte.kobwebx.gradle.markdown.util.escapeBackslashes
import com.varabyte.kobwebx.gradle.markdown.util.escapeDollars
import com.varabyte.kobwebx.gradle.markdown.util.escapeNewLines
import com.varabyte.kobwebx.gradle.markdown.util.escapeQuotes
import com.varabyte.kobwebx.gradle.markdown.util.escapeTripleQuotes
import com.varabyte.kobwebx.gradle.markdown.util.IdDeduplicator
import com.varabyte.kobwebx.gradle.markdown.util.nestedLiteral
import org.commonmark.ext.footnotes.FootnoteDefinition
import org.commonmark.ext.gfm.tables.TableBlock
import org.commonmark.ext.gfm.tables.TableBody
import org.commonmark.ext.gfm.tables.TableCell
import org.commonmark.ext.gfm.tables.TableHead
import org.commonmark.ext.gfm.tables.TableRow
import org.commonmark.node.BlockQuote
import org.commonmark.node.BulletList
import org.commonmark.node.Code
import org.commonmark.node.Emphasis
import org.commonmark.node.FencedCodeBlock
import org.commonmark.node.HardLineBreak
import org.commonmark.node.Heading
import org.commonmark.node.HtmlBlock
import org.commonmark.node.HtmlInline
import org.commonmark.node.Image
import org.commonmark.node.Link
import org.commonmark.node.ListItem
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.StrongEmphasis
import org.commonmark.node.Text
import org.commonmark.node.ThematicBreak
import org.gradle.api.Project
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Nested
import org.jsoup.Jsoup
import org.jsoup.nodes.Attributes
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode
import org.jsoup.parser.Tag
import javax.inject.Inject

internal const val JB_DOM = "org.jetbrains.compose.web.dom"
internal const val KOBWEB_DOM = "com.varabyte.kobweb.compose.dom"
internal const val W3C_DOM = "org.w3c.dom"
internal const val SILK = "com.varabyte.kobweb.silk.components"

/**
 * Data available to [MarkdownHandlers] callbacks
 *
 * @param reporter A logger useful for reporting errors or warnings.
 * @param data A simple map that is created once per file and can be used by components however they want to.
 */
class NodeScope(val reporter: Reporter, val data: TypedMap, private val indentCountBase: Int = 0) {
    /** If set, will cause the Markdown visit to visit these nodes instead of the node's original children. */
    var childrenOverride: List<Node>? = null

    /**
     * Convenience method for adding indents in front of your lines of code.
     *
     * The indent applied here will be consistent with the indent used by the Markdown -> Kotlin renderer.
     */
    fun indent(indentCount: Int) = INDENT.repeat(indentCountBase + indentCount)
}

/**
 * Register custom handlers for various Markdown elements.
 *
 * For example, if your project declares a fancy, custom horizontal rule, you can register it like so:
 *
 * ```
 * kobweb {
 *   markdown {
 *     handlers {
 *       hr.set { "com.myproject.components.widgets.FancyRule()" }
 *     }
 *   }
 * }
 * ```
 */
abstract class MarkdownHandlers @Inject constructor(project: Project) {
    /**
     * Keys which can be used to read/write data values into/out of the [NodeScope.data] container.
     */
    object DataKeys {
        /** Key used by [Heading] nodes to store IDs they generated for themselves. */
        val HeadingIds = Key.create<MutableMap<Heading, String>>("md.heading.ids")

        /**
         * Key used to fetch the project group name.
         *
         * Using this instead of `project.group` avoids conflicting with the Gradle build cache.
         */
        val ProjectGroup = Key.create<String>("md.project.group")

        /** Key used to fetch the deduplicator that keeps generated HTML IDs unique across the page. */
        internal val IdDeduplicator = Key.create<IdDeduplicator>("md.id.deduplicator")

        /** Key used to fetch the page's footnote IDs. Read them through [footnoteIds]. */
        internal val FootnoteIds = Key.create<FootnoteIds>("md.footnote.ids")
    }

    /**
     * Use Silk components instead of Compose HTML components when relevant.
     *
     * If the user's project doesn't have a dependency on the Silk library, this should be set to false.
     */
    @get:Input
    abstract val useSilk: Property<Boolean>

    /**
     * If true, attach an auto-generated header ID to each header element.
     *
     * For example,
     *
     * ```markdown
     * # This Is A Section
     * ```
     *
     * will generate a header tag with `id="this-is-a-section"`.
     *
     * A heading whose ID repeats one already on the page gets a `-2`, `-3`, ... suffix. A heading whose ID comes out
     * blank (e.g. `# 🎉`) gets no ID, and the build warns about it.
     *
     * See also [idGenerator] if you need to override the default algorithm used for generating these IDs.
     */
    @get:Input
    abstract val generateHeaderIds: Property<Boolean>

    /**
     * Handler for converting some incoming text (fairly unconstrained) into a final string value that should be used as
     * an ID for a URL fragment.
     *
     * By default, this keeps letters and digits (lowercased) and converts everything else to hyphens, merging repeated
     * hyphens and trimming them from both ends.
     *
     * However, if your project needs more fine-grained control over the generated names, you can set this callback
     * however you see fit.
     *
     * If you override this callback, make sure it returns a valid HTML ID, which can't contain whitespace. See also
     * https://html.spec.whatwg.org/multipage/dom.html#the-id-attribute
     *
     * @see generateHeaderIds
     */
    @get:Nested
    abstract val idGenerator: Property<(String) -> String>

    @get:Nested
    abstract val text: Property<NodeScope.(Text) -> String>
    @get:Nested
    abstract val img: Property<NodeScope.(Image) -> String>
    @get:Nested
    abstract val heading: Property<NodeScope.(Heading) -> String>
    @get:Nested
    abstract val p: Property<NodeScope.(Paragraph) -> String>
    @get:Nested
    abstract val br: Property<NodeScope.(HardLineBreak) -> String>
    /**
     * Handler which renders _any_ link in the document.
     *
     * For example, this will be used both by normal links, e.g. `[ex](https://example.com)`, as well as footnote links.
     *
     * Override this instead of [a] unless you specifically only want to affect the look and feel of normal Markdown
     * links.
     */
    @get:Nested
    abstract val link: Property<NodeScope.(LinkData) -> String>
    @get:Nested
    abstract val a: Property<NodeScope.(Link) -> String>
    @get:Nested
    abstract val em: Property<NodeScope.(Emphasis) -> String>
    @get:Nested
    abstract val strong: Property<NodeScope.(StrongEmphasis) -> String>
    @get:Nested
    abstract val hr: Property<NodeScope.(ThematicBreak) -> String>
    @get:Nested
    abstract val ul: Property<NodeScope.(BulletList) -> String>
    @get:Nested
    abstract val ol: Property<NodeScope.(OrderedList) -> String>
    @get:Nested
    abstract val li: Property<NodeScope.(ListItem) -> String>
    @get:Nested
    abstract val code: Property<NodeScope.(FencedCodeBlock) -> String>
    @get:Nested
    abstract val inlineCode: Property<NodeScope.(Code) -> String>
    @get:Nested
    abstract val blockquote: Property<NodeScope.(BlockQuote) -> String>
    @get:Nested
    abstract val table: Property<NodeScope.(TableBlock) -> String>
    @get:Nested
    abstract val thead: Property<NodeScope.(TableHead) -> String>
    @get:Nested
    abstract val tbody: Property<NodeScope.(TableBody) -> String>
    @get:Nested
    abstract val tr: Property<NodeScope.(TableRow) -> String>
    @get:Nested
    abstract val td: Property<NodeScope.(TableCell) -> String>
    @get:Nested
    abstract val th: Property<NodeScope.(TableCell) -> String>

    /**
     * Handler for a reference to a footnote in the text.
     *
     * Use [footnoteIds] to link it to its definition.
     *
     * By default, the link itself is rendered by the [link] handler.
     */
    @get:Nested
    abstract val footnoteReference: Property<NodeScope.(ResolvedFootnoteReference) -> String>
    /** Handler for the section at the end of the page that lists the footnotes. */
    @get:Nested
    abstract val footnoteSection: Property<NodeScope.(FootnoteSection) -> String>
    /** Handler for a single footnote in the [footnoteSection]. Use [footnoteIds] to give it the ID references link to. */
    @get:Nested
    abstract val footnoteDefinition: Property<NodeScope.(FootnoteDefinition) -> String>
    /**
     * Handler for a link at the end of a footnote, back to one of its references.
     *
     * Use [footnoteIds] to find the reference it links to.
     *
     * By default, the link itself is rendered by the [link] handler.
     */
    @get:Nested
    abstract val footnoteBackReference: Property<NodeScope.(FootnoteBackReference) -> String>

    /** Handler which is fed the raw text (name and attributes) within an opening tag, e.g. `span id="demo"` */
    @get:Nested
    abstract val rawTag: Property<NodeScope.(String) -> String>
    @get:Nested
    abstract val inlineTag: Property<NodeScope.(HtmlInline) -> String>

    @get:Nested
    abstract val html: Property<NodeScope.(HtmlBlock) -> String>

    fun String.escapeSingleQuotedText() = escapeBackslashes().escapeQuotes().escapeDollars().escapeNewLines()
    fun String.escapeTripleQuotedText() = escapeDollars().escapeTripleQuotes()

    private val NodeScope.idDeduplicator: IdDeduplicator
        get() = data.computeIfAbsent(DataKeys.IdDeduplicator) { IdDeduplicator(produceSuffix = { "-$it" }) }

    /**
     * The HTML IDs of this page's footnotes, shared by every footnote handler.
     *
     * For example, a custom [footnoteDefinition] handler can give its element the ID that references link to:
     *
     * ```
     * footnoteDefinition.set { "com.myproject.components.widgets.Footnote(id = \"${footnoteIds.definitionId(it.label)}\")" }
     * ```
     */
    val NodeScope.footnoteIds: FootnoteIds
        get() {
            // Fetched outside `computeIfAbsent`, since creating it may add to `data`, which the map can't handle
            // while it's computing another value
            val deduplicator = idDeduplicator
            return data.computeIfAbsent(DataKeys.FootnoteIds) { FootnoteIds(deduplicator, idGenerator.get()) }
        }

    /**
     * Data pulled out of an [Image] node into an easier-to-consume format.
     *
     * @see processImage
     */
    class ImageData(val destination: String, val altText: String, val title: String?)

    /**
     * The parts of a link, passed to the [link] handler.
     *
     * Construct this with raw text. Its properties are escaped, ready to paste into generated code, like [ImageData]'s.
     */
    inner class LinkData(
        destination: String,
        title: String? = null,
        classes: List<String> = emptyList(),
        ariaLabel: String? = null,
    ) {
        val destination = destination.escapeSingleQuotedText()
        val title = title?.escapeSingleQuotedText()
        val classes = classes.map { it.escapeSingleQuotedText() }
        val ariaLabel = ariaLabel?.escapeSingleQuotedText()
    }

    /**
     * Helper function to process an [Image] node, passing information to a callback to generate the final output.
     *
     * Users can override the `img` handler like so:
     *
     * ```
     * kobweb {
     *   markdown {
     *     handlers {
     *       img.set {
     *         processImage(it) { data ->
     *           "com.myproject.components.widgets.ImageWidget(\"${data.destination}\", \"${data.altText}\")"
     *         }
     *       }
     *     }
     *   }
     * }
     * ```
     *
     * Users can of course process the [Image] node directly, but they should know that it carries its alt text as
     * children nodes, which this logic abstracts away.
     */
    fun NodeScope.processImage(image: Image, output: (ImageData) -> String): String {
        val altText = image.nestedLiteral.escapeSingleQuotedText()
        this.childrenOverride = emptyList()

        return output(
            ImageData(image.destination.escapeSingleQuotedText(), altText, image.title?.escapeSingleQuotedText())
        )
    }

    init {
        useSilk.convention(project.getJsDependencyResults().hasDependencyNamed("com.varabyte.kobweb:kobweb-silk"))

        generateHeaderIds.convention(true)
        idGenerator.convention { text ->
            val mergedText = text
                .map { c ->
                    when {
                        c.isLetterOrDigit() -> c.lowercase()
                        else -> '-'
                    }
                }
                .joinToString("")

            // Regexes are hard to read, so what's happening here is sometimes multiple special characters / spaces
            // could end up next to each other, causing double (or more) repeated dashes. We compress those so the
            // string doesn't look weird.
            mergedText
                .replace(Regex("""--+"""), "-")
                .removePrefix("-")
                .removeSuffix("-")
        }

        // region Markdown Node handlers

        text.convention { text -> "$JB_DOM.Text(\"${text.literal.escapeSingleQuotedText()}\")" }
        img.convention { image ->
            processImage(image) { data ->
                buildString {
                    append(if (useSilk.get()) "$SILK.graphics.Image" else "$JB_DOM.Img")
                    append("""("${data.destination}", "${data.altText}")""")
                }
            }
        }
        heading.convention { heading ->
            buildString {
                append("$JB_DOM.H${heading.level}")
                if (generateHeaderIds.get()) {
                    val text = heading.nestedLiteral
                    val baseId = idGenerator.get().invoke(text)
                    // A heading with no letters or digits (e.g. "# 🎉") generates a blank ID, which isn't valid HTML
                    if (baseId.isBlank()) {
                        reporter.warn("Heading \"$text\" generated a blank ID, so it gets no ID and can't be linked to")
                    } else {
                        val id = idDeduplicator.deduplicate(baseId)
                        data.computeIfAbsent(DataKeys.HeadingIds) { mutableMapOf() }[heading] = id
                        append("(attrs = { id(\"${id.escapeSingleQuotedText()}\") })")
                    }
                }
            }
        }
        p.convention { "$JB_DOM.P" }
        br.convention { "$JB_DOM.Br" }
        a.convention { link.get().invoke(this, LinkData(it.destination, it.title)) }
        link.convention { link ->
            val attrCalls = listOfNotNull(
                link.classes.takeIf { it.isNotEmpty() }?.let { classes ->
                    "classes(${classes.joinToString { "\"$it\"" }})"
                },
                link.title?.let { "title(\"$it\")" },
                link.ariaLabel?.let { "attr(\"aria-label\", \"$it\")" },
            ).joinToString("; ").takeIf { it.isNotEmpty() }
            if (useSilk.get()) {
                val modifier = attrCalls?.let { ", modifier = com.varabyte.kobweb.compose.ui.AttrsModifier { $it }" }
                "$SILK.navigation.Link(\"${link.destination}\"${modifier.orEmpty()})"
            } else {
                val attrs = attrCalls?.let { ", attrs = { $it }" }
                "$JB_DOM.A(\"${link.destination}\"${attrs.orEmpty()})"
            }
        }
        em.convention { "$JB_DOM.Em" }
        strong.convention { "$JB_DOM.B" }
        hr.convention {
            if (useSilk.get()) {
                "$SILK.layout.HorizontalDivider"
            } else {
                "$JB_DOM.Hr"
            }
        }
        ul.convention { "$JB_DOM.Ul" }
        ol.convention { list ->
            val start = list.markerStartNumber ?: 1
            if (start != 1) "$JB_DOM.Ol(attrs = { attr(\"start\", \"$start\") })" else "$JB_DOM.Ol"
        }
        li.convention { "$JB_DOM.Li" }
        code.convention { codeBlock ->
            val text = "\"\"\"${codeBlock.literal.escapeTripleQuotedText()}\"\"\""
            // Code blocks should generate <pre><code>...</code></pre>
            // https://daringfireball.net/projects/markdown/syntax#precode
            "$JB_DOM.Pre { $JB_DOM.Code { $JB_DOM.Text($text) } }"
        }
        inlineCode.convention { code ->
            childrenOverride = listOf(Text(code.literal))
            "$JB_DOM.Code"
        }
        blockquote.convention { blockquote ->
            if (useSilk.get()) {
                SilkCalloutBlockquoteHandler().invoke(this, blockquote)
            } else {
                "$KOBWEB_DOM.GenericTag(\"blockquote\")"
            }
        }

        table.convention { "$JB_DOM.Table" }
        thead.convention { "$JB_DOM.Thead" }
        tbody.convention { "$JB_DOM.Tbody" }
        tr.convention { "$JB_DOM.Tr" }

        // Convert a map of CSS style properties to an `style { ... }` block
        fun Map<String, String>.toStylesBlock(): String {
            val styleMap = this.takeIf { it.isNotEmpty() } ?: return ""
            return buildString {
                append("style {")
                append(styleMap.map { (key, value) -> "property(\"$key\", \"$value\")" }.joinToString(";"))
                append("}")
            }
        }

        // Convert a set of HTML attributes to an `AttrBuilderContext` lambda block.
        fun Attributes.toAttrsBlock(): String {
            val styleMap = this.takeUnless { it.isEmpty } ?: return "{}"
            return buildString {
                append("{")
                append(styleMap.joinToString(";") { (key, value) ->
                    "attr(\"$key\", \"${value.escapeSingleQuotedText()}\")"
                })
                append("}")
            }
        }

        // Create relevant `(attrs = { ... })` call parameters for a table cell
        fun TableCell.toCallParams(): String {
            val alignment = alignment ?: return ""

            val properties = mutableMapOf<String, String>()
            properties["text-align"] = alignment.name.lowercase()
            return "(attrs = { ${properties.toStylesBlock()} })"
        }

        td.convention { cell -> "$JB_DOM.Td${cell.toCallParams()}" }
        th.convention { cell -> "$JB_DOM.Th${cell.toCallParams()}" }

        footnoteReference.convention { reference ->
            val referenceId = footnoteIds.referenceId(reference.label, reference.occurrence).escapeSingleQuotedText()
            // `definitionId` does not need escaping like `referenceId`; it will get escaped by `LinkData`.
            val linkCall = link.get().invoke(this, LinkData("#${footnoteIds.definitionId(reference.label)}"))
            val attrs = "attrs = { classes(\"footnote-ref\"); id(\"$referenceId\") }"
            "$JB_DOM.Sup($attrs) { $linkCall { $JB_DOM.Text(\"${reference.number}\") } }"
        }
        footnoteSection.convention { "$JB_DOM.Section(attrs = { classes(\"footnotes\") })" }
        footnoteDefinition.convention { definition ->
            "$JB_DOM.Li(attrs = { id(\"${footnoteIds.definitionId(definition.label).escapeSingleQuotedText()}\") })"
        }
        footnoteBackReference.convention { backReference ->
            val referenceId = footnoteIds.referenceId(backReference.label, backReference.occurrence)
            val referenceName = buildString {
                append(backReference.number)
                if (backReference.occurrence > 1) append("-${backReference.occurrence}")
            }
            // `referenceId` does not need escaping here; it will get escaped by `LinkData`.
            val linkCall = link.get().invoke(
                this,
                LinkData(
                    "#$referenceId",
                    classes = listOf("footnote-backref"),
                    // The link's content is just an arrow, so the label tells screen readers where it goes
                    ariaLabel = "Back to reference $referenceName",
                )
            )
            val content = buildString {
                // `\uFE0E` (Variation Selector-15) ensures the arrow renders as text and not an emoji
                append("$JB_DOM.Text(\"↩\\uFE0E\")")
                if (backReference.occurrence > 1) {
                    append("; $JB_DOM.Sup { $JB_DOM.Text(\"${backReference.occurrence}\") }")
                }
            }
            "$linkCall { $content }"
        }

        fun String.stripTagBrackets() =
            this.removePrefix("</").removePrefix("<").removeSuffix("/>").removeSuffix(">")

        rawTag.convention { tag ->
            val element = Jsoup.parseBodyFragment("<$tag />").body().child(0)
            val name = "\"${element.tagName()}\""
            val attrs = element.attributes().toAttrsBlock()

            "$KOBWEB_DOM.GenericTag<$W3C_DOM.Element>($name, attrs = $attrs)"
        }

        fun HtmlInline.isClosingTag() = literal.startsWith("</")
        fun HtmlInline.tagName() = literal.stripTagBrackets().trim().takeWhile { !it.isWhitespace() }.lowercase()
        fun HtmlInline.isOpeningTag() =
            // Jsoup calls HTML void tags (e.g. `br`, `img`, `input`), which never get a closing tag, "empty"
            !isClosingTag() && !literal.endsWith("/>") && !Tag.valueOf(tagName()).isEmpty

        // Each inline tag is its own node, and only sibling nodes in the same paragraph can pair up, since the opening
        // and closing tags of a pair must wrap the same generated block of code.
        fun HtmlInline.hasPartnerTag(): Boolean {
            val name = tagName()
            val searchForward = isOpeningTag()
            // Opening tags nest one level deeper going forward, closing tags going backward
            var depth = 0
            var curr: Node? = this
            while (curr != null) {
                if (curr is HtmlInline && curr.tagName() == name) {
                    if (curr.isOpeningTag()) {
                        depth += if (searchForward) 1 else -1
                    } else if (curr.isClosingTag()) {
                        depth += if (searchForward) -1 else 1
                    }
                    if (depth == 0) return true
                }
                curr = if (searchForward) curr.next else curr.previous
            }
            return false
        }

        inlineTag.set { htmlInline ->
            val tag = htmlInline.literal

            // A tag without a partner reports an error but emits no brace, so the generated code stays balanced and the
            // rest of the file can still be checked for errors
            val scope = this
            buildString {
                if (!htmlInline.isClosingTag()) {
                    append(rawTag.get().invoke(scope, tag.stripTagBrackets().trim()))
                    if (htmlInline.isOpeningTag()) {
                        if (htmlInline.hasPartnerTag()) {
                            append(" {")
                        } else {
                            reporter.error("Inline HTML tag `$tag` isn't closed within its paragraph")
                        }
                    }
                } else {
                    if (htmlInline.hasPartnerTag()) {
                        append("}")
                    } else {
                        reporter.error("Inline HTML tag `$tag` has no opening tag within its paragraph")
                    }
                }
            }
        }

        html.set { htmlBlock ->
            fun renderNode(el: Element, indentCount: Int, sb: StringBuilder) {
                sb.append("${indent(indentCount)}$KOBWEB_DOM.GenericTag<$W3C_DOM.Element>(\"${el.tagName()}\"")

                if (el.attributesSize() > 0) {
                    val attrs = el.attributes().toAttrsBlock()
                    sb.append(", attrs = $attrs")
                }

                if (el.childNodeSize() > 0) {
                    sb.appendLine(") {")
                    el.childNodes().forEach { child ->
                        if (child is TextNode) {
                            if (child.text().isNotBlank()) {
                                // child text of inline html seem to begin with a newline that we don't want to treat as
                                // part of the final text.
                                // e.g.
                                // <pre>
                                // test
                                // </pre>
                                // should be the string "test", not "\ntest"
                                sb.appendLine(
                                    "${indent(indentCount + 1)}$JB_DOM.Text(\"\"\"${
                                        child.wholeText.removePrefix("\n").escapeTripleQuotedText()
                                    }\"\"\")"
                                )
                            }
                        } else if (child is Element) {
                            renderNode(child, indentCount + 1, sb)
                            if (!sb.endsWith("\n")) {
                                sb.appendLine()
                            }
                        }
                    }
                    sb.appendLine(indent(indentCount) + "}")
                } else {
                    sb.append(')')
                }
            }

            val sb = StringBuilder()
            val doc = Jsoup.parseBodyFragment(htmlBlock.literal)
            doc.body().children().forEach { root ->
                renderNode(root, indentCount = 0, sb)
                // An element without children doesn't end its line, so end it here to keep sibling elements apart
                if (!sb.endsWith("\n")) {
                    sb.appendLine()
                }
            }

            sb.toString()
        }

        // endregion
    }
}
