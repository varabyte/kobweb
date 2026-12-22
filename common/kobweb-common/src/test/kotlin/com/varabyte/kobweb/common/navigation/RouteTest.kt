package com.varabyte.kobweb.common.navigation

import com.varabyte.truthish.*
import com.varabyte.truthish.assertions.*
import org.junit.Test

class RouteTest {
    @Test
    fun isDynamic() {
        assertThat(Route("/a/{b}/c").isDynamic).isTrue()
        assertThat(Route("/a/b/{c}").isDynamic).isTrue()
        assertThat(Route("a/{}").isDynamic).isTrue()

        assertThat(Route("/a/b/c").isDynamic).isFalse()
        assertThat(Route("/a/b/").isDynamic).isFalse()
        assertThat(Route("/").isDynamic).isFalse()
    }

    @Test
    fun hasTrailingSlash() {
        assertThat(Route("/a/b/").hasTrailingSlash).isTrue()
        assertThat(Route("/").hasTrailingSlash).isTrue()

        assertThat(Route("/a/b").hasTrailingSlash).isFalse()
        assertThat(Route("").hasTrailingSlash).isFalse()
    }
}
