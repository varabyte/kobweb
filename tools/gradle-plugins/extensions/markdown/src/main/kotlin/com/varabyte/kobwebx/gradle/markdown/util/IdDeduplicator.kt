package com.varabyte.kobwebx.gradle.markdown.util

/**
 * Keeps every ID it hands out unique by adding a suffix to repeats.
 *
 * @param produceSuffix Creates the suffix for the nth occurrence of an ID, starting at 2. For example, `{ "-$it" }`
 *   turns repeats of `intro` into `intro-2`, `intro-3`, and so on.
 */
internal class IdDeduplicator(private val produceSuffix: (Int) -> String) {
    private val ids = mutableSetOf<String>()

    /** Returns [id], or the first suffixed variant of it that hasn't been handed out yet. */
    fun deduplicate(id: String): String {
        var uniqueId = id
        var occurrence = 2
        while (!ids.add(uniqueId)) {
            uniqueId = id + produceSuffix(occurrence)
            occurrence++
        }
        return uniqueId
    }
}
