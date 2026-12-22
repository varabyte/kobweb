package com.varabyte.kobweb.ksp.backend

import com.google.devtools.ksp.containingFile
import com.google.devtools.ksp.getClassDeclarationByName
import com.google.devtools.ksp.isPublic
import com.google.devtools.ksp.processing.CodeGenerator
import com.google.devtools.ksp.processing.Dependencies
import com.google.devtools.ksp.processing.KSPLogger
import com.google.devtools.ksp.processing.Resolver
import com.google.devtools.ksp.processing.SymbolProcessor
import com.google.devtools.ksp.symbol.KSAnnotated
import com.google.devtools.ksp.symbol.KSClassDeclaration
import com.google.devtools.ksp.symbol.KSFile
import com.google.devtools.ksp.symbol.KSFunctionDeclaration
import com.google.devtools.ksp.symbol.KSPropertyDeclaration
import com.google.devtools.ksp.symbol.KSType
import com.google.devtools.ksp.symbol.KSVisitorVoid
import com.varabyte.kobweb.ksp.common.API_CONTEXT_FQN
import com.varabyte.kobweb.ksp.common.API_FQN
import com.varabyte.kobweb.ksp.common.API_INTERCEPTOR_FQN
import com.varabyte.kobweb.ksp.common.API_STREAM_FQN
import com.varabyte.kobweb.ksp.common.INIT_API_CONTEXT_FQN
import com.varabyte.kobweb.ksp.common.INIT_API_FQN
import com.varabyte.kobweb.ksp.common.PACKAGE_MAPPING_API_FQN
import com.varabyte.kobweb.ksp.common.PackageRouteMapping
import com.varabyte.kobweb.ksp.common.getPackageRouteMapping
import com.varabyte.kobweb.ksp.common.toRoute
import com.varabyte.kobweb.ksp.common.toRouteSegmentsByPackage
import com.varabyte.kobweb.ksp.common.reportProblems
import com.varabyte.kobweb.ksp.frontend.FrontendProcessor
import com.varabyte.kobweb.ksp.symbol.getAnnotationsByName
import com.varabyte.kobweb.ksp.symbol.suppresses
import com.varabyte.kobweb.ksp.util.getArgumentValue
import com.varabyte.kobweb.ksp.util.takesOnly
import com.varabyte.kobweb.ksp.util.toPackageName
import com.varabyte.kobweb.project.backend.ApiEntry
import com.varabyte.kobweb.project.backend.ApiStreamEntry
import com.varabyte.kobweb.project.backend.BackendData
import com.varabyte.kobweb.project.backend.InitApiEntry
import com.varabyte.kobweb.project.backend.assertValid
import com.varabyte.kobweb.project.common.DynamicRouteSegment
import com.varabyte.kobweb.project.common.PackageName
import com.varabyte.kobweb.project.common.RouteOverride
import com.varabyte.kobweb.project.common.nonStrictDefault
import com.varabyte.kobweb.project.frontend.FrontendData
import kotlinx.serialization.json.Json

