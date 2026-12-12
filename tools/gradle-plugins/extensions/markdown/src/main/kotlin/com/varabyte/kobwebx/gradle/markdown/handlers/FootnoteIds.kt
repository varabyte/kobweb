package com.varabyte.kobwebx.gradle.markdown.handlers

import com.varabyte.kobwebx.gradle.markdown.util.IdDeduplicator

/**
 * The HTML IDs of a page's footnotes, so that each end of a footnote link can find the other.
 *
 * For example, in this Markdown, the three references get the IDs `fnref-source`, `fnref-aside`, and
 * `fnref-source-2`, and the two definitions get `fn-source` and `fn-aside`:
 *
 * ```markdown
 * Some claim[^source], a tangent[^aside], and the same claim again[^source].
 *
 * [^source]: Where the claim comes from.
 * [^aside]: More about the tangent.
 * ```
 *
 * A reference and its definition can render in either order, so each ID is created the first time any handler asks for
 * it and reused after that. IDs are deduplicated against every other ID on the page, such as heading IDs.
 */
class FootnoteIds internal constructor(
    private val deduplicator: IdDeduplicator,
    private val idGenerator: (String) -> String,
) {
    private val definitionIds = mutableMapOf<String, String>()
    private val referenceIds = mutableMapOf<Pair<String, Int>, String>()

    /** Returns the ID of the footnote definition with [label]. */
    fun definitionId(label: String): String = definitionIds.getOrPut(label) {
        deduplicator.deduplicate("fn-${idGenerator(label)}")
    }

    /** Returns the ID of the [occurrence]th reference to the footnote with [label]. */
    fun referenceId(label: String, occurrence: Int): String = referenceIds.getOrPut(label to occurrence) {
        val baseId = "fnref-${idGenerator(label)}"
        deduplicator.deduplicate(if (occurrence == 1) baseId else "$baseId-$occurrence")
    }
}
