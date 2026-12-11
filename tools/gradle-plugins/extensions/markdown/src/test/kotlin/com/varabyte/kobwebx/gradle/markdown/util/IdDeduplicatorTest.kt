@file:Suppress("FunctionName")

package com.varabyte.kobwebx.gradle.markdown.util

import com.varabyte.truthish.*
import com.varabyte.truthish.assertions.*
import org.junit.Test

class IdDeduplicatorTest {
    @Test
    fun `returns a new id unchanged`() {
        val deduplicator = IdDeduplicator(produceSuffix = { "-$it" })

        assertThat(deduplicator.deduplicate("intro")).isEqualTo("intro")
    }

    @Test
    fun `suffixes repeated ids starting from 2`() {
        val deduplicator = IdDeduplicator(produceSuffix = { "-$it" })

        val ids = listOf("intro", "intro", "intro").map(deduplicator::deduplicate)

        assertThat(ids).containsExactly("intro", "intro-2", "intro-3").inOrder()
    }

    @Test
    fun `skips a suffixed id that was already handed out`() {
        val deduplicator = IdDeduplicator(produceSuffix = { "-$it" })

        val ids = listOf("intro-2", "intro", "intro").map(deduplicator::deduplicate)

        assertThat(ids).containsExactly("intro-2", "intro", "intro-3").inOrder()
    }

    @Test
    fun `suffixes an id that looks like a suffixed form of another`() {
        val deduplicator = IdDeduplicator(produceSuffix = { "-$it" })

        val ids = listOf("intro", "intro", "intro-2").map(deduplicator::deduplicate)

        assertThat(ids).containsExactly("intro", "intro-2", "intro-2-2").inOrder()
    }

    @Test
    fun `uses the custom suffix`() {
        val deduplicator = IdDeduplicator(produceSuffix = { "_$it" })

        val ids = listOf("intro", "intro", "intro").map(deduplicator::deduplicate)

        assertThat(ids).containsExactly("intro", "intro_2", "intro_3").inOrder()
    }
}
