package com.varabyte.kobweb.server.plugins

import com.varabyte.kobweb.api.Apis
import com.varabyte.kobweb.api.event.EventDispatcher
import com.varabyte.kobweb.api.http.Body
import com.varabyte.kobweb.api.http.ContentDisposition
import com.varabyte.kobweb.api.http.HttpMethod
import com.varabyte.kobweb.api.http.Multipart
import com.varabyte.kobweb.api.http.MutableHeaders
import com.varabyte.kobweb.api.http.MutableRequest
import com.varabyte.kobweb.api.http.Request
import com.varabyte.kobweb.api.stream.ApiStream
import com.varabyte.kobweb.api.stream.Stream
import com.varabyte.kobweb.api.stream.StreamEvent
import com.varabyte.kobweb.api.stream.StreamId
import com.varabyte.kobweb.common.error.KobwebException
import com.varabyte.kobweb.common.text.prefixIfNot
import com.varabyte.kobweb.framework.annotations.DelicateApi
import com.varabyte.kobweb.io.ByteSource
import com.varabyte.kobweb.io.RawByteSource
import com.varabyte.kobweb.project.conf.KobwebConf
import com.varabyte.kobweb.project.conf.Server.Redirect
import com.varabyte.kobweb.project.conf.Site
import com.varabyte.kobweb.server.AppProperties
import com.varabyte.kobweb.server.ServerGlobals
import com.varabyte.kobweb.server.api.ServerEnvironment
import com.varabyte.kobweb.server.api.SiteLayout
import com.varabyte.kobweb.server.io.ApiJarFile
import com.varabyte.kobweb.server.util.log.KobwebLoggers
import com.varabyte.kobweb.streams.StreamMessage
import com.varabyte.kobweb.streams.StreamMessage.Payload
import com.varabyte.kobweb.util.text.PatternMapper
import io.ktor.http.*
import io.ktor.http.content.*
import io.ktor.server.application.*
import io.ktor.server.plugins.*
import io.ktor.server.request.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import io.ktor.server.sse.*
import io.ktor.server.websocket.*
import io.ktor.util.*
import io.ktor.utils.io.*
import io.ktor.utils.io.core.Input
import io.ktor.utils.io.core.readAvailable
import io.ktor.websocket.*
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ClosedReceiveChannelException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.io.PrintStream
import java.nio.file.Path
import java.util.*
import java.util.concurrent.atomic.AtomicInteger
import kotlin.io.path.Path
import kotlin.io.path.exists
import kotlin.io.path.name
import kotlin.io.path.readLines
import kotlin.io.use
import kotlin.text.toByteArray
import kotlin.time.Duration.Companion.milliseconds

/** Somewhat uniqueish parameter key name so it's unlikely to clash with anything a user would choose by chance. */
private const val KOBWEB_PARAMS = "kobweb-params"

/**
 * Executes user-space code within a safe, isolated asynchronous context.
 *
 * This wrapper shifts execution from Ktor's default application/routing dispatcher to the system's elastic
 * [Dispatchers.IO] thread pool.
 *
 * A critical reason for this is that Ktor, in development mode, can alter asynchronous behavior and thread local
 * mechanics in a way that causes multithreaded code triggered by the user to deadlock. We saw this specifically
 * when using MongoDB on macOS.
 *
 * Additionally, sandboxing user code here provides a major resilience benefit. Shifting user calls to [Dispatchers.IO]
 * prevents user code from potentially starving Ktor's primary event-loop worker pool, keeping the core web server free
 * to accept incoming network traffic at maximum throughput.
 */
private suspend inline fun <T> wrapUserCode(crossinline block: suspend () -> T): T {
    return withContext(Dispatchers.IO) { block() }
}

/**
 * A version of `stackTraceToString` that filters out traces after it hits a certain condition.
 *
 * This is a good way to hide traces that are not relevant to the user.
 *
 * This expects that the [includeUntil] parameter will be true at least once; otherwise, it is assumed that the user
 * is trying to truncate an unrelated stacktrace by accident, at which point null will be returned.
 *
 * Unlike `stackTraceToString`, this methods strips the final newline from the returned string, since logging calls tend
 * to automatically add an extra newline themselves anyway.
 */
