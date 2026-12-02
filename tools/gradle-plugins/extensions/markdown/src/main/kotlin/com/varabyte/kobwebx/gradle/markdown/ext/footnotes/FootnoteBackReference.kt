package com.varabyte.kobwebx.gradle.markdown.ext.footnotes

import org.commonmark.node.CustomNode

/**
 * A link at the end of a footnote that returns the reader to one of the places referencing it.
 *
 * @property referenceId The HTML ID of the reference to return to.
 * @property occurrence The position of that reference among all references to this footnote, starting at 1.
 */
class FootnoteBackReference(val referenceId: String, val occurrence: Int) : CustomNode()
