package com.varabyte.kobweb.ksp.common

import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.symbol.FileLocation
import com.google.devtools.ksp.symbol.KSAnnotation
import com.google.devtools.ksp.symbol.KSFile
import com.varabyte.kobweb.ksp.util.toPackageName
import com.varabyte.kobweb.ksp.util.toRoute
import com.varabyte.kobweb.ksp.util.toSlug
import com.varabyte.kobweb.project.common.PackageName
import com.varabyte.kobweb.project.common.RouteOverride

/**
 * Log an error for each problem found in this override (see [RouteOverride.findProblems]).
 *
 * @param annotation The annotation this override came from, e.g. `@Page("...")`, used to describe the problem and
 *   where it is.
 *
 * @return true if any problems were reported, in which case the declaration this override belongs to should be skipped.
 */
fun RouteOverride.reportProblems(annotation: KSAnnotation, logger: KSPLogger): Boolean {
    // KSP doesn't always know where an annotation is (e.g. one on a property), in which case we point at what it's
    // attached to instead, so the message still shows a file and line
    val symbol = annotation.takeIf { it.location is FileLocation } ?: annotation.parent
    val problems = findProblems()
    problems.forEach { problem ->
        logger.error("`@${annotation.shortName.asString()}(\"$this\")` is invalid. $problem", symbol)
    }
    return problems.isNotEmpty()
}

/**
 * Produce the final route for a declaration (e.g. a method annotated with `@Page`) inside this file.
 *
 * For example, a method annotated with `@Page` in a file named `Example.kt`
 * and in the package `pages.a.b.c` will generate a route `/a/b/c/example`.
 *
 * See [RouteOverride.applyTo] for how an override changes this.
 *
 * @param packageRoot The package to the folder that's considered the parent of all files that we're converting. For
 *   example, `mysite.pages` as a route would mean `mysite.pages.user.settings` would correspond to the route
 *   `/user/settings`
 * @param packageMappings A map of package to route mappings. See [PackageName.toRoute] for more information.
 * @param routeOverride If specified, this will influence the final route. Depending on whether it starts with and/or
 *   ends with a slash, it will either replace the entire route or affect parts of it.
 *
 * @return null if this file isn't under [packageRoot], unless the route override starts with a slash, since that sets
 *   the full route explicitly, so the file's package doesn't matter.
 */
fun KSFile.toRoute(
    packageRoot: PackageName,
    packageMappings: Map<PackageName, String>,
    routeOverride: RouteOverride?,
): String? {
    val packageRoute = packageName.toPackageName().toRoute(packageRoot, packageMappings)
        ?: "/".takeIf { routeOverride?.value?.startsWith('/') == true }
        ?: return null
    val defaultRoute = "$packageRoute${toSlug()}"
    return routeOverride?.applyTo(defaultRoute) ?: defaultRoute
}
