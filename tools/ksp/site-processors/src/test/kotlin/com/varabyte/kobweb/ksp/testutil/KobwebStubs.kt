package com.varabyte.kobweb.ksp.testutil

/**
 * Source files declaring stand-ins for the framework annotations that the processors look for.
 *
 * The processors find annotations by fully qualified name, so a stub in the right package works just like the real
 * thing, without needing the real (JS) libraries on the classpath.
 *
 * Each stub annotation copies its real counterpart's `@Target`, since the compiler reports an annotation used on the
 * wrong target as an error, which would show up in the test results.
 */
object KobwebStubs {
    val frontend = mapOf(
        "androidx/compose/runtime/Composable.kt" to
            //language=kotlin
            """
            package androidx.compose.runtime

            @Target(
                AnnotationTarget.FUNCTION,
                AnnotationTarget.TYPE,
                AnnotationTarget.TYPE_PARAMETER,
                AnnotationTarget.PROPERTY_GETTER,
            )
            annotation class Composable
        """.trimIndent(),
        "com/varabyte/kobweb/core/App.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.core

            @Target(AnnotationTarget.FUNCTION)
            annotation class App
        """.trimIndent(),
        "com/varabyte/kobweb/core/PackageMapping.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.core

            @Target(AnnotationTarget.FILE)
            annotation class PackageMapping(val value: String)
        """.trimIndent(),
        "com/varabyte/kobweb/core/Page.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.core

            @Target(AnnotationTarget.FUNCTION)
            annotation class Page(val routeOverride: String = "")
        """.trimIndent(),
        "com/varabyte/kobweb/core/PageContext.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.core

            class PageContext
        """.trimIndent(),
        "com/varabyte/kobweb/core/init/InitKobweb.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.core.init

            @Target(AnnotationTarget.FUNCTION)
            annotation class InitKobweb

            class InitKobwebContext
        """.trimIndent(),
        "com/varabyte/kobweb/core/init/InitRoute.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.core.init

            @Target(AnnotationTarget.FUNCTION)
            annotation class InitRoute

            class InitRouteContext
        """.trimIndent(),
        "com/varabyte/kobweb/core/layout/Layout.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.core.layout

            @Target(AnnotationTarget.FUNCTION, AnnotationTarget.FILE)
            annotation class Layout(val fqn: String = "")
        """.trimIndent(),
        "com/varabyte/kobweb/core/layout/NoLayout.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.core.layout

            @Target(AnnotationTarget.FUNCTION)
            annotation class NoLayout
        """.trimIndent(),
        "com/varabyte/kobweb/silk/init/InitSilk.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.silk.init

            @Target(AnnotationTarget.FUNCTION)
            annotation class InitSilk

            class InitSilkContext
        """.trimIndent(),
        "com/varabyte/kobweb/silk/style/CssLayer.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.silk.style

            @Target(AnnotationTarget.CLASS, AnnotationTarget.PROPERTY)
            annotation class CssLayer(val name: String)
        """.trimIndent(),
        "com/varabyte/kobweb/silk/style/CssName.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.silk.style

            @Target(AnnotationTarget.CLASS, AnnotationTarget.PROPERTY)
            annotation class CssName(val name: String)

            @Target(AnnotationTarget.CLASS, AnnotationTarget.PROPERTY)
            annotation class CssPrefix(val prefix: String)
        """.trimIndent(),
        "com/varabyte/kobweb/silk/style/CssStyle.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.silk.style

            sealed interface CssKind
            sealed interface GeneralKind : CssKind
            sealed interface RestrictedKind : CssKind
            interface ComponentKind : CssKind

            abstract class CssStyle<K : CssKind>

            fun CssStyle(init: () -> Unit): CssStyle<GeneralKind> = object : CssStyle<GeneralKind>() {}

            fun <K : ComponentKind> CssStyle(init: () -> Unit): CssStyle<K> = object : CssStyle<K>() {}
        """.trimIndent(),
        "com/varabyte/kobweb/silk/style/CssStyleVariant.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.silk.style

            abstract class CssStyleVariant<K : ComponentKind>

            fun <K : ComponentKind> CssStyle<K>.addVariant(init: () -> Unit): CssStyleVariant<K> =
                object : CssStyleVariant<K>() {}
        """.trimIndent(),
        "com/varabyte/kobweb/silk/style/animation/Keyframes.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.silk.style.animation

            class Keyframes(init: () -> Unit)
        """.trimIndent(),
    )

    val backend = mapOf(
        "com/varabyte/kobweb/api/Api.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.api

            @Target(AnnotationTarget.FUNCTION, AnnotationTarget.PROPERTY)
            annotation class Api(val routeOverride: String = "")
        """.trimIndent(),
        "com/varabyte/kobweb/api/ApiContext.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.api

            class ApiContext
        """.trimIndent(),
        "com/varabyte/kobweb/api/PackageMapping.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.api

            @Target(AnnotationTarget.FILE)
            annotation class PackageMapping(val value: String)
        """.trimIndent(),
        "com/varabyte/kobweb/api/http/Response.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.api.http

            class Response
        """.trimIndent(),
        "com/varabyte/kobweb/api/init/InitApi.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.api.init

            @Target(AnnotationTarget.FUNCTION)
            annotation class InitApi

            class InitApiContext
        """.trimIndent(),
        "com/varabyte/kobweb/api/intercept/ApiInterceptor.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.api.intercept

            @Target(AnnotationTarget.FUNCTION)
            annotation class ApiInterceptor

            class ApiInterceptorContext
        """.trimIndent(),
        "com/varabyte/kobweb/api/stream/ApiStream.kt" to
            //language=kotlin
            """
            package com.varabyte.kobweb.api.stream

            abstract class ApiStream {
                class TextReceivedContext

                abstract suspend fun onTextReceived(ctx: TextReceivedContext)
            }

            fun ApiStream(block: suspend (ApiStream.TextReceivedContext) -> Unit): ApiStream = object : ApiStream() {
                override suspend fun onTextReceived(ctx: TextReceivedContext) = block(ctx)
            }
        """.trimIndent(),
    )
}
