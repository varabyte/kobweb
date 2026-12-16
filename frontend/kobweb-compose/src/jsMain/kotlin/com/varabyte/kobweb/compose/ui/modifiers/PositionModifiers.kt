package com.varabyte.kobweb.compose.ui.modifiers

import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.compose.ui.Modifier
import com.varabyte.kobweb.compose.ui.styleModifier
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.css.keywords.CSSAutoKeyword

fun Modifier.position(position: Position) = styleModifier {
    position(position)
}

fun Modifier.top(value: CSSLengthOrPercentageNumericValue) = styleModifier {
    top(value.unsafeCast<CSSLengthOrPercentageValue>())
}

fun Modifier.top(value: CSSAutoKeyword) = styleModifier {
    top(value)
}

fun Modifier.top(top: Top) = styleModifier {
    top(top)
}

fun Modifier.bottom(value: CSSLengthOrPercentageNumericValue) = styleModifier {
    bottom(value.unsafeCast<CSSLengthOrPercentageValue>())
}

fun Modifier.bottom(value: CSSAutoKeyword) = styleModifier {
    bottom(value)
}

fun Modifier.bottom(bottom: Bottom) = styleModifier {
    bottom(bottom)
}

fun Modifier.left(value: CSSLengthOrPercentageNumericValue) = styleModifier {
    left(value.unsafeCast<CSSLengthOrPercentageValue>())
}

fun Modifier.left(value: CSSAutoKeyword) = styleModifier {
    left(value)
}

fun Modifier.left(left: Left) = styleModifier {
    left(left)
}

fun Modifier.right(value: CSSLengthOrPercentageNumericValue) = styleModifier {
    right(value.unsafeCast<CSSLengthOrPercentageValue>())
}

fun Modifier.right(value: CSSAutoKeyword) = styleModifier {
    right(value)
}

fun Modifier.right(right: Right) = styleModifier {
    right(right)
}

class InsetScope internal constructor(private val styleScope: StyleScope) {
    fun left(value: CSSLengthOrPercentageNumericValue) = styleScope.left(Left.of(value))
    fun right(value: CSSLengthOrPercentageNumericValue) = styleScope.right(Right.of(value))
    fun top(value: CSSLengthOrPercentageNumericValue) = styleScope.top(Top.of(value))
    fun bottom(value: CSSLengthOrPercentageNumericValue) = styleScope.bottom(Bottom.of(value))
}

fun InsetScope.topBottom(value: CSSLengthOrPercentageNumericValue) {
    top(value)
    bottom(value)
}

fun InsetScope.leftRight(value: CSSLengthOrPercentageNumericValue) {
    left(value)
    right(value)
}

fun Modifier.inset(all: CSSLengthOrPercentageNumericValue): Modifier = styleModifier {
    inset(all)
}

fun Modifier.inset(scope: InsetScope.() -> Unit): Modifier = styleModifier {
    InsetScope(this).scope()
}

fun Modifier.inset(
    topBottom: CSSLengthOrPercentageNumericValue = 0.px,
    leftRight: CSSLengthOrPercentageNumericValue = 0.px,
): Modifier = styleModifier {
    inset(topBottom, leftRight)
}

fun Modifier.inset(
    top: CSSLengthOrPercentageNumericValue = 0.px,
    leftRight: CSSLengthOrPercentageNumericValue = 0.px,
    bottom: CSSLengthOrPercentageNumericValue = 0.px,
): Modifier = styleModifier {
    inset(top, leftRight, bottom)
}

fun Modifier.inset(
    top: CSSLengthOrPercentageNumericValue = 0.px,
    right: CSSLengthOrPercentageNumericValue = 0.px,
    bottom: CSSLengthOrPercentageNumericValue = 0.px,
    left: CSSLengthOrPercentageNumericValue = 0.px,
): Modifier = styleModifier {
    inset(top, right, bottom, left)
}

fun Modifier.float(float: CSSFloat) = styleModifier {
    float(float)
}
