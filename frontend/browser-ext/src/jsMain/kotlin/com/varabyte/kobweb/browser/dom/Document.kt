package com.varabyte.kobweb.browser.dom

import org.w3c.dom.Document

@Suppress("NOTHING_TO_INLINE")
inline fun Document.getSelection(): Selection? = asDynamic().getSelection().unsafeCast<Selection?>()

/**
 * Whether a document is visible to the user.
 *
 * See also: https://developer.mozilla.org/en-US/docs/Web/API/Document/visibilityState
 */
enum class DocumentVisibilityState {
    VISIBLE,
    HIDDEN,
}

/**
 * Whether this document is currently visible to the user.
 *
 * For example, a document becomes hidden when the user switches to another tab or minimizes the window. Listen for the
 * `visibilitychange` event on the document to find out when this changes.
 */
val Document.visibilityState: DocumentVisibilityState
    get() = when (asDynamic().visibilityState.unsafeCast<String>()) {
        "visible" -> DocumentVisibilityState.VISIBLE
        // Older browsers may also report "prerender", which the spec no longer has, for a page the user hasn't seen yet
        else -> DocumentVisibilityState.HIDDEN
    }
