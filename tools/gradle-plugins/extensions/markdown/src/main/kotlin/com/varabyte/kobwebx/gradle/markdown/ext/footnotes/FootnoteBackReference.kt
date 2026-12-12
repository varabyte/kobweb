package com.varabyte.kobwebx.gradle.markdown.ext.footnotes

import org.commonmark.node.CustomNode

/**
 * A link at the end of a footnote's definition, back to one of the references to it.
 *
 * A definition gets one of these per reference.
 *
 * @property label The label of the definition, as in [ResolvedFootnoteReference.label].
 * @property number The footnote's number, as in [ResolvedFootnoteReference.number].
 * @property occurrence Which reference this links back to, starting at 1, as in [ResolvedFootnoteReference.occurrence].
 */
class FootnoteBackReference(val label: String, val number: Int, val occurrence: Int) : CustomNode()
