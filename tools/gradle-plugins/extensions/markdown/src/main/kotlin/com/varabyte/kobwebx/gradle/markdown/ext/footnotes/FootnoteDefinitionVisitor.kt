package com.varabyte.kobwebx.gradle.markdown.ext.footnotes

import org.commonmark.ext.footnotes.FootnoteDefinition
import org.commonmark.node.AbstractVisitor
import org.commonmark.node.CustomBlock

/** Collects every [FootnoteDefinition] in the tree it visits, in document order. */
internal class FootnoteDefinitionVisitor : AbstractVisitor() {
    private val _definitions = mutableListOf<FootnoteDefinition>()
    val definitions: List<FootnoteDefinition> get() = _definitions

    override fun visit(customBlock: CustomBlock) {
        if (customBlock is FootnoteDefinition) _definitions.add(customBlock)
        visitChildren(customBlock)
    }
}
