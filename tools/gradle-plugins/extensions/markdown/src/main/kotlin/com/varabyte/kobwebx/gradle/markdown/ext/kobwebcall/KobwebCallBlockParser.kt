package com.varabyte.kobwebx.gradle.markdown.ext.kobwebcall

import org.commonmark.node.Block
import org.commonmark.node.Node
import org.commonmark.parser.block.AbstractBlockParser
import org.commonmark.parser.block.AbstractBlockParserFactory
import org.commonmark.parser.block.BlockContinue
import org.commonmark.parser.block.BlockStart
import org.commonmark.parser.block.MatchedBlockParser
import org.commonmark.parser.block.ParserState

/**
 * A parser for the {{{ MethodCall }}} block pattern.
 *
 * The Markdown inside a multi-line call is parsed as part of the page, which is a standard pattern for other block
 * types in the commonmark library (e.g. block quotes and list items). This way, references inside the call
 * (e.g. footnotes or reference links) can use definitions outside of it, and vice versa.
 *
 * @see KobwebCall
 */
class KobwebCallBlockParser private constructor(
    private val closingDelimiters: String,
    private val method: String,
    // If true, looks like {{{ MethodCall }}}, otherwise {{{ MethodCall\n...\n}}}
    private val isSingleLine: Boolean,
) : AbstractBlockParser() {
    private val block = KobwebCallBlock()

    // How far the first line of content is indented. Up to that much indentation is removed from every line.
    private var contentIndent: Int? = null

    override fun getBlock(): Block = block

    override fun isContainer() = !isSingleLine

    override fun canContain(childBlock: Block) = !isSingleLine

    override fun tryContinue(state: ParserState): BlockContinue? {
        if (isSingleLine) return BlockContinue.none()
        if (state.isBlank) return BlockContinue.atIndex(state.nextNonSpaceIndex)

        val content = state.line.content.subSequence(state.nextNonSpaceIndex, state.line.content.length)
        if (content.startsWith(closingDelimiters) && !state.isInsideNestedCall()) return BlockContinue.finished()

        val contentIndent = contentIndent ?: state.indent.also { contentIndent = it }
        return BlockContinue.atColumn(state.column + minOf(state.indent, contentIndent))
    }

    // Closing delimiters belong to the innermost multi-line call, which may be nested inside this one
    private fun ParserState.isInsideNestedCall(): Boolean {
        val activeBlockParser = activeBlockParser
        // A single-line call is still open at this point, but it ends before this line anyway
        val innermostBlock = if (activeBlockParser is KobwebCallBlockParser && activeBlockParser.isSingleLine) {
            activeBlockParser.block.parent
        } else {
            activeBlockParser.block
        }
        return generateSequence<Node>(innermostBlock) { it.parent }
            .takeWhile { it !== block }
            .any { it is KobwebCallBlock }
    }

    override fun closeBlock() {
        if (method.isBlank()) return
        block.prependChild(KobwebCall(method, appendBrace = block.firstChild != null))
    }

    class Factory(delimiters: Pair<Char, Char>) : AbstractBlockParserFactory() {
        private val BLOCK_DELIMITER_LEN = 3
        private val OPENING_DELIMITER = delimiters.first.toString().repeat(BLOCK_DELIMITER_LEN)
        private val CLOSING_DELIMITER = delimiters.second.toString().repeat(BLOCK_DELIMITER_LEN)

        override fun tryStart(state: ParserState, matchedBlockParser: MatchedBlockParser): BlockStart? {
            val line = state.line.content
            val start = state.nextNonSpaceIndex
            if (!line.subSequence(start, line.length).startsWith(OPENING_DELIMITER)) return BlockStart.none()

            val method = line.subSequence(start + BLOCK_DELIMITER_LEN, line.length).trim()
            val isSingleLine = method.endsWith(CLOSING_DELIMITER)
            val parser = KobwebCallBlockParser(
                CLOSING_DELIMITER,
                method.removeSuffix(CLOSING_DELIMITER).trim().toString(),
                isSingleLine = isSingleLine,
            )
            // The whole line belongs to the call, so the parser shouldn't look for any Markdown in the rest of it
            return BlockStart.of(parser).atIndex(line.length)
        }
    }
}
