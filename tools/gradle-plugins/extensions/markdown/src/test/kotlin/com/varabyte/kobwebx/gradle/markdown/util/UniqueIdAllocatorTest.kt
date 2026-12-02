package com.varabyte.kobwebx.gradle.markdown.util

import com.varabyte.truthish.assertThat
import com.varabyte.truthish.assertions.containsExactly
import com.varabyte.truthish.assertions.isEqualTo
import org.junit.Test

class UniqueIdAllocatorTest {
    private val allocator = UniqueIdAllocator()

    @Test
    fun `returns the id unchanged the first time`() {
        assertThat(allocator.allocate("intro")).isEqualTo("intro")
    }

    @Test
    fun `numbers repeated ids from 2`() {
        val ids = List(3) { allocator.allocate("intro") }

        assertThat(ids).containsExactly("intro", "intro-2", "intro-3").inOrder()
    }

    @Test
    fun `skips a suffixed id that was already taken`() {
        val ids = listOf("intro-2", "intro", "intro").map(allocator::allocate)

        assertThat(ids).containsExactly("intro-2", "intro", "intro-3").inOrder()
    }

    @Test
    fun `suffixes an id that is a suffixed form of another`() {
        val ids = listOf("intro", "intro", "intro-2").map(allocator::allocate)

        assertThat(ids).containsExactly("intro", "intro-2", "intro-2-2").inOrder()
    }
}
