package com.varabyte.kobweb.common.navigation

import com.varabyte.kobweb.common.text.isSurrounded

/**
 * A class which represents a route text value, e.g. "a/b/slug", with relevant utility methods.
 *
 * A route that begins with a "/" is considered absolute or otherwise relative.
 */
@JvmInline
value class Route(private val routeStr: String) {
    val isDynamic get() = routeStr.split("/").any { it.isSurrounded("{", "}") }
    val hasTrailingSlash get() = routeStr.endsWith('/')

    override fun toString() = routeStr
}
