package com.varabyte.kobweb.silk.theme.colors

import androidx.compose.runtime.*
import com.varabyte.kobweb.compose.dom.ElementRefScope
import com.varabyte.kobweb.compose.foundation.layout.Box
import com.varabyte.kobweb.compose.foundation.layout.BoxScope
import com.varabyte.kobweb.compose.ui.Alignment
import com.varabyte.kobweb.compose.ui.Modifier
import com.varabyte.kobweb.compose.ui.modifiers.*
import org.w3c.dom.HTMLElement

/**
 * A transparent [Box] that renders its content in [colorMode], without painting a background of its own.
 *
 * Use this as a way to define areas where you want to set an explicit color mode. In cases where you actually want the
 * area to also render a background, use a `Surface` instead.
 *
 * Content can change this area's color mode through [ColorMode.currentState]. Passing in a different [colorMode] resets
 * it.
 *
 * Color-related styles in [modifier] aren't guaranteed to use [colorMode], so apply those to the content instead.
 */
@Composable
fun ColorModeBox(
    colorMode: ColorMode,
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.TopStart,
    ref: ElementRefScope<HTMLElement>? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    val colorModeState = remember(colorMode) { mutableStateOf(colorMode) }
    Box(modifier.classNames(colorModeState.value.cssClass), contentAlignment, ref) {
        val boxScope = this
        CompositionLocalProvider(colorModeState.provide()) {
            boxScope.content()
        }
    }
}
