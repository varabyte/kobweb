package com.varabyte.kobwebx.gradle.markdown.ext.footnotes

import org.commonmark.node.CustomNode

/**
 * A footnote reference that has been matched to its definition.
 *
 * @property number The number shown to the reader, based on the order footnotes are first referenced in the page.
 * @property id The HTML ID of this reference, which the definition's back link points to.
 * @property definitionId The HTML ID of the definition this reference links to.
 */
class NumberedFootnoteReference(
    val number: Int,
    val id: String,
    val definitionId: String,
) : CustomNode()