private fun Throwable.truncateStackTraceToString(includeUntil: (StackTraceElement) -> Boolean): String? {
    if (stackTrace.none { includeUntil(it) }) return null

    return buildString {
        var currThrowable: Throwable? = this@truncateStackTraceToString
        var lastThrowable: Throwable? = null
        while (currThrowable != null) {
            // Only show "caused by: ..." if we have *at least* one "at ..." line. Sometimes we might filter out every
            // single "at" line due to our `includeUntil` filter, and an empty "caused by" section is just redundant.
            var wasCausedByShown = false

            // If we're handling a "caused by" stack trace, make sure the first stack trace doesn't
            // get repeated in it.
            val lastThrowableFirstStackTrace = lastThrowable?.stackTrace?.firstOrNull()?.toString()
            currThrowable.stackTrace.takeWhile {
                !includeUntil(it)
                    && (lastThrowableFirstStackTrace == null || it.toString() != lastThrowableFirstStackTrace)
            }.forEach {
                if (!wasCausedByShown) {
                    if (lastThrowable != null) append("caused by: ")
                    appendLine(currThrowable.toString())
                    wasCausedByShown = true
                }

                appendLine("\tat $it")
            }

            lastThrowable = currThrowable
            currThrowable = currThrowable.cause
        }

        // Strip final newline (if present) as log calls generally expect to add the newline themselves.
        if (this.lastOrNull() == '\n') {
            this.deleteAt(this.lastIndex)
        }
    }
}

/**
 * Handles some original [PrintStream] output and redirects its output to a new location.
 *
 * This is meant to intercept raw `System.out` / `System.err` output from a user and redirect it into our own logger.
 *
 * @param shouldBypassFrame Logic to check if the current log call exists within a callstack that we should ignore.
 *   See the header docs for [shouldRedirectOutput] for information about what this is for. An expected value would
 *   be a callback like `{ frame.className.startsWith("ch.qos.logback.") }`, to skip any log call that originates from
 *   a logback class.
 */
private class RedirectingOutputStream(
    private val originalStream: PrintStream,
    private val shouldBypassFrame: (StackWalker.StackFrame) -> Boolean,
    private val logAction: (String) -> Unit
) : OutputStream() {
    private val buffers = ThreadLocal.withInitial { ByteArrayOutputStream() }

    /**
     * Check if the log message is coming from logback (e.g. ctx.logger.info) or from raw user system output.
     *
     * This helps us prevent duplicate logs in the following situation:
     * * the end user calls `println` in their code
     * * we intercept it and fed it into logback
     * * logback outputs that back into console output (if `enableConsoleLogging` is configured true)
     * * we then intercept the message again! But now, logback is on the callstack.
     *
     * In other words, if we know that the user is not the source of those logs, we can ignore them.
     */
    private fun shouldRedirectOutput(): Boolean {
        return StackWalker.getInstance().walk { frames ->
            frames.noneMatch { frame -> shouldBypassFrame(frame) }
        }
    }

    private fun ByteArrayOutputStream.resetAndLog() {
        val bytes = this.toByteArray()
        this.reset()

        if (shouldRedirectOutput()) {
            val line = bytes.decodeToString().removeSuffix("\r") // Remove "\r" for Windows users
            if (line.isNotEmpty()) {
                logAction(line)
            }
        } else {
            originalStream.write(bytes)
            originalStream.write('\n'.code)
            originalStream.flush()
        }
    }

    override fun write(b: Int) {
        val buffer = buffers.get()
        if (b == '\n'.code) {
            buffer.resetAndLog()
        } else {
            buffer.write(b)
        }
    }

    override fun flush() {
        val buffer = buffers.get()
        if (buffer.size() > 0) {
            buffer.resetAndLog()
        }
    }

    fun toPrintStream(): PrintStream {
        val autoFlush = true
        // UTF_8 used by Kotlin for byte[] <-> String encoding / decoding
        return PrintStream(this, autoFlush, Charsets.UTF_8)
    }
}

fun Application.configureRouting(
    appProperties: AppProperties,
    env: ServerEnvironment,
    siteLayout: SiteLayout,
    conf: KobwebConf,
    globals: ServerGlobals,
    events: EventDispatcher,
    loggers: KobwebLoggers,
) {
    if (conf.server.logging.interceptSystemOutput) {
        val originalOut = System.out
        val originalErr = System.err

        val isLogbackFrame: (StackWalker.StackFrame) -> Boolean = { frame ->
            frame.className.startsWith("ch.qos.logback.")
        }

        val logger = loggers.user
        System.setOut(RedirectingOutputStream(originalOut, isLogbackFrame) { logger.info(it) }.toPrintStream())
        System.setErr(RedirectingOutputStream(originalErr, isLogbackFrame) { logger.warn(it) }.toPrintStream())

        // Restore original streams when Ktor shuts down or reloads
        monitor.subscribe(ApplicationStopping) {
            System.setOut(originalOut)
            System.setErr(originalErr)
        }
    }

    when {
        siteLayout.isFullstack -> {
            when (env) {
                ServerEnvironment.DEV -> configureFullstackDevRouting(appProperties, conf, globals, events, loggers)
                ServerEnvironment.PROD -> configureFullstackProdRouting(conf, events, loggers)
            }
        }

        else -> {
            check(siteLayout.isStatic)
            when (env) {
                ServerEnvironment.DEV -> configureStaticDevRouting(appProperties, conf, globals, loggers)
                ServerEnvironment.PROD -> configureStaticProdRouting(conf)
            }
        }
    }
}

