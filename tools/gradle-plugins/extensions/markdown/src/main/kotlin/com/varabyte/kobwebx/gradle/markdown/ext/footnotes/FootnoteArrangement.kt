package com.varabyte.kobwebx.gradle.markdown.ext.footnotes

import com.varabyte.kobwebx.gradle.markdown.children
import org.commonmark.ext.footnotes.FootnoteDefinition
import org.commonmark.ext.footnotes.FootnoteReference
import org.commonmark.node.AbstractVisitor
import org.commonmark.node.CustomBlock
import org.commonmark.node.CustomNode
import org.commonmark.node.DefinitionMap
import org.commonmark.node.Node
import org.commonmark.node.OrderedList
import org.commonmark.node.Paragraph
import org.commonmark.node.Text
import org.commonmark.node.ThematicBreak

private const val FOOTNOTE_DEFINITION_PREFIX = "fn"
private const val FOOTNOTE_REFERENCE_PREFIX = "${FOOTNOTE_DEFINITION_PREFIX}ref"

/**
 * Numbers the footnotes in this document and moves them into a [FootnoteListSection] at its end.
 *
 * Definitions nobody references are removed, and references without a definition go back to being plain text.
 *
 * @param generateId Converts a raw footnote name into the final HTML ID to use for it. Each call must return an ID
 *   that is unique across the page, even for the same name.
 */
internal fun Node.moveFootnotesToPageEnd(generateId: (String) -> String) {
    val definitions = collectDefinitions()
    if (definitions.isEmpty()) return

    val citations = collectCitations(definitions)

    definitions.forEach(Node::unlink)
    if (citations.isEmpty()) return

    val footnoteItems = OrderedList()
    citations.entries.forEachIndexed { index, (definition, references) ->
        footnoteItems.appendChild(
            numberFootnote(
                number = index + 1,
                definition = definition,
                references = references,
                generateId = generateId,
            )
        )
    }
    appendChild(
        FootnoteListSection().apply {
            appendChild(ThematicBreak())
            appendChild(footnoteItems)
        },
    )
}

private fun Node.collectDefinitions(): List<FootnoteDefinition> = buildList {
    accept(
        object : AbstractVisitor() {
            override fun visit(customBlock: CustomBlock) {
                if (customBlock is FootnoteDefinition) {
                    add(customBlock)
                }
                visitChildren(customBlock)
            }
        },
    )
}

/**
 * Maps each definition to its references, in the order a reader discovers them: the page first, then the definitions.
 */
private fun Node.collectCitations(
    definitions: List<FootnoteDefinition>,
): Map<FootnoteDefinition, List<FootnoteReference>> {
    val definitionsByLabel = DefinitionMap(FootnoteDefinition::class.java).apply {
        definitions.forEach { putIfAbsent(it.label, it) }
    }
    val citations = linkedMapOf<FootnoteDefinition, MutableList<FootnoteReference>>()
    val nodesToScan = ArrayDeque<Node>().apply { add(this@collectCitations) }

    while (nodesToScan.isNotEmpty()) {
        nodesToScan.removeFirst().collectOwnReferences().forEach { reference ->
            val definition = definitionsByLabel.get(reference.label)
            if (definition == null) {
                reference.replaceWith(Text("[^${reference.label}]"))
            } else {
                citations
                    .getOrPut(definition) {
                        nodesToScan.add(definition)
                        mutableListOf()
                    }
                    .add(reference)
            }
        }
    }
    return citations
}

private fun numberFootnote(
    number: Int,
    definition: FootnoteDefinition,
    references: List<FootnoteReference>,
    generateId: (String) -> String,
): ReferencedFootnoteDefinition {
    val definitionId = generateId("$FOOTNOTE_DEFINITION_PREFIX:${definition.label}")
    val referenceIds = references.map { reference ->
        val referenceId = generateId("$FOOTNOTE_REFERENCE_PREFIX:${reference.label}")
        reference.replaceWith(
            NumberedFootnoteReference(
                number = number,
                id = referenceId,
                definitionId = definitionId,
            )
        )
        referenceId
    }

    return ReferencedFootnoteDefinition(id = definitionId).apply {
        definition.children().toList().forEach(::appendChild)
        appendBackReferences(referenceIds)
    }
}

private fun ReferencedFootnoteDefinition.appendBackReferences(referenceIds: List<String>) {
    val target = lastChild as? Paragraph ?: this
    referenceIds.forEachIndexed { index, id ->
        target.appendChild(Text(" "))
        target.appendChild(FootnoteBackReference(id, occurrence = index + 1))
    }
}

private fun Node.collectOwnReferences(): List<FootnoteReference> = buildList {
    val visitor = object : AbstractVisitor() {
        override fun visit(customNode: CustomNode) {
            if (customNode is FootnoteReference) add(customNode)
            visitChildren(customNode)
        }

        override fun visit(customBlock: CustomBlock) {
            if (customBlock !is FootnoteDefinition) visitChildren(customBlock)
        }
    }
    children().forEach { child -> child.accept(visitor) }
}

private fun Node.replaceWith(replacement: Node) {
    insertBefore(replacement)
    unlink()
}
