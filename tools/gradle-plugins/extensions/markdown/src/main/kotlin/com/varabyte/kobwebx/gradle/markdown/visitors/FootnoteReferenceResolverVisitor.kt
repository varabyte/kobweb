package com.varabyte.kobwebx.gradle.markdown.visitors

import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.FootnoteBackReference
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.FootnoteSection
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.ResolvedFootnoteReference
import com.varabyte.kobwebx.gradle.markdown.report.MarkdownReporter
import com.varabyte.kobwebx.gradle.markdown.util.NodeCache
import com.varabyte.kobwebx.gradle.markdown.util.locationOf
import org.commonmark.ext.footnotes.FootnoteDefinition
import org.commonmark.ext.footnotes.FootnoteReference
import org.commonmark.node.AbstractVisitor
import org.commonmark.node.CustomNode
import org.commonmark.node.DefinitionMap
import org.commonmark.node.Document
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.Text

/**
 * Replaces every footnote reference in a document with a [ResolvedFootnoteReference], and moves the referenced
 * [definitions] into a [FootnoteSection] at the end of it.
 *
 * Each definition will also now end with a [FootnoteBackReference] for every reference to it.
 *
 * Definitions that nothing references, or that repeat an earlier label, are removed, with a warning for each.
 *
 * [Accept][Node.accept] this on the root [Document], since it does work both before and after visiting the rest of the
 * tree.
 *
 * @param definitions Every footnote definition in the document, e.g. as collected by [FootnoteDefinitionVisitor].
 * @param documentMetadata The metadata of the document, used to locate warnings.
 */
internal class FootnoteReferenceResolverVisitor(
    private val definitions: List<FootnoteDefinition>,
    private val documentMetadata: NodeCache.Metadata.Entry,
    private val reporter: MarkdownReporter,
) : AbstractVisitor() {
    // Same lookup rules (case-insensitive, first definition wins) that commonmark used to create the references
    private val definitionsByLabel = DefinitionMap(FootnoteDefinition::class.java).apply {
        definitions.forEach { putIfAbsent(it.label, it) }
    }

    /** The definitions referenced so far, in number order. */
    private val referenced = mutableListOf<FootnoteDefinition>()
    /** Each referenced definition's footnote number, shown in the superscripts that link to it. */
    private val footnoteNumbers = mutableMapOf<FootnoteDefinition, Int>()
    /** How many references to each definition have been seen so far. */
    private val referenceCounts = mutableMapOf<FootnoteDefinition, Int>()

    override fun visit(document: Document) {
        // Some blocks (e.g. Kobweb calls) hold a nested document of their own, but footnotes are rearranged for the
        // whole page, so only the top-level document gets the footnote section
        if (document.parent != null) {
            visitChildren(document)
            return
        }

        // An author can write footnote definitions anywhere in a document, at the top, in the middle, or at the bottom.
        // On the final page, though, they all go at the bottom (they are footnotes, after all!).
        //
        // To number footnotes the way a reader expects, from top to bottom, we unlink the definitions first and visit
        // the rest of the page. Then we visit the referenced definitions in number order and relink them into a
        // footnote section at the end of the document. Unreferenced definitions are never relinked, which removes them.
        //
        // For example, before:
        //
        // ```markdown
        // First paragraph[^one].
        //
        // [^one]: A note that cites[^three].
        //
        // Second paragraph[^two].
        //
        // [^two]: Two.
        // [^three]: Three.
        // ```
        //
        // And what the reader sees after:
        //
        // ```
        // First paragraph¹.
        //
        // Second paragraph².
        //
        // 1. A note that cites³.
        // 2. Two.
        // 3. Three.
        // ```
        //
        // Visiting the tree as written would reach `[^three]` before `[^two]` and number them the other way around.
        definitions.forEach(Node::unlink)
        visitChildren(document)

        // Visiting a definition can number more definitions, extending the list as the loop goes
        var index = 0
        while (index < referenced.size) {
            visitChildren(referenced[index])
            index++
        }

        definitions.forEach { definition ->
            val message = when {
                definitionsByLabel.get(definition.label) !== definition ->
                    "Footnote `[^${definition.label}]` is defined more than once, so only the first definition is used."
                definition !in footnoteNumbers ->
                    "Footnote `[^${definition.label}]` is left out because no text on the page references it."
                else -> return@forEach
            }
            reporter.warn(documentMetadata.locationOf(definition), message)
        }

        if (referenced.isEmpty()) return
        referenced.forEach { definition ->
            definition.appendBackReferences(footnoteNumbers.getValue(definition), referenceCounts.getValue(definition))
        }
        document.appendChild(
            FootnoteSection().apply {
                appendChild(OrderedList().apply { referenced.forEach(::appendChild) })
            }
        )
    }

    override fun visit(customNode: CustomNode) {
        if (customNode !is FootnoteReference) {
            visitChildren(customNode)
            return
        }

        val definition = definitionsByLabel.get(customNode.label) ?: return
        val number = footnoteNumbers.getOrPut(definition) {
            referenced.add(definition)
            referenced.size
        }
        val occurrence = referenceCounts.merge(definition, 1, Int::plus)!!
        customNode.insertBefore(ResolvedFootnoteReference(definition.label, number, occurrence))
        customNode.unlink()
    }

    // Back references go at the end of the definition's last paragraph, so they sit on the same line as its text. A
    // definition that ends some other way, e.g. with a list, gets a new paragraph for them.
    private fun FootnoteDefinition.appendBackReferences(number: Int, referenceCount: Int) {
        val paragraph = lastChild as? Paragraph ?: Paragraph().also(::appendChild)
        for (occurrence in 1..referenceCount) {
            if (paragraph.firstChild != null) paragraph.appendChild(Text(" "))
            paragraph.appendChild(FootnoteBackReference(label, number, occurrence))
        }
    }
}