val Site.basePathNormalized: String
    get() {
        // While the URL externally may have a prefix, internally they do not. In other words, if this site has the
        // prefix "a/b" and the user visits "a/b/nested/page", that means the local file we're going to serve is
        // "nested/page.html"
        // We remove any slashes here as it results in cleaner code as most routing code adds the slashes explicitly anyway
        return basePath.removePrefix("/").removeSuffix("/")
    }

private fun RequestConnectionPoint.toRequestConnectionDetails() = Request.Connection.Details(
    scheme = scheme,
    version = version,
    localAddress = localAddress,
    localHost = localHost,
    localPort = localPort,
    remoteAddress = remoteAddress,
    remoteHost = remoteHost,
    remotePort = remotePort,
    serverHost = serverHost,
    serverPort = serverPort,
)

private fun Input.toByteSource(): ByteSource = object : ByteSource {
    private val input = this@toByteSource

    override suspend fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return input.readAvailable(buffer, offset, length)
    }

    override fun close() {
        input.close()
    }
}

private fun ByteReadChannel.toByteSource(): ByteSource = object : ByteSource {
    private val channel = this@toByteSource // For readability

    override suspend fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        return channel.readAvailable(buffer, offset, length)
    }

    override fun close() {
        channel.cancel()
    }
}

private fun PartData.toKobwebPart(): Multipart.Part = object : Multipart.Part {
    private val partData = this@toKobwebPart

    override val name: String? = partData.name
    override val contentType = partData.contentType?.toString()
    override val headers: Map<String, List<String>> = partData.headers.entries().associate { it.key to it.value }

    override val contentDisposition: ContentDisposition? = partData.contentDisposition?.let { cd ->
        ContentDisposition(cd.disposition, cd.parameters.associate { it.name to it.value })
    }

    override val extras: Multipart.Extras? = when(partData) {
        is PartData.FileItem -> Multipart.Extras.File(partData.originalFileName)
        else -> null
    }

    override suspend fun release() {
        partData.release()
    }

    @Suppress("OPT_IN_OVERRIDE")
    override suspend fun consumeContent(): ByteSource {
        return when (partData) {
            is PartData.BinaryChannelItem -> partData.provider().toByteSource()
            is PartData.BinaryItem -> partData.provider().toByteSource()
            is PartData.FileItem -> partData.provider().toByteSource()
            is PartData.FormItem -> RawByteSource(partData.value.toByteArray(partData.contentType?.charset() ?: Charsets.UTF_8))
        }
    }
}

private fun MultiPartData.toKobwebMultipart(): Multipart = object : Multipart {
    private val multipartData = this@toKobwebMultipart

    override suspend fun readNextPart(): Multipart.Part? {
        return multipartData.readPart()?.toKobwebPart()
    }
}

private suspend fun ByteSource.transferTo(channel: ByteWriteChannel): Int {
    val buf = ByteArray(64 * 1024)
    var bytesCopied = 0
    while (true) {
        val bytesRead = read(buf)
        if (bytesRead == -1) break
        if (bytesRead > 0) {
            channel.writeFully(buf, 0, bytesRead)
            bytesCopied += bytesRead
        }
    }
    return bytesCopied
}

