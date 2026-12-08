package com.varabyte.kobweb.gradle.core.bundler

import org.gradle.api.Project
import org.gradle.api.tasks.TaskProvider

/**
 * A bundler resolved for a specific project: the task that produces a bundled JS file.
 *
 * A bundler is software that combines the JS that the Kotlin compiler emits with the npm dependencies it imports into
 * a single script that a browser can load. Bundlers differ in build speed and output size, e.g. webpack, esbuild,
 * vite, and many more.
 *
 * @property name A human-readable name for the bundler, used in error messages, e.g. "webpack".
 */
class KobwebBundler(
    val name: String,
    val task: TaskProvider<*>,
)

/**
 * A recipe for creating a [KobwebBundler] for a project.
 *
 * Implementations should be stateless, so they can be shared globally (e.g. [WebpackBundlers.dev]) and resolved
 * lazily, once Kobweb needs the bundler's tasks.
 */
fun interface KobwebBundlerResolver {
    fun resolve(project: Project): KobwebBundler
}

/** A bundler that can produce both development and production output, e.g. [WebpackBundlers]. */
interface KobwebBundlers {
    val dev: KobwebBundlerResolver
    val prod: KobwebBundlerResolver
}
