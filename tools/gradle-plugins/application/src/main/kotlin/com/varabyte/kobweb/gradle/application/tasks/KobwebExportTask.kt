package com.varabyte.kobweb.gradle.application.tasks

import com.microsoft.playwright.Browser
import com.microsoft.playwright.BrowserType
import com.microsoft.playwright.Page
import com.microsoft.playwright.Playwright
import com.microsoft.playwright.TimeoutError
import com.microsoft.playwright.Tracing
import com.varabyte.kobweb.common.navigation.BasePath
import com.varabyte.kobweb.gradle.application.extensions.AppBlock
import com.varabyte.kobweb.gradle.application.util.PlaywrightCache
import com.varabyte.kobweb.gradle.application.util.htmlAttribute
import com.varabyte.kobweb.gradle.core.bundler.ScriptType
import com.varabyte.kobweb.gradle.core.tasks.KobwebTask
import com.varabyte.kobweb.project.backend.AppBackendData
import com.varabyte.kobweb.project.conf.KobwebConf
import com.varabyte.kobweb.project.frontend.AppFrontendData
import com.varabyte.kobweb.server.api.ServerStateFile
import com.varabyte.kobweb.server.api.SiteLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.gradle.api.GradleException
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.logging.Logger
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.Optional
import org.gradle.api.tasks.OutputDirectory
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import kotlin.io.path.Path
import kotlin.io.path.writeText
import kotlin.system.measureTimeMillis
import kotlin.time.Duration
import kotlin.time.DurationUnit
import kotlin.time.TimeSource
import com.varabyte.kobweb.gradle.application.Browser as KobwebBrowser

class KobwebExportConfInputs(
    @get:Input val siteRoot: String,
    @get:Input val basePath: String,
    @get:Input val script: String,
    @get:Input @get:Optional val api: String?,
) {
    constructor(kobwebConf: KobwebConf) : this(
        siteRoot = kobwebConf.server.files.prod.siteRoot,
        basePath = kobwebConf.site.basePath,
        script = kobwebConf.server.files.prod.script,
        api = kobwebConf.server.files.dev.api,
    )
}

/**
 * Sets the `type` (or removes it, if null) of the `<script>` tag that loads the site's script.
 *
 * @return true if the tag's type changed.
 */
private fun Document.setScriptType(src: String, type: String?): Boolean {
    val script = getElementsByAttributeValue("src", src).firstOrNull { it.tagName() == "script" } ?: return false
    val currentType = if (script.hasAttr("type")) script.attr("type") else null
    if (currentType == type) return false
    if (type != null) script.attr("type", type) else script.removeAttr("type")
    return true
}

private class PlaywrightWorker(private val basePath: BasePath, kobwebBrowser: KobwebBrowser, private val port: Int, private val timeout: Duration?, private val traceConfig: AppBlock.ExportBlock.TraceConfig?, browserPathOverride: String?, private val logger: Logger) : AutoCloseable {
    private val playwright = Playwright.create(
        Playwright.CreateOptions().setEnv(
            mapOf(
                // Class expects PlaywrightCache to be set up before the first worker is created
                "PLAYWRIGHT_SKIP_BROWSER_DOWNLOAD" to "1"
            )
        )
    )
    val browser: Browser

    init {
        val browserType = when (kobwebBrowser) {
            KobwebBrowser.Chromium -> playwright.chromium()
            KobwebBrowser.Edge -> playwright.chromium()
            KobwebBrowser.Firefox -> playwright.firefox()
            KobwebBrowser.WebKit -> playwright.webkit()
        }
        val launchOptions = BrowserType.LaunchOptions().apply {
            browserPathOverride?.let { path ->
                setExecutablePath(Path(path))
            } ?: run {
                if (kobwebBrowser == KobwebBrowser.Edge) {
                    setChannel("msedge")
                }
            }
        }
        browser = browserType.launch(launchOptions)
    }