private suspend fun RoutingContext.handleApiCall(
    env: ServerEnvironment,
    apiJar: ApiJarFile,
    httpMethod: HttpMethod,
    loggers: KobwebLoggers,
) {
    call.parameters.getAll(KOBWEB_PARAMS)?.joinToString("/")?.let { pathStr ->
        val body: Body? = when (httpMethod) {
            HttpMethod.PATCH, HttpMethod.POST, HttpMethod.PUT, HttpMethod.QUERY -> {
                val contentType = call.request.contentType().toString()
                if (Multipart.isMultipartContentType(contentType)) {
                    Body.multipart(
                        contentType,
                        call.request.contentLength()
                    ) { call.receiveMultipart().toKobwebMultipart() }
                } else {
                    Body(contentType, call.request.contentLength()) { call.receiveChannel().toByteSource() }
                }
            }

            else -> null
        }

        val query = call.request.queryParameters
            .flattenEntries()
            .toMap()

        val headers = MutableHeaders(call.request.headers.entries().associate { it.key to it.value })
        val request = MutableRequest(
            Request.Connection(
                origin = call.request.origin.toRequestConnectionDetails(),
                local = call.request.local.toRequestConnectionDetails(),
            ),
            httpMethod,
            query,
            query,
            emptyMap(),
            headers,
            call.request.cookies.rawCookies,
            body,
        )
        try {
            val response = wrapUserCode { apiJar.apis.handle("/$pathStr", request) }
            response.headers.forEach { (name, values) ->
                values.forEach { value -> call.response.headers.append(name, value) }
            }
            val body = response.body?.takeIf { httpMethod != HttpMethod.HEAD }
            @OptIn(DelicateApi::class)
            val content = body?.consumeContent() ?: ByteSource.empty()
            call.respondBytesWriter(
                status = HttpStatusCode.fromValue(response.status),
                contentType = body?.contentType?.let { ContentType.parse(it) },
                contentLength = content.length,
            ) {
                content.use { val _ = it.transferTo(this) }
            }
        } catch (t: Throwable) {
            // Show the stack trace of the user's code but no need to share anything outside of that.
            // The user can't do anything with the extra information anyway, and this keeps the message
            // so much shorter.
            // Note: We use "startsWith" and not "equals" below because the full classname is an
            // anonymous inner class, something like "ApisFactoryImpl$create$2"
            val userCodeStack =
                t.truncateStackTraceToString(includeUntil = { it.className.startsWith("ApisFactoryImpl") })

            if (userCodeStack != null) {
                // User code exploded. No need to log extra scaffolding in that case, as it won't help.
                loggers.system.error(userCodeStack)
            } else {
                // ktor exploded somehow. Best to report the whole thing to the logs since we're not sure what broke.
                loggers.system.error(t.stackTraceToString().removeSuffix("\n"))
            }

            when {
                env == ServerEnvironment.DEV && userCodeStack != null -> {
                    call.respondText(
                        userCodeStack,
                        status = HttpStatusCode.InternalServerError,
                        contentType = ContentType.Text.Plain,
                    )
                }

                else -> call.respondBytes(byteArrayOf(), status = HttpStatusCode.InternalServerError)
            }
        }
    }
}

private class WebSocketSessionData {
    class StreamData(val route: String)
    val streamEntries = mutableMapOf<StreamId, StreamData>()
}

private class StreamImpl(
    val sessions: Map<WebSocketSession, WebSocketSessionData>,
    val session: WebSocketSession,
    val apiJar: ApiJarFile,
    override val id: StreamId,
) : Stream {
    private suspend fun WebSocketSession.sendMessage(message: StreamMessage<Payload.Server>) {
        send(Json.encodeToString(message))
    }

    override suspend fun send(text: String) {
        session.sendMessage(StreamMessage.text(id.localStreamId, text))
    }

    override suspend fun broadcast(text: String, filter: (StreamId) -> Boolean) {
        sessions.entries.forEach { (currSession, currStreamData) ->
            val route = sessions.getValue(session).streamEntries.getValue(id).route
            // Users probably think that each ApiStream is a totally separate websocket, but in reality, we use one
            // websocket for all of them (helps us with live reloading and minimizes connection resources). However, it
            // means that here we must skip streams that are attached to a different route endpoint.
            currStreamData.streamEntries.forEach { (streamId, streamData) ->
                if (route == streamData.route && filter(streamId)) {
                    val message = StreamMessage.text(streamId.localStreamId, text)
                    currSession.sendMessage(message)
                }
            }
        }
    }

    override suspend fun disconnect() {
        val sessionData = sessions.getValue(session)
        val route = sessionData.streamEntries.remove(id)!!.route
        wrapUserCode { apiJar.apis.handle(route, StreamEvent.ClientDisconnected(this@StreamImpl)) }
        if (sessionData.streamEntries.isEmpty()) {
            session.close()
        }
    }
}

/**
 * A thread-safe class which you can use to generate a unique Short ID that wraps after reaching [Short.MAX_VALUE].
 */
private class ShortIdGenerator {
    private val nextId = AtomicInteger(0)
    fun next() = (nextId.getAndIncrement() % Short.MAX_VALUE).toShort()
}

