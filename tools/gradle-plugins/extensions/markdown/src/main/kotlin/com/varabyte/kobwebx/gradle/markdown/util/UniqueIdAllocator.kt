package com.varabyte.kobwebx.gradle.markdown.util

private const val FIRST_DUPLICATE_SUFFIX = 2

/**
 * Hands out HTML IDs that are unique across a page.
 *
 * An ID that was already handed out gets the first free `-2`, `-3`, ... suffix.
 */
internal class UniqueIdAllocator {
    private val allocatedIds = mutableSetOf<String>()
    private val nextSuffixByBaseId = mutableMapOf<String, Int>()

    fun allocate(baseId: String): String {
        if (allocatedIds.add(baseId)) return baseId

        val firstSuffixToTry = nextSuffixByBaseId.getOrDefault(baseId, FIRST_DUPLICATE_SUFFIX)
        val (suffix, id) = generateSequence(firstSuffixToTry) { it + 1 }
            .map { suffix -> suffix to "$baseId-$suffix" }
            .first { (_, candidate) -> candidate !in allocatedIds }
        allocatedIds.add(id)
        nextSuffixByBaseId[baseId] = suffix + 1
        return id
    }
}
