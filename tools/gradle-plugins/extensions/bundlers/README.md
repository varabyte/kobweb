A bundler combines the JS that the Kotlin compiler emits with the npm packages it imports into a single script that a
browser can load. Bundlers differ mainly in build speed and output size.

By default, Kobweb uses webpack, which the Kotlin Gradle Plugin sets up for every Kotlin/JS project. But we provide
additional bundlers so that users can swap other choices in and out with ease.

## Usage

Apply a bundler plugin after the Kobweb application or worker plugin. It becomes the project's default bundler.

```kotlin
plugins {
    // ...
    id("com.varabyte.kobweb.application")
    id("com.varabyte.kobwebx.bundlers.esbuild")
}
```

An application can also pick a bundler per mode, for example to rebuild quickly during development but still use webpack
for production.

```kotlin
kobweb {
    app {
        bundlers {
            dev = EsbuildBundlers.dev
            prod = WebpackBundlers.prod
        }
    }
}
```

## What Kobweb expects from a bundler

- A single, self-contained script, written to the path Kobweb chooses (see `KobwebBundlerContext.outputFile`).
  - Kobweb generates the site's `index.html` itself, so the bundler must not split code into chunks or emit its own
    HTML.
- A script type, either a classic script or an ES module, which decides the `type` of the site's `<script>` tag.
- A source map next to the script (`<script>.map`), which exports need when the user includes source maps.
- Separate development and production bundles.
  - Apps use both bundles. Workers only use the production one, since their script ships in a jar and can't reason
    about the environment that will consume it.

## Adding a bundler

A bundler is a `KobwebBundlers` object with one `KobwebBundlerResolver` per mode. A resolver registers a Gradle task that
writes the script and returns it as a `KobwebBundler`. Its plugin should extend `KobwebBundlerPlugin`, as we've
identified common setup requirements across all bundlers so far.

Most JS bundlers run on Node.js, which the Kotlin Gradle Plugin already downloads, along with any npm packages. For
those, the `node` module handles installing the bundler, running it, and tracking its inputs, so a new bundler only
needs a script that calls its JS API.

For example, the Rolldown plugin is roughly this:
```kotlin
class KobwebRolldownPlugin : NodeBundlerPlugin(RolldownBlock::class.java, RolldownBundlers)

abstract class RolldownBlock : NodeBundlerBlock(defaultVersion = "1.5.0")

val BundlerSettingsBlock.rolldown: RolldownBlock
    get() = extensions.getByType<RolldownBlock>()

object RolldownBundlers : NodeBundlers<RolldownBundleTask>("rolldown", RolldownBundleTask::class.java)

@CacheableTask
abstract class RolldownBundleTask @Inject constructor(
    execOperations: ExecOperations,
    fileSystemOperations: FileSystemOperations,
) : NodeBundleTask(execOperations, fileSystemOperations) {
    // `kobwebContext` holds the `entryFile` to bundle, the `outputFile` to write, and the `mode`
    override val script = """
        import { build } from "rolldown";
        await build({
            input: kobwebContext.entryFile,
            output: { file: kobwebContext.outputFile, format: "es", sourcemap: true, codeSplitting: false },
        });
    """.trimIndent()
}
```

If the script needs npm packages besides the bundler itself, its block lists them in `extraNpmPackages`, with a
version property for each so users can update them. For example, Rollup needs plugins to find npm packages and to
minify, so its block looks roughly like this:
```kotlin
abstract class RollupBlock : NodeBundlerBlock(defaultVersion = "4.70.2") {
    abstract val nodeResolveVersion: Property<String>
    abstract val terserVersion: Property<String>

    override val extraNpmPackages
        get() = mapOf(
            "@rollup/plugin-node-resolve" to nodeResolveVersion,
            "@rollup/plugin-terser" to terserVersion,
        )

    init {
        nodeResolveVersion.convention("16.0.3")
        terserVersion.convention("1.1.0")
    }
}
```

To add a new bundler:

1. Copy an existing module (e.g. `esbuild`), rename it, and include it in the root `settings.gradle.kts`.
2. Change the plugin ID and implementation class in its `build.gradle.kts`.
3. Write the bundle task's script, and set the bundler's tested npm version in its block, plus any extra npm packages.
4. Try it in the playground, in both the site and a worker.
