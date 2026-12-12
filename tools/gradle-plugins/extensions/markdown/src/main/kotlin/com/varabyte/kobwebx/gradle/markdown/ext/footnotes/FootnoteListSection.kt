package com.varabyte.kobwebx.gradle.markdown.ext.footnotes

import org.commonmark.node.CustomBlock

/** The block at the end of a page that owns every [ReferencedFootnoteDefinition], in reading order. */
class FootnoteListSection : CustomBlock()
