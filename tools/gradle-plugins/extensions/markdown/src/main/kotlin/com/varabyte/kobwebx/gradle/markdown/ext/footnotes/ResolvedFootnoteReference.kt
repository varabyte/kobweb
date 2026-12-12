package com.varabyte.kobwebx.gradle.markdown.ext.footnotes

import org.commonmark.node.CustomNode

/**
 * A footnote reference that has been matched to its definition.
 *
 * @property label The label of the definition this reference points at. Labels match case-insensitively, so this may
 *   differ in case from what the reference itself was written as.
 * @property number The number shown to the reader, based on the order footnotes are first referenced in the page.
 * @property occurrence Which reference to this footnote this is, starting at 1.
 */
class ResolvedFootnoteReference(val label: String, val number: Int, val occurrence: Int) : CustomNode()
