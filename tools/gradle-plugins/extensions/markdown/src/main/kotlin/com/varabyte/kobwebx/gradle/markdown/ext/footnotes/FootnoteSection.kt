package com.varabyte.kobwebx.gradle.markdown.ext.footnotes

import org.commonmark.node.CustomBlock

/**
 * The block at the end of a page that lists every referenced footnote.
 *
 * Its only child is an ordered list whose items are the footnote definitions, in the order readers first see them
 * referenced.
 */
class FootnoteSection : CustomBlock()
