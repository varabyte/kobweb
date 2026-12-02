package com.varabyte.kobwebx.gradle.markdown.ext.footnotes

import org.commonmark.node.CustomBlock

/**
 * A footnote definition that is referenced at least once in the page.
 *
 * @property id The HTML ID of this definition, which its references link to.
 */
class ReferencedFootnoteDefinition(val id: String) : CustomBlock()
