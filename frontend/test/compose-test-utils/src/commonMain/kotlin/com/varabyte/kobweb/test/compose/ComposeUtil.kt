package com.varabyte.kobweb.test.compose

import androidx.compose.runtime.*
import kotlinx.browser.document
import org.jetbrains.compose.web.renderComposable
import org.w3c.dom.HTMLElement

/**
 * Runs [content] once, synchronously, inside a throwaway composition.
 *
 * Useful for calling `@Composable` APIs from a regular test. Initial composition happens before
 * [renderComposable] returns, so exceptions (including failed assertions) propagate to the caller. For tests that
 * need recomposition, use [runComposeTest] instead.
 */
fun callComposable(content: @Composable () -> Unit) {
    val root = document.createElement("div") as HTMLElement
    renderComposable(root) { content() }.dispose()
}
