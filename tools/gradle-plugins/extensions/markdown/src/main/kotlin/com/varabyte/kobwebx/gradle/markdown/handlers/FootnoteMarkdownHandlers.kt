package com.varabyte.kobwebx.gradle.markdown.handlers

import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.FootnoteBackReference
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.FootnoteListSection
import com.varabyte.kobwebx.gradle.markdown.ext.footnotes.NumberedFootnoteReference
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Nested

interface FootnoteMarkdownHandlers {
    /** Handler for the link in the text that points at a footnote. */
    @get:Nested
    val footnoteReferenceLink: Property<NodeScope.(NumberedFootnoteReference) -> String>

    /**
     * Handler for the section at the end of the page that holds every footnote.
     *
     * Its children are a divider followed by an ordered list of the footnotes.
     */
    @get:Nested
    val footnoteListSection: Property<NodeScope.(FootnoteListSection) -> String>

    /**
     * Handler for the link at the end of a footnote that returns the reader to the text referencing it.
     *
     * Defaults to a return arrow, followed by the occurrence number when a footnote is referenced more than once.
     * Set it to show any other text or composable, for example:
     *
     * ```
     * footnoteBackReference.set { "org.jetbrains.compose.web.dom.A(\"#${it.referenceId}\") { Text(\"Back\") }" }
     * ```
     */
    @get:Nested
    val footnoteBackReference: Property<NodeScope.(FootnoteBackReference) -> String>
}