internal class BackendProcessor(
    private val isLibrary: Boolean,
    private val codeGenerator: CodeGenerator,
    private val logger: KSPLogger,
    private val genFile: String,
    private val apiPackage: PackageName,
) : SymbolProcessor {
    private val initMethods = mutableListOf<InitApiEntry>()

    private val apiMethodsDeclarations = mutableListOf<KSFunctionDeclaration>()
    private val apiStreamsDeclarations = mutableListOf<KSPropertyDeclaration>()

    private val packageRouteMappings = mutableListOf<PackageRouteMapping>()

    // We track all files we depend on so that ksp can perform smart recompilation
    // Even though our output is aggregating so generally requires full reprocessing, this at minimum means processing
    // will be skipped if the only change is deleted file(s) that we do not depend on.
    private val fileDependencies = mutableSetOf<KSFile>()

    override fun process(resolver: Resolver): List<KSAnnotated> {
        initMethods += resolver.getSymbolsWithAnnotation(INIT_API_FQN).mapNotNull { annotatedFun ->
            fileDependencies.add(annotatedFun.containingFile!!)
            val name = (annotatedFun as KSFunctionDeclaration).qualifiedName!!.asString()
            if (!annotatedFun.takesOnly(INIT_API_CONTEXT_FQN)) {
                logger.error("`$name` is tagged with the `@InitApi` annotation but doesn't take an InitApiContext as its only parameter.", annotatedFun)
                return@mapNotNull null
            }
            InitApiEntry(name)
        }

        if (isLibrary) {
            resolver.getSymbolsWithAnnotation(API_INTERCEPTOR_FQN).toList().forEach { apiInterceptorMethod ->
                logger.error(
                    "@ApiInterceptor functions cannot be defined in library projects.",
                    apiInterceptorMethod
                )
            }
        }

        val newFiles = resolver.getNewFiles()

        // package mapping must be processed before api methods & streams
        newFiles.forEach { file ->
            file.getPackageRouteMapping(apiPackage, PACKAGE_MAPPING_API_FQN, logger)?.let { mapping ->
                packageRouteMappings.add(mapping)
                fileDependencies.add(file)
            }
        }

        apiMethodsDeclarations += resolver.getSymbolsWithAnnotation(API_FQN)
            .filterIsInstance<KSFunctionDeclaration>() // @Api for stream properties is handled separately

        // Null if the project doesn't depend on kobweb-api, in which case it can't declare streams
        val apiStreamType = resolver.getClassDeclarationByName(API_STREAM_FQN)?.asStarProjectedType()
        if (apiStreamType != null) {
            val apiStreamVisitor = ApiStreamVisitor(apiStreamType)
            newFiles.forEach { file ->
                file.accept(apiStreamVisitor, Unit)
            }
        }

        return emptyList()
    }

    private inner class ApiStreamVisitor(private val apiStreamType: KSType) : KSVisitorVoid(apiFeatures) {
        override fun visitPropertyDeclaration(property: KSPropertyDeclaration, data: Unit) {
            if (!apiStreamType.isAssignableFrom(property.type.resolve())) return

            val propertyName = property.simpleName.asString()
            val topLevelSuppression = "TOP_LEVEL_API_STREAM"
            val privateSuppression = "PRIVATE_API_STREAM"
            if (property.parent !is KSFile) {
                if (!property.suppresses(topLevelSuppression)) {
                    logger.warn(
                        "Not registering ApiStream `val $propertyName`, as only top-level API streams are supported at this time. Although fixing this is recommended, you can manually register your API Stream inside an @InitApi block instead (`ctx.apis.registerStream(\"route\", $propertyName)`). Suppress this message by adding a `@Suppress(\"$topLevelSuppression\")` annotation.",
                        property
                    )
                }
                return
            }
            if (!property.isPublic()) {
                // Like Silk styles, a leading underscore marks a property as private on purpose
                if (!propertyName.startsWith('_') && !property.suppresses(privateSuppression)) {
                    logger.warn(
                        "Not registering ApiStream `val $propertyName`, as it is not public. Although fixing this is recommended, you can manually register your API Stream inside an @InitApi block instead (`ctx.apis.registerStream(\"route\", $propertyName)`). Suppress this message by adding a `@Suppress(\"$privateSuppression\")` annotation or prepending the name with an underscore.",
                        property
                    )
                }
                return
            }
            fileDependencies.add(property.containingFile!!)
            apiStreamsDeclarations += property
        }

        override fun visitClassDeclaration(classDeclaration: KSClassDeclaration, data: Unit) {
            classDeclaration.declarations.forEach { it.accept(this, Unit) }
        }

        override fun visitFile(file: KSFile, data: Unit) {
            file.declarations.forEach { it.accept(this, Unit) }
        }
    }

    /**
     * Get the finalized metadata acquired over all rounds of processing.
     *
     * This function should only be called from [SymbolProcessor.finish] as it relies on all rounds of processing being
     * complete.
     *
     * @return A [Result] containing the finalized [FrontendData] and the file dependencies that should be
     * passed in when using KSP's [CodeGenerator] to store the data.
     */
    fun getProcessorResult(): Result {
        val packageMappings = packageRouteMappings.toRouteSegmentsByPackage(logger)

        // api declarations must be processed at the end, as they rely on package mappings,
        // which may be populated over several rounds
        val apiMethods = apiMethodsDeclarations.mapNotNull { annotatedFun ->
            annotatedFun.toApiEntry(apiPackage, packageMappings, logger)
                ?.also { fileDependencies.add(annotatedFun.containingFile!!) }
        }
        val apiStreams = apiStreamsDeclarations.mapNotNull { property ->
            val apiAnnotation = property.getAnnotationsByName(API_FQN).firstOrNull()
            val routeOverride = apiAnnotation?.getArgumentValue()?.takeIf { it.isNotBlank() }
                ?.let { RouteOverride(it) }

            val resolvedRoute = property.containingFile!!.toRoute(
                packageRoot = apiPackage,
                packageMappings = packageMappings,
                routeOverride = routeOverride,
            ) ?: run {
                logger.error(
                    "`val ${property.simpleName.asString()}` is defined under package `${property.packageName.asString()}` but must exist under `$apiPackage`.",
                    property
                )
                return@mapNotNull null
            }
            if (apiAnnotation != null && routeOverride?.reportProblems(apiAnnotation, logger) == true) return@mapNotNull null

            // Unlike API routes, streams are looked up by exact path, so there's no way to capture a dynamic value
            if (resolvedRoute.split('/').any { DynamicRouteSegment.tryCreate(it) != null }) {
                logger.error(
                    "`val ${property.simpleName.asString()}` resolves to the route \"$resolvedRoute\", but API streams don't support dynamic route segments.",
                    property
                )
                return@mapNotNull null
            }

            ApiStreamEntry(property.qualifiedName!!.asString(), resolvedRoute)
        }

        val backendData = BackendData(initMethods, apiMethods, apiStreams).also {
            it.assertValid(handleError = { msg -> logger.error(msg) })
        }

        return Result(backendData, fileDependencies)
    }


    override fun finish() {
        val (path, extension) = genFile.split('.')
        val result = getProcessorResult()
        codeGenerator.createNewFileByPath(
            Dependencies(aggregating = true, *fileDependencies.toTypedArray()),
            path = path,
            extensionName = extension,
        ).writer().use { writer ->
            writer.write(Json.nonStrictDefault.encodeToString(result.data))
        }
    }

    /**
     * Represents the result of [FrontendProcessor]'s processing, consisting of the generated [FrontendData] and the
     * files that contained relevant declarations.
     */
    data class Result(val data: BackendData, val fileDependencies: Set<KSFile>)
}

