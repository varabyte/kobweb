package com.varabyte.kobweb.gradle.application.util

import com.varabyte.kobweb.gradle.core.bundler.ScriptType

/** The `type` that a `<script>` tag loading this kind of script must have, or null if any (or none) is fine. */
internal val ScriptType.htmlAttribute: String?
    get() = when (this) {
        ScriptType.CLASSIC -> null
        ScriptType.MODULE -> "module"
    }