private fun Routing.setupStreaming(
    env: ServerEnvironment,
    application: Application,
    conf: KobwebConf,
    apiJar: ApiJarFile,
    loggers: KobwebLoggers,
) {
    loggers.system.info("Initializing Kobweb streams.")

    application.install(WebSockets) {
        pingPeriod = conf.server.streaming.pingPeriod
        timeout = conf.server.streaming.timeout
    }

    val clientIdGenerator = ShortIdGenerator()
    val sessions = Collections.synchronizedMap(mutableMapOf<WebSocketSession, WebSocketSessionData>())
    webSocket("/api/kobweb-streams") {
        // This callback is triggered once per connecting client (no matter how many streams they create)
        val clientId = clientIdGenerator.next()
        val session = this
        sessions[session] = WebSocketSessionData()
        try {
            for (frame in incoming) {
                if (frame is Frame.Text) {
                    val incomingMessage = Json.decodeFromString<StreamMessage<Payload.Client>>(frame.readText())
                    val streamId = StreamId(clientId, incomingMessage.localStreamId)
                    val streamImpl = StreamImpl(sessions, session, apiJar, streamId)

                    try {
                        when (val payload = incomingMessage.payload) {
                            is Payload.Client.Connect -> {
                                sessions.getValue(session).apply {
                                    streamEntries[streamId] = WebSocketSessionData.StreamData(payload.route)
                                }
                                wrapUserCode {
                                    apiJar.apis.handle(
                                        payload.route,
                                        StreamEvent.ClientConnected(streamImpl)
                                    )
                                }
                            }

                            Payload.Client.Disconnect -> streamImpl.disconnect()
                            is Payload.Text -> {
                                val route = sessions.getValue(session).streamEntries.getValue(streamId).route
                                wrapUserCode {
                                    apiJar.apis.handle(
                                        route,
                                        StreamEvent.Text(streamImpl, payload.text)
                                    )
                                }
                            }
                        }
                    } catch (t: Throwable) {
                        // API streams can be created as objects or via `ApiStream` helper method. The
                        // `includeUntil` block includes filtering logic for both cases.
                        val userCodeStack = t.truncateStackTraceToString(includeUntil = {
                            it.className == Apis::class.qualifiedName ||
                                it.className.startsWith(ApiStream::class.qualifiedName!!)
                        })

                        // Note: Route should always be set unless somehow we crash on the Connect event, which
                        // shouldn't happen.
                        val route = sessions.getValue(session).streamEntries[streamId]?.route ?: "?"
                        loggers.system.error(
                            buildString {
                                appendLine("API stream crashed (\"$route\", clientId=${clientId})")
                                append("payload: ${Json.encodeToString(incomingMessage.payload)}")
                                if (userCodeStack != null) {
                                    appendLine()
                                    append(userCodeStack)
                                }
                            }
                        )

                        session.send(
                            Json.encodeToString(
                                StreamMessage.serverError(
                                    incomingMessage.localStreamId,
                                    userCodeStack.takeIf { env == ServerEnvironment.DEV }
                                )
                            )
                        )
                        streamImpl.disconnect()
                    }
                }
            }
        } catch (e: ClosedReceiveChannelException) {
            loggers.system.trace("WebSocket connection (with clientId = $clientId) closed: ${closeReason.await()}\n$e")
        } catch (e: Throwable) {
            loggers.system.error("WebSocket connection (with clientId = $clientId) closed with an exception: ${closeReason.await()}\n$e")
        } finally {
            sessions.remove(session)?.let { sessionData ->
                sessionData.streamEntries.forEach { (streamId, streamData) ->
                    val streamImpl = StreamImpl(sessions, session, apiJar, streamId)
                    wrapUserCode {
                        apiJar.apis.handle(streamData.route, StreamEvent.ClientDisconnected(streamImpl))
                    }
                }
            }
        }
    }
}

private fun Routing.configureApiRouting(
    env: ServerEnvironment,
    apiJar: ApiJarFile,
    basePath: String,
    loggers: KobwebLoggers
) {
    val path = "$basePath/api/{$KOBWEB_PARAMS...}"
    HttpMethod.entries.forEach { httpMethod ->
        when (httpMethod) {
            HttpMethod.DELETE -> delete(path) { handleApiCall(env, apiJar, httpMethod, loggers) }
            HttpMethod.GET -> get(path) { handleApiCall(env, apiJar, httpMethod, loggers) }
            HttpMethod.HEAD -> head(path) { handleApiCall(env, apiJar, httpMethod, loggers) }
            HttpMethod.OPTIONS -> options(path) { handleApiCall(env, apiJar, httpMethod, loggers) }
            HttpMethod.PATCH -> patch(path) { handleApiCall(env, apiJar, httpMethod, loggers) }
            HttpMethod.POST -> post(path) { handleApiCall(env, apiJar, httpMethod, loggers) }
            HttpMethod.PUT -> put(path) { handleApiCall(env, apiJar, httpMethod, loggers) }
            HttpMethod.QUERY -> query(path) { handleApiCall(env, apiJar, httpMethod, loggers) }
        }
    }
}

private suspend fun RoutingContext.serveScriptFiles(
    path: String, script: Path, scriptMap: Path): Boolean {
    val filename = path.substringAfterLast('/').takeIf { it.isNotEmpty() } ?: return false

    when (filename) {
        script.name -> call.respondPath(script)
        scriptMap.name -> call.respondPath(scriptMap)
        else -> return false
    }
    return true
}

// Abort early on missing resources, so we don't serve giant html pages simply because someone requested a favicon.ico
// file that wasn't found, for example.
private suspend fun RoutingContext.abortIfNotHtml(): Boolean {
    // See also: https://datatracker.ietf.org/doc/html/rfc7231#section-5.3.2
    val acceptItems = call.request.acceptItems()
    // Note: Only check the first header item, which indicates intention. (Most normal cases will only have a single
    // value). Chrome sends "*/*" as the final fallback value when fetching icons, which would get triggered here if we
    // could not find the icon and if we accepted "*/*" in ANY position.
    val acceptsHtml = acceptItems.isEmpty() || acceptItems.firstOrNull()?.let {
        it.value.startsWith(ContentType.Any.toString()) ||
        it.value.startsWith(ContentType.Text.Any.toString()) ||
        it.value.startsWith(ContentType.Text.Html.toString())
    } ?: false

    return if (!acceptsHtml) {
        call.respond(HttpStatusCode.NotFound)
        true
    } else false
}

