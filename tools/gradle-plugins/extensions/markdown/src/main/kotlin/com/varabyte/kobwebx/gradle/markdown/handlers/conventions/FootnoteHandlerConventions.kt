package com.varabyte.kobwebx.gradle.markdown.handlers.conventions

import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.FootnoteBackReference
import com.varabyte.kobwebx.gradle.markdown.handlers.JB_DOM
import com.varabyte.kobwebx.gradle.markdown.handlers.MarkdownHandlers
import com.varabyte.kobwebx.gradle.markdown.handlers.SILK

/**
 * The footnote back link symbol as UTF-8. The `uFE0E` tells the browser to render it as a
 * text presentation and not as an emoji
 */
internal const val FOOTNOTE_BACK_LINK_SYMBOL = "↩\\uFE0E"

private const val BACK_REFERENCE_CLASS = "footnote-backref"
private const val BACK_REFERENCE_LABEL = "Back to content"

internal object FootnoteHandlerConventions : MarkdownHandlerConventions {
    override fun register(handlers: MarkdownHandlers): Unit = with(handlers) {
        footnoteReferenceLink.convention { reference ->
            val link = footnoteLink(
                destination = "#${reference.definitionId.escapeSingleQuotedText()}",
                content = textCall("[${reference.number}]"),
            )
            supCall(content = link, id = reference.id.escapeSingleQuotedText())
        }
        footnoteListSection.convention {
            "$JB_DOM.Section(attrs = { classes(\"footnotes\"); attr(\"data-footnotes\", \"\") })"
        }
        footnoteBackReference.convention { backReference ->
            val destination = "#${backReference.referenceId.escapeSingleQuotedText()}"
            if (useSilk.get()) {
                "$SILK.navigation.Link(\"$destination\") { ${backReferenceContent(backReference)} }"
            } else {
                "$JB_DOM.A(\"$destination\", attrs = { classes(\"$BACK_REFERENCE_CLASS\"); " +
                    "attr(\"aria-label\", \"$BACK_REFERENCE_LABEL\") }) { ${backReferenceContent(backReference)} }"
            }
        }
    }

    private fun backReferenceContent(backReference: FootnoteBackReference): String {
        val symbol = textCall(FOOTNOTE_BACK_LINK_SYMBOL)
        if (backReference.occurrence <= 1) return symbol
        return "$symbol; ${supCall(textCall(backReference.occurrence.toString()))}"
    }

    private fun MarkdownHandlers.footnoteLink(destination: String, content: String): String {
        val linkCall = if (useSilk.get()) "$SILK.navigation.Link" else "$JB_DOM.A"
        return "$linkCall(\"$destination\") { $content }"
    }

    private fun textCall(text: String) = "$JB_DOM.Text(\"$text\")"
    private fun supCall(content: String, id: String? = null) =
        "$JB_DOM.Sup${
            if (id != null) "(attrs = { id(\"$id\") })" else ""
        } { $content }"
}