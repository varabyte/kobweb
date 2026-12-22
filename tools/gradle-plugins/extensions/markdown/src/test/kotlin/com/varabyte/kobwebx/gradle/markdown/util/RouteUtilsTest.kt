@file:Suppress("FunctionName")

package com.varabyte.kobwebx.gradle.markdown.util

import com.varabyte.kobweb.common.navigation.Route
import com.varabyte.kobwebx.frontmatter.FrontMatterElement
import com.varabyte.truthish.*
import com.varabyte.truthish.assertions.*
import org.junit.Test
import java.io.File

class RouteUtilsTest {
    @Test
    fun `slug is the file name in kebab case`() {
        assertThat(RouteUtils.getSlug(File("blog/BlogPost.md"))).isEqualTo("blog-post")
    }

    @Test
    fun `index file has an empty slug`() {
        assertThat(RouteUtils.getSlug(File("blog/Index.md"))).isEqualTo("")
    }

    @Test
    fun `route is the folder plus the slug`() {
        assertThat(RouteUtils.getRoute(File("blog/BlogPost.md"), FrontMatterElement.EmptyMap)).isEqualTo(Route("/blog/blog-post"))
        assertThat(RouteUtils.getRoute(File("About.md"), FrontMatterElement.EmptyMap)).isEqualTo(Route("/about"))
    }

    @Test
    fun `index route ends with a slash`() {
        assertThat(RouteUtils.getRoute(File("blog/index.md"), FrontMatterElement.EmptyMap)).isEqualTo(Route("/blog/"))
        assertThat(RouteUtils.getRoute(File("index.md"), FrontMatterElement.EmptyMap)).isEqualTo(Route("/"))
    }

    @Test
    fun `relative route override replaces the slug`() {
        val frontMatter = FrontMatterElement.ValueMap(mapOf("routeOverride" to FrontMatterElement.Scalar("first-post")))

        assertThat(RouteUtils.getRoute(File("blog/BlogPost.md"), frontMatter)).isEqualTo(Route("/blog/first-post"))
    }

    @Test
    fun `absolute route override replaces the whole route`() {
        val frontMatter = FrontMatterElement.ValueMap(mapOf("routeOverride" to FrontMatterElement.Scalar("/articles/first-post")))

        assertThat(RouteUtils.getRoute(File("blog/BlogPost.md"), frontMatter)).isEqualTo(Route("/articles/first-post"))
    }

    @Test
    fun `route override ending in a slash keeps the slug`() {
        val frontMatter = FrontMatterElement.ValueMap(mapOf("routeOverride" to FrontMatterElement.Scalar("posts/")))

        assertThat(RouteUtils.getRoute(File("blog/BlogPost.md"), frontMatter)).isEqualTo(Route("/blog/posts/blog-post"))
    }

    @Test
    fun `absolute route override ending in index becomes a folder route`() {
        val frontMatter = FrontMatterElement.ValueMap(mapOf("routeOverride" to FrontMatterElement.Scalar("/articles/index")))

        assertThat(RouteUtils.getRoute(File("blog/BlogPost.md"), frontMatter)).isEqualTo(Route("/articles/"))
    }

    @Test
    fun `route overrides work on index files`() {
        fun getIndexRoute(routeOverride: String) = RouteUtils.getRoute(
            File("blog/Index.md"),
            FrontMatterElement.ValueMap(mapOf("routeOverride" to FrontMatterElement.Scalar(routeOverride))),
        )

        assertThat(getIndexRoute("")).isEqualTo(Route("/blog/"))
        assertThat(getIndexRoute("first-post")).isEqualTo(Route("/blog/first-post"))
        assertThat(getIndexRoute("index")).isEqualTo(Route("/blog/"))
        assertThat(getIndexRoute("posts/")).isEqualTo(Route("/blog/posts/"))
        assertThat(getIndexRoute("posts/first-post")).isEqualTo(Route("/blog/posts/first-post"))
        assertThat(getIndexRoute("posts/index")).isEqualTo(Route("/blog/posts/"))
        assertThat(getIndexRoute("/articles/")).isEqualTo(Route("/articles/"))
        assertThat(getIndexRoute("/articles/first-post")).isEqualTo(Route("/articles/first-post"))
        assertThat(getIndexRoute("/articles/index")).isEqualTo(Route("/articles/"))
    }

    @Test
    fun `route override ending in index becomes a folder route`() {
        val frontMatter = FrontMatterElement.ValueMap(mapOf("routeOverride" to FrontMatterElement.Scalar("posts/index")))

        assertThat(RouteUtils.getRoute(File("blog/BlogPost.md"), frontMatter)).isEqualTo(Route("/blog/posts/"))
    }

    @Test
    fun `route override that is just index becomes the file's folder route`() {
        val frontMatter = FrontMatterElement.ValueMap(mapOf("routeOverride" to FrontMatterElement.Scalar("index")))

        assertThat(RouteUtils.getRoute(File("blog/BlogPost.md"), frontMatter)).isEqualTo(Route("/blog/"))
    }

    @Test
    fun `blank route override is ignored`() {
        val frontMatter = FrontMatterElement.ValueMap(mapOf("routeOverride" to FrontMatterElement.Scalar("")))

        assertThat(RouteUtils.getRoute(File("blog/BlogPost.md"), frontMatter)).isEqualTo(Route("/blog/blog-post"))
    }

    @Test
    fun `unnamed dynamic route override is named after the slug`() {
        val frontMatter = FrontMatterElement.ValueMap(mapOf("routeOverride" to FrontMatterElement.Scalar("{}")))

        assertThat(RouteUtils.getRoute(File("blog/BlogPost.md"), frontMatter)).isEqualTo(Route("/blog/{blog-post}"))
    }
}
