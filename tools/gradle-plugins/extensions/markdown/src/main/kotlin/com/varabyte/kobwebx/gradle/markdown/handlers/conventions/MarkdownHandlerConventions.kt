package com.varabyte.kobwebx.gradle.markdown.handlers.conventions

import com.varabyte.kobwebx.gradle.markdown.handlers.MarkdownHandlers

/**
 * A group of related default handlers for [MarkdownHandlers].
 *
 * Each group owns the defaults for one feature, so [MarkdownHandlers] does not have to know how that feature renders.
 */
internal fun interface MarkdownHandlerConventions {
    /** Sets the default value (via `convention`) of every handler this group owns on [handlers]. */
    fun register(handlers: MarkdownHandlers)
}
