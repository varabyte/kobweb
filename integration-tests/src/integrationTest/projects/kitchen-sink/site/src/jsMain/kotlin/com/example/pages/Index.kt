package com.example.pages

import androidx.compose.runtime.*
import com.example.sitelib.components.widgets.Greeting
import com.example.worker.UppercaseWorker
import com.varabyte.kobweb.core.Page
import com.varabyte.kobweb.worker.rememberWorker

@Page
@Composable
fun HomePage() {
    var name by remember { mutableStateOf("world") }
    val worker = rememberWorker { UppercaseWorker { name = it } }
    LaunchedEffect(Unit) { worker.postInput(name) }

    Greeting(name)
}