private fun KSFunctionDeclaration.toApiEntry(
    qualifiedApiPackage: PackageName,
    packageMappings: Map<PackageName, String>,
    logger: KSPLogger,
): ApiEntry? {
    val apiAnnotation = getAnnotationsByName(API_FQN).first()
    if (!takesOnly(API_CONTEXT_FQN)) {
        logger.error("`${qualifiedName!!.asString()}` is tagged with the `@Api` annotation but doesn't take an ApiContext as its only parameter.", this)
        return null
    }
    val currPackage = packageName.toPackageName()
    val file = containingFile ?: error("Symbol does not come from a source file")
    val routeOverride = apiAnnotation.getArgumentValue()?.takeIf { it.isNotBlank() }?.let { RouteOverride(it) }
    val funName = simpleName.asString()
    val annotationName = apiAnnotation.shortName.asString()
    val resolvedRoute = file.toRoute(
        packageRoot = qualifiedApiPackage,
        packageMappings = packageMappings,
        routeOverride = routeOverride,
    ) ?: run {
        logger.error(
            "`@$annotationName fun $funName` is defined under package `$currPackage` but must exist under `$qualifiedApiPackage`.",
            this
        )
        return null
    }
    if (routeOverride?.reportProblems(apiAnnotation, logger) == true) return null
    return ApiEntry(qualifiedName!!.asString(), resolvedRoute)
}