    private fun Page.takeSnapshot(url: String): Document {
        onPageError {
            logger.error(
                "e: Route \"/${
                    url.removePrefix("http://").substringAfter('/')
                }\" crashed mid-export. You should investigate this by using `kobweb run` and visiting that route."
            )
        }
        navigate("${url}?_kobwebIsExporting=true&_kobwebColorModeStrategy=BOTH")

        // First, we bake dynamic styles into static ones. Let me explain :)
        // Compose HTML creates empty style nodes and then adds styles to them programmatically, meaning the page
        // works right but if you go to inspect the DOM using debugging tools or save the page, all you see is an empty
        // style tag and the information is lost.
        // By iterating over those style nodes and explicitly overwriting them with their own values, we can then save
        // the page with filled out style tags. This ensures that when a user first downloads the page, that things look
        // right even before the javascript is downloaded. When the javascript runs, it will simply clear our baked in
        // styles and replace them with the programmatic ones (but users won't be able to tell because the values should
        // be the same).
        // If we didn't do this, then what would happen is the user would download the page, see raw text unadorned
        // without any styles, and then after a brief period of time (depending on download speeds) styles would pop
        // in, quite jarringly.
        // language=javascript
        evaluate(
            """
                for (let s = 0; s < document.styleSheets.length; s++) {
                    var stylesheet = document.styleSheets[s]
                    stylesheet = stylesheet instanceof CSSStyleSheet ? stylesheet : null;

                    // Trying to peek at external stylesheets causes a security exception so step over them
                    if (stylesheet != null && stylesheet.href == null) {
                        var styleNode = stylesheet.ownerNode
                        styleNode = styleNode instanceof Element ? styleNode : null
                        if (styleNode != null && styleNode.innerHTML == '') {
                            const rules = []
                            for (let r = 0; r < stylesheet.cssRules.length; ++r) {
                                rules.push(stylesheet.cssRules[r].cssText.replace(/(\n)/gm, ''))
                            }
                            styleNode.innerHTML = rules.join('')
                        }
                    }
                }
            """.trimIndent()
        )

        // Use Jsoup for pretty printing (and so callers can tweak the snapshot)
        return Jsoup.parse(content())
    }

    private fun Browser.takeSnapshot(route: String): Document {
        newContext().use { context ->
            timeout?.let { context.setDefaultTimeout(it.toDouble(DurationUnit.MILLISECONDS)) }
            val activeTraceConfig = traceConfig?.takeIf { it.filter(route) }
            activeTraceConfig?.let { traceConfig ->
                val traceRoot = traceConfig.root
                traceRoot.toFile().mkdirs()
                traceRoot.resolve("README.md").writeText(
                    """
                        # Export Traces

                        This directory contains traces of your exported pages. These traces can be opened in the
                        [Playwright Trace Viewer](https://trace.playwright.dev/).

                        To open a trace, open the link above and then drag and drop it onto that page.

                        For understanding trace results, see: https://playwright.dev/docs/trace-viewer
                    """.trimIndent()
                )

                context.tracing().start(
                    Tracing.StartOptions()
                        .setTitle(route)
                        .setScreenshots(traceConfig.includeScreenshots)
                        .setSnapshots(true)
                        .setSources(true)
                )
            }
            context.newPage().use { page ->
                try {
                    val url = "http://localhost:$port${basePath.prependTo(route)}"
                    return page.takeSnapshot(url)
                } finally {
                    activeTraceConfig?.let { traceConfig ->
                        val traceRelativePath = traceConfig.root.resolve(
                            (if (route.endsWith('/')) route + "index" else route).removePrefix(
                                "/"
                            ) + ".trace.zip"
                        )
                        context.tracing().stop(Tracing.StopOptions().setPath(traceRelativePath))
                        logger.lifecycle("Saved export trace to: $traceRelativePath")
                    }
                }
            }
        }
    }

    fun takeSnapshot(route: String): Document {
        return browser.takeSnapshot(route)
    }

    override fun close() {
        browser.close()
        playwright.close()
    }
}