// As a fallback, server the 'index.html' file if no other resource is matched by the path. The index file
// contains general logic which can figure out what to do (e.g. show the user a 404 page)
private suspend fun RoutingContext.serveIndexFile(index: Path) {
    call.respondPath(index)
}

/**
 * Common handler used by [configureCatchAllRouting] since we have multiple route patterns which need the same handling
 */
private suspend fun RoutingContext.handleCatchAllRouting(
    pathSegments: List<String>,
    vararg handlers: suspend RoutingContext.(String) -> Boolean,
) {
    val pathString = pathSegments.joinToString("/")

    var handled = false
    for (handler in handlers) {
        if (handler(pathString)) {
            handled = true
            break
        }
    }

    if (!handled) {
        call.respond(HttpStatusCode.NotFound)
    }
}

private fun List<Redirect>.toPatternMappers(): List<PatternMapper> {
    return this.map { redirect -> PatternMapper("^${redirect.from}$", redirect.to) }
}

@Suppress("NAME_SHADOWING")
@IgnorableReturnValue
private suspend fun RoutingContext.handleRedirect(
    basePath: String,
    path: String,
    redirects: List<PatternMapper>
): Boolean {
    if (redirects.isEmpty()) return false

    val path = path.prefixIfNot("/")
    val redirectedPath = redirects.fold(path) { path, patternMapper -> patternMapper.map(path) ?: path }
    return if (redirectedPath != path) {
        call.respondRedirect("$basePath/${redirectedPath.removePrefix("/")}".prefixIfNot("/"), permanent = true)
        true
    } else false
}

private fun Routing.configureRedirects(basePath: String, redirects: List<PatternMapper>) {
    if (redirects.isEmpty()) return
    get("$basePath/{$KOBWEB_PARAMS...}") {
        val pathSegments = call.parameters.getAll(KOBWEB_PARAMS)!!
        handleRedirect(basePath, pathSegments.joinToString("/"), redirects)
    }
}


// Note: This should be defined LAST in the routing { ... } block and used to handle general URLs. The site script
// itself looks at the user's current URL to figure out how to route itself, so in many cases, just returning
// "index.html" most of the time is enough for the client to figure out what to render next.
/**
 * @param script The path to the script.js file, which may be in a custom location depending on server configuration
 * @param fallbackResource The path to an HTML file to serve if no existing resource is found.
 * @param findResource An optional handler so callers can notify this caller that a resource was found dynamically.
 */
private fun Routing.configureCatchAllRouting(
    conf: KobwebConf,
    script: Path,
    fallbackResource: Path?,
    basePath: String,
    loggers: KobwebLoggers,
    findResource: (String) -> File? = { null }
) {
    val scriptMap = Path("$script.map")
    val patternMappers = conf.server.redirects.toPatternMappers()

    get("$basePath/{$KOBWEB_PARAMS...}") {
        val pathSegments = call.parameters.getAll(KOBWEB_PARAMS)!!
        handleCatchAllRouting(
            pathSegments,
            { path -> serveScriptFiles(path, script, scriptMap) },
            { path -> handleRedirect(basePath, path, patternMappers) },
            { path ->
                val contentFile = findResource(path)
                if (contentFile != null) {
                    call.respondFile(contentFile)
                    true
                } else false
            },
            { _ -> abortIfNotHtml() },
            {
                if (fallbackResource != null) {
                    serveIndexFile(fallbackResource)
                    loggers.system.debug(
                        "Served fallback file \"${fallbackResource.fileName}\" in response to \"${pathSegments.joinToString("/")}\"",
                    )
                    true
                } else false
            },
        )
    }

    head("$basePath/{$KOBWEB_PARAMS...}") {
        val path = call.parameters.getAll(KOBWEB_PARAMS)!!.joinToString("/")
        if (findResource(path) != null) {
            call.respond(HttpStatusCode.OK)
        } else {
            call.respond(HttpStatusCode.NotFound)
        }
    }
}

private fun Path?.createApiJar(
    env: ServerEnvironment,
    loggers: KobwebLoggers,
    events: EventDispatcher,
    nativeLibraryMappings: Map<String, String>
): ApiJarFile? {
    when {
        this == null -> loggers.system.info("No API jar file specified in conf.yaml. Server API routes will not be available.")
        !this.exists() -> loggers.system.warn("API jar specified but does not exist! Please fix conf.yaml, updating the path (or removing the value if you aren't declaring API endpoints). Invalid path: \"$this\"")
        else -> {
            loggers.system.info("API jar found and will be loaded: \"$this\"")
            return ApiJarFile(this, env, events, loggers, nativeLibraryMappings)
        }
    }
    return null
}

