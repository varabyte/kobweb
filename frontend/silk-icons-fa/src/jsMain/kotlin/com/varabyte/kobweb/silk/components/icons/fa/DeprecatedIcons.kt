@file:Suppress("unused")

package com.varabyte.kobweb.silk.components.icons.fa

import androidx.compose.runtime.*
import com.varabyte.kobweb.compose.ui.Modifier

// Font Awesome 7 folded these icons into aliases of existing ones, so they no longer get generated bindings. The old
// icons were solid-only, so replacements that support other styles pass SOLID to keep the same look.

@Deprecated("Use FaHandshake instead.", ReplaceWith("FaHandshake(modifier = modifier, style = FaIconStyle.SOLID, size = size)"))
@Composable
fun FaHandshakeSimple(modifier: Modifier = Modifier, size: FaIconSize? = null) =
    FaHandshake(modifier = modifier, style = FaIconStyle.SOLID, size = size)

@Deprecated("Use FaHandshakeSlash instead.", ReplaceWith("FaHandshakeSlash(modifier = modifier, size = size)"))
@Composable
fun FaHandshakeSimpleSlash(modifier: Modifier = Modifier, size: FaIconSize? = null) =
    FaHandshakeSlash(modifier = modifier, size = size)

@Deprecated("Use FaHeadphones instead.", ReplaceWith("FaHeadphones(modifier = modifier, style = FaIconStyle.SOLID, size = size)"))
@Composable
fun FaHeadphonesSimple(modifier: Modifier = Modifier, size: FaIconSize? = null) =
    FaHeadphones(modifier = modifier, style = FaIconStyle.SOLID, size = size)

@Deprecated("Use FaUser instead.", ReplaceWith("FaUser(modifier = modifier, style = FaIconStyle.SOLID, size = size)"))
@Composable
fun FaUserLarge(modifier: Modifier = Modifier, size: FaIconSize? = null) =
    FaUser(modifier = modifier, style = FaIconStyle.SOLID, size = size)

@Deprecated("Use FaUserSlash instead.", ReplaceWith("FaUserSlash(modifier = modifier, size = size)"))
@Composable
fun FaUserLargeSlash(modifier: Modifier = Modifier, size: FaIconSize? = null) =
    FaUserSlash(modifier = modifier, size = size)
