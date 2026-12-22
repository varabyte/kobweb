package com.varabyte.kobwebx.gradle.markdown.util

import com.varabyte.kobweb.common.navigation.Route
import com.varabyte.kobweb.project.common.RouteOverride
import com.varabyte.kobweb.project.common.toRouteSegment
import com.varabyte.kobwebx.frontmatter.FrontMatterElement
import java.io.File

internal const val FRONTMATTER_KEY_ROUTE_OVERRIDE = "routeOverride"

// IMPORTANT! For all methods below which take a file, they must be relative to some markdown root folder.
internal object RouteUtils {
    // e.g. "a/b/c/test.md" -> "a/b/c/" and "test.md" -> ""
    // Also, Windows paths are converted to forward slashes
    private fun File.toRoutePrefix(): String {
        return parentFile?.invariantSeparatorsPath?.let { "$it/" } ?: ""
    }

    private val File.nameWithoutExtensionIfNotIndex
        get() = nameWithoutExtension.takeIf {
            !it.equals(
                "index",
                ignoreCase = true
            )
        }

    private fun File.toSlug(): String = this.nameWithoutExtensionIfNotIndex?.toRouteSegment().orEmpty()

    fun getSlug(file: File) = file.toSlug()

    fun getRoute(defaultRoute: String, routeOverride: String?): Route {
        if (routeOverride.isNullOrBlank()) return Route(defaultRoute)

        val defaultRouteWithSlug = if (defaultRoute.endsWith('/')) "${defaultRoute}index" else defaultRoute
        val route = RouteOverride(routeOverride).applyTo(defaultRouteWithSlug)
        // Users write "index" to ask for a folder's own route, but it isn't part of the final URL
        return Route(if (route.endsWith("/index")) route.removeSuffix("index") else route)
    }

    /**
     * Return the final route that will be generated for this Markdown file.
     *
     * This final route may be partially or entirely affected by a route override set in the front matter.
     */
    fun getRoute(file: File, frontMatter: FrontMatterElement): Route {
        return getRoute(
            defaultRoute = "/${file.toRoutePrefix()}${file.toSlug()}",
            routeOverride = frontMatter[FRONTMATTER_KEY_ROUTE_OVERRIDE]?.singleOrNull(),
        )
    }
}