/**
 * @param strictRouting If true, no fallback resource will be returned if a file can't be found at an exact location.
 *   This is an important distinction between static vs. fullstack sites. Note that even if strict routing is set to
 *   true, user redirect rules will still be followed.
 */
private fun Application.configureDevRouting(
    appProperties: AppProperties,
    apiJar: ApiJarFile?,
    conf: KobwebConf,
    strictRouting: Boolean,
    globals: ServerGlobals,
    loggers: KobwebLoggers
) {
    val script = Path(conf.server.files.dev.script)
    val contentRoot = Path(conf.server.files.dev.contentRoot)

    install(SSE)
    routing {
        // Set up SSE (server-sent events) for the client to hear about the state of our server
        sse("/api/kobweb-status") {
            loggers.system.debug("Client connected and is requesting kobweb status events.")
            heartbeat()

            try {
                // If we don't swallow exceptions, sometimes the server freaks out when things are shutting down
                val swallowExceptionHandler = CoroutineExceptionHandler { _, _ -> }
                withContext(Dispatchers.IO + swallowExceptionHandler) {
                    var lastVersion: Int? = null
                    var lastStatusText: String? = null
                    while (true) {
                        if (lastVersion != globals.version) {
                            lastVersion = globals.version
                            send(event = "version", data = lastVersion.toString())
                        }

                        if (lastStatusText != globals.status.text) {
                            lastStatusText = globals.status.text
                            val statusData = mapOf(
                                "text" to globals.status.text.orEmpty(),
                                "isError" to globals.status.isError.toString(),
                            )
                            send(event = "status", data = Json.encodeToString(statusData))
                        }

                        delay(300.milliseconds)
                    }
                }
            } catch (t: Throwable) {
                loggers.system.debug("Stopped sending kobweb status events, probably because client disconnected or server is shutting down. (${t::class.simpleName}: ${t.message})")
            }
        }
        val basePath = conf.site.basePathNormalized

        get("/api/kobweb-version") {
            call.respondText(appProperties.kobwebVersion)
        }

        if (apiJar != null) {
            configureApiRouting(ServerEnvironment.DEV, apiJar, basePath, loggers)
            setupStreaming(ServerEnvironment.DEV, this@configureDevRouting, conf, apiJar, loggers)
        }

        val contentRootFile = contentRoot.toFile()
        val fallbackResource = contentRoot.resolve("index.html")
        val fallbackResourceFile = fallbackResource.toFile()
        val routes =
            if (strictRouting) {
                contentRoot
                    .resolve("_kobweb/dev/static-routes.txt")
                    .takeIf { it.exists() }
                    ?.readLines().orEmpty().toSet()
            } else emptySet()

        configureCatchAllRouting(conf, script, fallbackResource.takeIf { !strictRouting }, basePath, loggers) { path ->
            // We fetch public resources dynamically in dev mode because things may get added, removed, or renamed while
            // the server is running, e.g. `cat.gif` renamed to `cat.mp4`
            var found = contentRootFile.resolve(path).takeIf { it.isFile && it.exists() }

            // In dev mode, we want to return the global index.html file for each requested page, since pages haven't
            // been exported yet like they will have been for prod mode. However, if this is a static layout dev server,
            // it shouldn't know about dynamic paths (since those won't get exported), so we have to pretend like we
            // can't see it in dev mode either. We can mimic this by checking the static-routes.txt file created by the
            // Kobweb plugin. (Note that if strictRouting is false, then `configureCatchAllRouting` will handle this
            // instead.)
            if (found == null && strictRouting && routes.contains("/$path")) {
                found = fallbackResourceFile
            }

            found
        }
    }
}

private fun Application.configureFullstackDevRouting(
    appProperties: AppProperties,
    conf: KobwebConf,
    globals: ServerGlobals,
    events: EventDispatcher,
    loggers: KobwebLoggers
) {
    val apiJar = conf.server.files.dev.api
        ?.let { Path(it) }
        .createApiJar(
            ServerEnvironment.DEV,
            loggers,
            events,
            conf.server.nativeLibraries.associate { it.name to it.path })

    configureDevRouting(appProperties, apiJar, conf, strictRouting = false, globals, loggers)
}