@UntrackedTask(because = "Task runs a server / does not create output meant to be consumed by Gradle.")
abstract class KobwebExportTask @Inject constructor(
    private val exportBlock: AppBlock.ExportBlock,
    @get:Nested val confInputs: KobwebExportConfInputs,
    @get:Input val siteLayout: Provider<SiteLayout>,
) : KobwebTask("Export the Kobweb project into a static site") {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val appFrontendDataFile: RegularFileProperty

    // NOTE: Will be null if no JVM target is declared
    @get:Optional
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val appBackendDataFile: RegularFileProperty

    @get:Input
    abstract val publicPath: Property<String>

    @get:InputFiles
    @get:PathSensitive(PathSensitivity.RELATIVE)
    abstract val publicResources: ConfigurableFileCollection

    /** The prod bundler's script type. */
    @get:Input
    abstract val bundlerScriptType: Property<ScriptType>

    /** The script type the user set via `kobweb.app.index.scriptAttributes`, if any. */
    @get:Input
    @get:Optional
    abstract val userScriptType: Property<String>

    @OutputDirectory
    fun getSiteDir(): File {
        return projectLayout.projectDirectory.dir(confInputs.siteRoot).asFile
    }

    private fun <T> T.toTriple() = Triple(this, this, this)
    private fun <T, S> Triple<T, T, T>.map(transform: (T) -> S) =
        Triple(transform(first), transform(second), transform(third))

    @TaskAction
    fun execute() {
        val siteLayout = siteLayout.get()
        val basePath = BasePath(confInputs.basePath)
        val scriptFile = projectLayout.projectDirectory.file(confInputs.script).asFile

        // Pages are snapshotted from the dev server, so their `<script>` tag has the dev bundler's type, but the
        // exported site will use the prod bundler's script, and the two bundlers' script types may differ.
        val scriptSrc = basePath.prependTo("/${scriptFile.name}")
        // The bundler's type always wins. If this conflicts with the user's value, the verify task will inform them.
        val scriptTypeAttribute = bundlerScriptType.get().htmlAttribute ?: userScriptType.orNull

        // Sever should be running since "kobwebStart" is a prerequisite for this task
        val port = ServerStateFile(kobwebApplication.kobwebFolder).content!!.port

        val frontendData = Json.decodeFromString<AppFrontendData>(appFrontendDataFile.get().asFile.readText()).frontendData
            .also { data ->
                data.pages.toList().let { entries ->
                    if (entries.isEmpty()) {
                        throw GradleException("No pages were defined. You must tag at least one page with the `@Page` annotation!")
                    } else if (!exportBlock.suppressNoRootWarning.get() && entries.none { it.route == "/" }) {
                        logger.warn("w: No root route was defined for your site. This means if people visit your website URL, they'll get a 404 error. Create a `@Page` in a root `pages/Index.kt` file OR add `kobweb.app.export.suppressNoRootWarning.set(true)` to your build script to make this warning go away.")
                    }
                }
            }

        if (!exportBlock.suppressLayoutWarning.get()) {
            val appBackendData =
                appBackendDataFile.orNull?.asFile?.let { Json.decodeFromString<AppBackendData>(it.readText()) }
            val isBackendDataPresent = appBackendData?.isEmpty()?.not() ?: false

            val warningCommon = "Please read https://kobweb.varabyte.com/docs/concepts/foundation/exporting#static-layout-vs-full-stack-sites for more information about this choice. You can also add `kobweb.app.export.suppressLayoutWarning.set(true)` to your build script to make this warning go away."

            if (siteLayout.isFullstack && !isBackendDataPresent) {
                logger.warn("w: You are exporting using a fullstack layout, but we detected your site doesn't have a backend. We recommend using `kobweb export --layout static` instead. $warningCommon")
            } else if (siteLayout.isStatic && isBackendDataPresent) {
                logger.warn("w: You are exporting using a static layout, but we detected your site has a backend. We recommend using `kobweb export --layout fullstack` instead. $warningCommon")
            }
        }

        val (pagesRoot, resourcesRoot, systemRoot) = when {
            siteLayout.isFullstack -> Triple("pages", "resources", "system").map { getSiteDir().resolve(it) }
            else -> getSiteDir().toTriple()
        }

        frontendData.pages.takeIf { it.isNotEmpty() }?.let { pages ->
            val kobwebBrowser: KobwebBrowser = exportBlock.browser.get()

            // Only install if a user doesn't specify a browser path (not setting a path is expected))
            if (!exportBlock.browserPath.isPresent) {
                PlaywrightCache().install(kobwebBrowser)
            } else {
                logger.lifecycle("\nUser indicated a $kobwebBrowser browser is located at \"${exportBlock.browserPath.get()}\". We therefore skipped the download step.\nIf your export fails, check that the path exists and that it is a $kobwebBrowser browser at that location.\nIf you need to change the browser type, you can set the `kobweb.app.export.browser` property in your build script.\nIf you need to change the browser path, you can set the `kobweb.app.export.browserPath` property in your build script.\nClearing the browser path will go back to auto-downloading an appropriate browser.")
            }

            val anyExported = AtomicBoolean(false)
            val timeExportStarted = TimeSource.Monotonic.markNow()

            pages
                .asSequence()
                .map { it.route }
                // Skip export routes with dynamic parts, as they are dynamically generated based on their URL
                // anyway
                .filter { !it.contains('{') }
                .filter { route ->
                    val ctx = AppBlock.ExportBlock.ExportFilterContext(route)
                    (exportBlock.filter.orNull?.invoke(ctx) ?: true)
                        .also { shouldExport ->
                            if (!shouldExport) {
                                logger.lifecycle("Skipped export for \"$route\".")
                            }
                        }
                }
                .map { route -> AppBlock.ExportBlock.RouteConfig(route) }
                .toSet()
                .let { pageRoutes ->
                    pageRoutes + exportBlock.extraRoutes.orNull.orEmpty()
                }
                .takeIf { routes -> routes.isNotEmpty() }
                ?.let { routes -> runBlocking {
                    val numThreads = exportBlock.numThreads.get().coerceAtLeast(1)
                    logger.lifecycle("")
                    if (numThreads > 1) {
                        logger.lifecycle("Exporting pages in parallel (limit: $numThreads)...")
                        logger.lifecycle("You can change this using `kobweb.app.export.numThreads` (and setting it to 1 will disable concurrency).")
                    } else {
                        logger.lifecycle("Exporting one page at a time, sequentially...")
                        logger.lifecycle("You can set `kobweb.app.export.numThreads` which may speed this step up considerably.")
                    }
                    logger.lifecycle("")

                    val workerCount = minOf(numThreads, routes.size)
                    val workerPool = Channel<PlaywrightWorker>(workerCount)
                    repeat(workerCount) {
                        workerPool.send(
                            PlaywrightWorker(
                                basePath,
                                kobwebBrowser,
                                port,
                                exportBlock.timeout.orNull,
                                exportBlock.traceConfig.orNull,
                                exportBlock.browserPath.orNull,
                                logger
                            )
                        )
                    }

                    routes.map { routeConfig ->
                        launch(Dispatchers.IO) {
                            val worker = workerPool.receive()
                            val route = routeConfig.route
                            logger.lifecycle("Snapshotting \"$route\"...")

                            try {
                                val snapshot: String
                                val elapsedMs = measureTimeMillis {
                                    snapshot = worker.takeSnapshot(route)
                                        .apply { val _ = setScriptType(scriptSrc, scriptTypeAttribute) }
                                        .toString()
                                }

                                pagesRoot
                                    .resolve(routeConfig.exportPath)
                                    .run {
                                        if (this.exists()) {
                                            logger.warn("w: Export for \"${routeConfig.route}\" overwrote existing file \"$this\".")
                                        }

                                        parentFile.mkdirs()
                                        writeText(snapshot)
                                        anyExported.set(true)
                                    }

                                logger.lifecycle("Snapshot for \"${route}\" finished in ${elapsedMs}ms (saved to: \"${routeConfig.exportPath}\").")
                                if (numThreads == 1) {
                                    // When we are running sequentially, it is much easier to read when we keep each
                                    // snapshot output separate. With concurrency, the extra newline ends up in random places.
                                    logger.lifecycle("")
                                }

                            } catch (_: TimeoutError) {
                                logger.error(buildString {
                                    append("e: Export for \"${routeConfig.route}\" skipped due to timeout.")
                                    if (siteLayout.isFullstack) {
                                        append(" It might be worth reviewing if any of your API routes have blocking logic in them (e.g. a database failing to connect), as this can eventually cause the Kobweb server to hang if too many blocking calls accumulate.")
                                    }
                                    append(" In your build script, consider calling `kobweb.app.export.enableTraces(...)` to generate snapshots which can help understanding. Finally, you can try increasing the timeout by setting `kobweb.app.export.timeout`.")
                                })
                            } finally {
                                workerPool.send(worker) // We're done with the worker, put it back into the pool
                            }
                        }
                    }.joinAll()

                    repeat(workerCount) { workerPool.receive().close() }
                }
            }

            val timeExportFinished = TimeSource.Monotonic.markNow()
            logger.lifecycle("\nExport finished in ${(timeExportFinished - timeExportStarted).inWholeMilliseconds}ms.\n")

            if (!anyExported.get()) {
                val noPagesExportedMessage = buildString {
                    append("No pages were exported.")
                    if (exportBlock.filter.isPresent) {
                        append(" This may be because your build script's `kobweb.app.export.filter` is filtering out all pages.")
                    }
                }
                // This case is an error in static layout mode, because with no pages, there's nothing for
                // the user to visit. For a fullstack layout, however, there is always at least a minimal
                // index.html file included. Maybe the site is just a collection of dynamic pages, for example.
                when {
                    siteLayout.isFullstack -> logger.warn("w: $noPagesExportedMessage")
                    else -> throw GradleException("e: $noPagesExportedMessage")
                }
            }
        }

        // Copy resources.
        // Note: The "index.html" file that comes from here is auto-generated and useful as a fallback for dynamic
        // export layouts but shouldn't be copied over in static layouts as those should only include pages explicitly
        // defined by the site.
        publicResources.asFileTree.visit {
            if (isDirectory) return@visit
            // Drop the leading slash so we don't confuse File resolve logic
            val relativePath = relativePath.pathString.substringAfter("${publicPath.get()}/")
            if (relativePath == "index.html") {
                if (siteLayout.isStatic) return@visit
                val destFile = systemRoot.resolve(relativePath)
                val index = Jsoup.parse(file, Charsets.UTF_8.name())
                if (index.setScriptType(scriptSrc, scriptTypeAttribute)) {
                    destFile.parentFile.mkdirs()
                    destFile.writeText(index.toString())
                } else {
                    file.copyTo(destFile, overwrite = true)
                }
                return@visit
            }

            file.copyTo(resourcesRoot.resolve(relativePath), overwrite = true)
        }

        run {
            val destFile = systemRoot.resolve(scriptFile.name)
            scriptFile.copyTo(destFile, overwrite = true)
        }

        if (exportBlock.includeSourceMap.get()) {
            val scriptMapFile = File("${scriptFile}.map")
            val destFile = systemRoot.resolve(scriptMapFile.name)
            scriptMapFile.copyTo(destFile, overwrite = true)
        }

        // API routes are only supported by the fullstack layout
        if (siteLayout.isFullstack) {
            // The api.jar is not guaranteed to exist -- not every project needs to have API routes defined.
            confInputs.api?.let { apiFile ->
                val apiJarFile = projectLayout.projectDirectory.file(apiFile).asFile
                if (apiJarFile.exists()) {
                    val destFile = systemRoot.resolve(apiJarFile.name)
                    apiJarFile.copyTo(destFile, overwrite = true)
                }
            }
        }
    }
}
