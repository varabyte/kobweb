package com.example.sitelib.pages

import androidx.compose.runtime.Composable
import com.example.sitelib.components.widgets.Greeting
import com.varabyte.kobweb.core.Page

@Page
@Composable
fun LibraryPage() {
    Greeting("library")
}