private fun Application.configureFullstackProdRouting(
    conf: KobwebConf,
    events: EventDispatcher,
    loggers: KobwebLoggers
) {
    val siteRoot = Path(conf.server.files.prod.siteRoot)
    if (!siteRoot.exists()) {
        throw KobwebException("No site folder found. Did you run `kobweb export`?")
    }

    val systemRoot = siteRoot.resolve("system")
    val resourcesRoot = siteRoot.resolve("resources")
    val pagesRoot = siteRoot.resolve("pages")

    if (!systemRoot.exists()) {
        throw KobwebException("No site subfolders found. If you ran `kobweb export --layout static`, you should run `kobweb run --env prod --layout static` instead.")
    }

    val script = systemRoot.resolve(
        conf.server.files.prod.script.substringAfterLast("/")
    )
    val fallbackIndex = systemRoot.resolve("index.html")
    val apiJar = conf.server.files.dev.api
        ?.substringAfterLast("/")
        ?.let { systemRoot.resolve(it) }
        .createApiJar(
            ServerEnvironment.PROD,
            loggers,
            events,
            conf.server.nativeLibraries.associate { it.name to it.path })

    routing {
        val basePath = conf.site.basePathNormalized

        if (apiJar != null) {
            configureApiRouting(ServerEnvironment.PROD, apiJar, basePath, loggers)
            // Since prod doesn't have live reloading, we can avoid setting up streaming if there are no API streams
            // declared at this point.
            if (apiJar.apis.numApiStreams > 0) {
                setupStreaming(ServerEnvironment.PROD, this@configureFullstackProdRouting, conf, apiJar, loggers)
            }
        }

        resourcesRoot.toFile().let { resourcesRootFile ->
            resourcesRootFile.walkBottomUp().filter { it.isFile }.forEach { file ->
                val resourcePath = "$basePath/${file.relativeTo(resourcesRootFile).invariantSeparatorsPath}"
                get(resourcePath) {
                    call.respondFile(file)
                }
                head(resourcePath) {
                    call.respond(HttpStatusCode.OK)
                }
            }
        }
        pagesRoot.toFile().let { pagesRootFile ->
            pagesRootFile.walkBottomUp().filter { it.isFile }.forEach { file ->
                val relativeFile = file.relativeTo(pagesRootFile)
                val name = relativeFile.nameWithoutExtension
                val parent = relativeFile.parentFile?.let { "${it.invariantSeparatorsPath}/" } ?: ""

                get(if (name != "index") "$basePath/$parent$name" else "$basePath/$parent") {
                    call.respondFile(file)
                }
            }
        }

        configureCatchAllRouting(conf, script, fallbackIndex, basePath, loggers)
    }
}

// A static layout server in dev mode is pretty much identical to a fullstack server without API handling.
//
// Note that a real static layout server loads files from disk in a location where they were exported, while dev mode
// fakes this experience, by loading files from the project's build directory. This means that a static server in dev
// mode may seem to work fine but might not actually work when exported. However, we still do this as it lets users
// iterate on a static layout project while failing fast if they accidentally try using API routes or API streams.
private fun Application.configureStaticDevRouting(
    appProperties: AppProperties,
    conf: KobwebConf,
    globals: ServerGlobals,
    loggers: KobwebLoggers
) {
    configureDevRouting(appProperties, null, conf, strictRouting = true, globals, loggers)
}


/**
 * Run a Kobweb server as a dumb, static server.
 *
 * This is kind of a waste of a Kobweb server, since it has all the smarts removed, but at the same time, it's supported
 * so a user can test-run the static site experience which will ultimately be provided by some external provider.
 */
private fun Application.configureStaticProdRouting(conf: KobwebConf) {
    val siteRoot = Path(conf.server.files.prod.siteRoot)
    val basePath = conf.site.basePathNormalized

    routing {
        // NOTE: This used to be:
        //    staticFiles(conf.site.basePathNormalized, siteRoot.toFile()) {
        //        enableAutoHeadResponse()
        //        extensions("html")
        //        default("404.html")
        //    }
        // but we ran into a bug where if you had a folder and a file with the same name (e.g. "example.html" and
        // "example/"), the ktor implementation returns a 404. Our manual implementation avoids this error.

        siteRoot.toFile().let { siteRootFile ->
            siteRootFile.walkBottomUp().filter { it.isFile }.forEach { file ->
                val relativeFile = file.relativeTo(siteRootFile)
                val name = relativeFile.name.removeSuffix(".html")
                val parent = relativeFile.parentFile?.let { "${it.invariantSeparatorsPath}/" } ?: ""

                val path = if (name != "index") "$basePath/$parent$name" else "$basePath/$parent"
                get(path) { call.respondFile(file) }
                head(path) { call.respond(HttpStatusCode.OK) }
            }

            // Anything not found is an error
            val errorFile = siteRootFile.resolve("404.html")
            if (errorFile.exists()) {
                // Catch URLs of the form a/b/c/
                get("{...}/") { call.respondFile(errorFile) }
                // Catch URLs of the form a/b/c/slug
                get("{...}") { call.respondFile(errorFile) }
            }
        }

        configureRedirects(basePath, conf.server.redirects.toPatternMappers())
    }
}
