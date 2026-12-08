package com.varabyte.kobweb.gradle.core.bundler

import org.gradle.api.Project
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider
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
    val scriptType: ScriptType,
    val task: TaskProvider<*>,
)

/**
 * How a browser loads a script, i.e. the `type` of its `<script>` tag.
 *
 * See also: https://developer.mozilla.org/en-US/docs/Web/HTML/Reference/Elements/script/type
 */
enum class ScriptType {
    /** A plain script, loaded with no `type` attribute. */
    CLASSIC,

    /** An ES module, loaded with `type="module"`. */
    MODULE,
}

/**
 * What Kobweb asks of a bundler when resolving it.
 *
 * @property project The project whose JS is being bundled.
 * @property outputFile Where the bundler's task should write the bundled script. The user may see an error if the
 *   bundler ignores this path.
 */
class KobwebBundlerContext(
    val project: Project,
    val outputFile: Provider<RegularFile>,
)

/**
 * A recipe for creating a [KobwebBundler] for a project.
 *
 * Implementations should be stateless, so they can be shared globally.
 */
fun interface KobwebBundlerResolver {
    fun resolve(context: KobwebBundlerContext): KobwebBundler
}

/** A bundler that can produce both development and production output, e.g. [WebpackBundlers]. */
interface KobwebBundlers {
    val dev: KobwebBundlerResolver
    val prod: KobwebBundlerResolver
}
