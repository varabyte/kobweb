package com.example.sitelib.components.widgets

import androidx.compose.runtime.Composable
import org.jetbrains.compose.web.dom.P
import org.jetbrains.compose.web.dom.Text

@Composable
fun Greeting(name: String) {
    P { Text("Hello, $name!") }
}
