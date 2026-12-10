package com.varabyte.kobweb.gradle.application

import com.varabyte.kobweb.ProcessorMode
import com.varabyte.kobweb.gradle.application.buildservices.KobwebTaskListener
import com.varabyte.kobweb.gradle.application.extensions.app
import com.varabyte.kobweb.gradle.application.extensions.createAppBlock
import com.varabyte.kobweb.gradle.application.extensions.export
import com.varabyte.kobweb.gradle.application.extensions.index
import com.varabyte.kobweb.gradle.application.extensions.remoteDebugging
import com.varabyte.kobweb.gradle.application.extensions.server
import com.varabyte.kobweb.gradle.application.ksp.kspBackendFile
import com.varabyte.kobweb.gradle.application.ksp.kspFrontendFile
import com.varabyte.kobweb.gradle.application.tasks.KobwebBrowserCacheIdTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebCacheAppBackendDataTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebCacheAppFrontendDataTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebCopySupplementalResourcesTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebCopyTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebCopyWorkerJsOutputTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebCreatePublicDevFilesTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebCreateServerScriptsTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebExportConfInputs
import com.varabyte.kobweb.gradle.application.tasks.KobwebExportTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebGenIndexConfInputs
import com.varabyte.kobweb.gradle.application.tasks.KobwebGenSiteEntryConfInputs
import com.varabyte.kobweb.gradle.application.tasks.KobwebGenerateApisFactoryTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebGenerateSiteEntryTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebGenerateSiteIndexTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebGenerateTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebListRoutesTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebStartTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebStopTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebUnpackServerJarTask
import com.varabyte.kobweb.gradle.application.tasks.KobwebVerifyBundleConfInputs
import com.varabyte.kobweb.gradle.application.tasks.KobwebVerifyBundleTask
import com.varabyte.kobweb.gradle.core.KobwebCorePlugin
import com.varabyte.kobweb.gradle.core.bundler.BundleMode
import com.varabyte.kobweb.gradle.core.bundler.KobwebBundler
import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlerContext
import com.varabyte.kobweb.gradle.core.bundler.KobwebBundlerResolver
import com.varabyte.kobweb.gradle.core.bundler.WebpackBundlers
import com.varabyte.kobweb.gradle.core.bundler.toDisplayString
import com.varabyte.kobweb.gradle.core.extensions.BundlerSettingsBlock
import com.varabyte.kobweb.gradle.core.extensions.kobwebBlock
import com.varabyte.kobweb.gradle.core.kmp.JsTarget
import com.varabyte.kobweb.gradle.core.kmp.JvmTarget
import com.varabyte.kobweb.gradle.core.kmp.buildTargets
import com.varabyte.kobweb.gradle.core.kmp.kotlin
import com.varabyte.kobweb.gradle.core.ksp.applyKspPlugin
import com.varabyte.kobweb.gradle.core.ksp.kspExcludedSources
import com.varabyte.kobweb.gradle.core.ksp.setKspMode
import com.varabyte.kobweb.gradle.core.ksp.setupKspJs
import com.varabyte.kobweb.gradle.core.ksp.setupKspJvm
import com.varabyte.kobweb.gradle.core.tasks.KobwebTask
import com.varabyte.kobweb.gradle.core.util.configureHackWorkaroundSinceWebpackTaskIsBrokenInContinuousMode
import com.varabyte.kobweb.gradle.core.util.getJvmDependencyResults
import com.varabyte.kobweb.gradle.core.util.getResourceSources
import com.varabyte.kobweb.gradle.core.util.getTransitiveJsDependencyResults
import com.varabyte.kobweb.gradle.core.util.hasDependencyNamed
import com.varabyte.kobweb.gradle.core.util.isDescendantOf
import com.varabyte.kobweb.gradle.core.util.kobwebCacheFile
import com.varabyte.kobweb.gradle.core.util.namedOrNull
import com.varabyte.kobweb.project.KobwebFolder
import com.varabyte.kobweb.project.conf.KobwebConf
import com.varabyte.kobweb.project.conf.KobwebConfFile
import com.varabyte.kobweb.server.api.ServerEnvironment
import com.varabyte.kobweb.server.api.SiteLayout
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.artifacts.component.ComponentIdentifier
import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.file.RegularFile
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Sync
import org.gradle.api.tasks.TaskContainer
import org.gradle.api.tasks.TaskProvider
import org.gradle.build.event.BuildEventsListenerRegistry
import org.gradle.kotlin.dsl.assign
import org.gradle.kotlin.dsl.extra
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.withType
import org.gradle.language.jvm.tasks.ProcessResources
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.plugin.attributes.KlibPackaging
import org.jetbrains.kotlin.gradle.targets.js.ir.KotlinJsIrTarget
import org.jetbrains.kotlin.gradle.targets.js.webpack.KotlinWebpack
import org.jetbrains.kotlin.gradle.targets.jvm.KotlinJvmTarget
import javax.inject.Inject
import kotlin.io.path.exists

val Project.kobwebFolder: KobwebFolder
    get() = KobwebFolder.fromChildPath(layout.projectDirectory.asFile.toPath())
        ?: throw GradleException("This project is not a Kobweb project but is applying the Kobweb plugin.")

@Suppress("unused") // KobwebApplicationPlugin is found by Gradle via reflection
class KobwebApplicationPlugin @Inject constructor(
    private val buildEventsListenerRegistry: BuildEventsListenerRegistry
) : Plugin<Project> {
    override fun apply(project: Project) {
        project.pluginManager.apply(KobwebCorePlugin::class.java)
        project.applyKspPlugin()
        project.setKspMode(ProcessorMode.APP)

        // A Kobweb Server Plugin is one which is loaded by the Kobweb server when it starts up. It's a way for users to
        // configure their ktor server in ways that Kobweb does not currently expose.
        val kobwebServerPluginConfiguration = project.configurations.register("kobwebServerPlugin") {
            isCanBeConsumed = false
            isTransitive = false
        }

        val kobwebFolder = project.kobwebFolder
        val kobwebConf = with(KobwebConfFile(kobwebFolder)) {
            if (!path.exists()) {
                throw GradleException("Missing conf.yaml file from Kobweb folder. Did you delete it?")
            }
            content ?: throw GradleException("Failed to deserialize conf.yaml. See callstack for more detail.", deserializationException)
        }

        val kobwebBlock = project.kobwebBlock
        val bundlerSettings = BundlerSettingsBlock.createIn(kobwebBlock)
        val appBlock = kobwebBlock.createAppBlock(project.providers, kobwebFolder, kobwebConf, bundlerSettings)

        val env =
            project.findProperty("kobwebEnv")?.let { ServerEnvironment.valueOf(it.toString()) } ?: ServerEnvironment.DEV
        val runLayout = project.providers.gradleProperty("kobwebRunLayout")
            .map { SiteLayout.valueOf(it) }
            .orElse(SiteLayout.FULLSTACK)
        val exportLayout = project.providers.gradleProperty("kobwebExportLayout")
            .map { SiteLayout.valueOf(it) }
            .orElse(SiteLayout.FULLSTACK)

        project.extra["kobwebBuildTarget"] =
            project.findProperty("kobwebBuildTarget")?.let { BuildTarget.valueOf(it.toString()) }
                ?: if (env == ServerEnvironment.DEV) BuildTarget.DEBUG else BuildTarget.RELEASE
        val buildTarget = project.kobwebBuildTarget

        val kobwebGenSiteIndexTask = project.tasks.register<KobwebGenerateSiteIndexTask>(
            "kobwebGenSiteIndex", kobwebBlock.app, KobwebGenIndexConfInputs(kobwebConf), buildTarget
        )

        val kobwebCopySupplementalResourcesTask = project.tasks.register<KobwebCopySupplementalResourcesTask>(
            "kobwebCopySupplementalResources",
            kobwebBlock.app,
            kobwebGenSiteIndexTask.map { it.getGenIndexFile() }
        )
        val kobwebCopyWorkerJsOutputTask =
            project.tasks.register<KobwebCopyWorkerJsOutputTask>("kobwebCopyWorkerJsOutput", kobwebBlock.app)

        val kobwebCreateDevPublicFilesTask = project.tasks.register<KobwebCreatePublicDevFilesTask>(
            "kobwebCreateDevPublicFiles",
            kobwebBlock.app,
        )

        val kobwebUnpackServerJarTask = project.tasks.register<KobwebUnpackServerJarTask>("kobwebUnpackServerJar")
        val kobwebCreateServerScriptsTask = project.tasks
            .register<KobwebCreateServerScriptsTask>("kobwebCreateServerScripts") {
                siteLayout = exportLayout
            }

        val kobwebStartTask = run {
            val reuseServer = project.findProperty("kobwebReuseServer")?.toString()?.toBoolean() ?: true
            project.tasks.register<KobwebStartTask>(
                "kobwebStart",
                kobwebBlock.app.server.remoteDebugging,
                env,
                runLayout,
                kobwebBlock.app.server.systemProperties,
                reuseServer
            )
        }

        val kobwebSyncServerPluginJarsTask = project.tasks.register<Sync>("kobwebSyncServerPluginJars") {
            group = "kobweb"
            description = "Copy all Kobweb server plugin jars (if any) into the server's plugins directory"

            from(kobwebServerPluginConfiguration)
            into(project.projectDir.resolve(".kobweb/server/plugins"))
        }

        kobwebStartTask.configure {
            // Gradle does not consider changes to build logic when running in continuous mode:
            // https://docs.gradle.org/current/userguide/command_line_interface.html#sec:changes_to_build_logic_are_not_considered
            // So, we manually add files that affect build logic (build scripts) as inputs to `kobwebStart`,
            // which ensures that changing these files does in fact cause the build to re-execute in continuous mode.
            // NOTE: To ensure build scripts from kobweb library modules are also watched for changes, we add
            // build scripts from all modules as inputs. Users with many non-kobweb modules may choose to override this
            // value to exclude build scripts from unrelated modules.
            watchFiles.from(
                project.provider {
                    project.rootProject.allprojects
                        .map { it.buildFile }
                        .filter { it.exists() } // Gradle returns phantom build files for intermediate folders
                }
            )
            serverJar = kobwebUnpackServerJarTask.map { RegularFile { it.getServerJar() } }
            serverPluginsDir = kobwebSyncServerPluginJarsTask.map {
                project.objects.directoryProperty().apply { set(it.destinationDir) }.get()
            }
        }
        project.tasks.register<KobwebStopTask>("kobwebStop")

        val kobwebCleanSiteTask = project.tasks.register<KobwebTask>(
            "kobwebCleanSite",
            "Cleans all site artifacts generated by a previous export"
        )
        kobwebCleanSiteTask.configure {
            val traceConfig = kobwebBlock.app.export.traceConfig
            val projectRoot = projectLayout.projectDirectory.asFile
            doLast {
                traceConfig.orNull?.let { traceConfig ->
                    projectRoot.resolve(traceConfig.root.toFile()).deleteRecursively()
                }
                projectRoot.resolve(kobwebConf.server.files.prod.siteRoot).deleteRecursively()
            }
        }
        val kobwebCleanFolderTask = project.tasks.register<KobwebTask>(
            "kobwebCleanFolder",
            "Cleans all transient files that live in the .kobweb folder"
        )
        kobwebCleanFolderTask.configure {
            dependsOn(kobwebCleanSiteTask)
            doLast {
                projectLayout.projectDirectory.asFile
                    .resolve(kobwebFolder.path.resolve("server").toFile())
                    .deleteRecursively()
            }
        }

        val kobwebExportTask = project.tasks
            .register<KobwebExportTask>(
                "kobwebExport",
                appBlock.export,
                KobwebExportConfInputs(kobwebConf),
                exportLayout,
            )

        val kobwebListRoutesTask = project.tasks.register<KobwebListRoutesTask>("kobwebListRoutes")

        project.tasks.register<KobwebBrowserCacheIdTask>("kobwebBrowserCacheId") {
            browser = kobwebBlock.app.export.browser
        }

        // Tasks may include a project prefix (e.g. `site:kobwebStart`), so we compare just the base task name
        val isKobwebStartBuild = project.gradle.startParameter.taskNames
            .any { it.substringAfterLast(':') == kobwebStartTask.name }
        if (isKobwebStartBuild) {
            project.gradle.taskGraph.whenReady {
                // Register a listener only if a kobwebStart task from this project is part of the build.
                // If there are kobwebStart tasks from multiple projects, each will be tracked by its own listener.
                val startTask = allTasks.find { it.name == kobwebStartTask.name && it.project == project }
                    ?: return@whenReady
                val taskListenerService = project.gradle.sharedServices
                    .registerIfAbsent("kobweb-task-listener_${project.path}", KobwebTaskListener::class.java) {
                        parameters.kobwebStartTaskPath = startTask.path
                        parameters.kobwebFolderFile = kobwebFolder.path.toFile()
                    }
                buildEventsListenerRegistry.onTaskCompletion(taskListenerService)
            }
        }

        project.tasks.withType<KotlinWebpack>().configureHackWorkaroundSinceWebpackTaskIsBrokenInContinuousMode()
        project.buildTargets.withType<KotlinJsIrTarget>().configureEach {
            val jsTarget = JsTarget(this)

            // Beginning with Kotlin 2.1.0, the Kotlin Gradle plugin began using uncompressed klibs for
            // inter-project dependencies. This breaks our code responsible for detecting and extracting metadata from
            // kobweb library dependencies, as the required resources (e.g. `KOBWEB_METADATA_FRONTEND`) are not present
            // in non-packed klibs. Thus, we override this default and explicitly request packed klibs
            // NOTE: this is not necessary to do for the Jvm target as it is still using jars for its classpath.
            //
            // This is intended as a temporary workaround until we find a way to make unpacked klibs compatible with
            // kobweb libraries.
            // See also: https://youtrack.jetbrains.com/issue/KT-65285/Use-uncompressed-Klibs
            @OptIn(ExperimentalKotlinGradlePluginApi::class)
            run {
                listOf(jsTarget.compileClasspath, jsTarget.runtimeClasspath).forEach { configurationName ->
                    project.configurations.named(configurationName).configure {
                        attributes.attribute(KlibPackaging.ATTRIBUTE, project.objects.named(KlibPackaging.PACKED))
                    }
                }
            }

            project.setupKspJs(jsTarget, appBlock.cssPrefix)

            project.tasks.named<ProcessResources>(jsTarget.processResources) {
                inputs.property("kobweb.publicPath", kobwebBlock.publicPath)
                inputs.property("kobweb.genDir", kobwebBlock.app.genDir)
                // No one should define their own root `public/index.html` files anywhere in their resources.
                val generatedRoot = project.layout.buildDirectory.dir(kobwebBlock.app.genDir).get().asFile
                val projectDir = project.projectDir
                filesMatching("${kobwebBlock.publicPath.get()}/index.html") {
                    if (!file.isDescendantOf(generatedRoot)) {
                        throw GradleException(
                            "You are not supposed to define the root index file yourself. Kobweb provides its own. " +
                                "Use the `kobweb.app.index { ... }` block if you need to modify the generated index file. " +
                                "Problematic file: ${file.relativeToOrSelf(projectDir)}"
                        )
                    }
                }
            }

            val kobwebGenSiteEntryTask = project.tasks.register<KobwebGenerateSiteEntryTask>(
                "kobwebGenSiteEntry",
                appBlock,
                kobwebConf.site.basePath,
                buildTarget,
                KobwebGenSiteEntryConfInputs(kobwebConf),
            )

            val kobwebCacheAppFrontendDataTask = project.tasks.register<KobwebCacheAppFrontendDataTask>("kobwebCacheAppFrontendData") {
                appFrontendMetadataFile = project.kspFrontendFile(jsTarget)
                compileClasspath.from(project.configurations.named(jsTarget.compileClasspath))
                appDataFile = this.kobwebCacheFile("appData.json")
            }

            kobwebGenSiteEntryTask.configure {
                appDataFile = kobwebCacheAppFrontendDataTask.flatMap { it.appDataFile }
                dependencies = project.getTransitiveJsDependencyResults()
            }

            kobwebGenSiteIndexTask.configure {
                publicPath = kobwebBlock.publicPath
                compileClasspath.from(project.configurations.named(jsTarget.compileClasspath))
                val classpath = project.configurations.named(jsTarget.compileClasspath)
                trustedIconsArtifacts.from(
                    classpath.flatMap { it.incoming.artifacts.resolvedArtifacts }
                        .zip(classpath.flatMap { it.incoming.resolutionResult.rootComponent }) { artifacts, root ->
                            val trustedComponents = root.trustedIconsSources()
                            artifacts.filter { it.id.componentIdentifier in trustedComponents }.map { it.file }
                        }
                )
            }

            val jsRunTasks = listOf(jsTarget.browserDevelopmentRun, jsTarget.browserProductionRun)
            // Users should be using Kobweb tasks instead of the standard multiplatform tasks, but they
            // probably don't know that. We do our best to work even in those cases, but warn the user to prefer
            // the Kobweb commands instead.
            jsRunTasks.forEach { taskName ->
                project.tasks.namedOrNull(taskName)?.configure {
                    doFirst {
                        logger.error("With Kobweb, you should run `gradlew kobwebStart` instead. Some site behavior may not work.")
                    }
                }
            }

            // configure both kobwebCopySupplementalResourcesTask & kobwebCopyWorkerJsOutputTask
            project.tasks.withType<KobwebCopyTask>().configureEach {
                publicPath = kobwebBlock.publicPath
                runtimeClasspath.from(project.configurations.named(jsTarget.runtimeClasspath))
            }

            project.tasks.withType<KobwebCreatePublicDevFilesTask>().configureEach {
                appDataFile = kobwebCacheAppFrontendDataTask.flatMap { it.appDataFile }
                publicPath = kobwebBlock.publicPath
            }

            project.kspExcludedSources.from(kobwebGenSiteEntryTask)
            project.kotlin.sourceSets.named(jsTarget.mainSourceSet) {
                kotlin.srcDir(kobwebGenSiteEntryTask)
                resources.srcDir(kobwebCopySupplementalResourcesTask)
                resources.srcDir(kobwebCopyWorkerJsOutputTask)
                resources.srcDir(kobwebGenSiteIndexTask.flatMap { it.getGenResDir() })
                resources.srcDir(kobwebCreateDevPublicFilesTask)
            }

            // When exporting, both dev + production webpack actions are triggered - dev for the temporary server
            // that runs, and production for generating the final JS file for the site. However, these tasks share some
            // output directories (see https://youtrack.jetbrains.com/issue/KT-56305), so the following order
            // declaration is needed for gradle to be happy. Note also that we don't configure the task directly by its
            // name, as it may not yet exist (for some reason). Pending https://github.com/gradle/gradle/issues/16543,
            // we simply match it by its name amongst all tasks of its type.
            project.tasks
                .matching { it.name == jsTarget.compileProductionExecutableKotlin }
                .configureEach { mustRunAfter(kobwebStartTask) }

            // Kobweb applications expect bundlers to output their script file to
            // `build/kobweb/bundle/{dev,prod}/<name>.js` (where `<name>` is the JS target's module name). This choice
            // was made so that switching bundlers never requires a conf.yaml change.
            //
            // Before bundlers were pluggable, conf.yaml pointed at KGP's own webpack folder
            // (`build/kotlin-webpack/...`), and nearly every existing project still does. So when conf.yaml has such a
            // legacy path and the site still uses webpack, use that path, which is webpack's own output, unchanged.
            val moduleName = outputModuleName
            fun KobwebConf.scriptPath(mode: BundleMode) = when (mode) {
                BundleMode.DEV -> server.files.dev.script
                BundleMode.PROD -> server.files.prod.script
            }
            fun KobwebBundlerResolver.outputFile(mode: BundleMode): Provider<RegularFile> {
                val webpackResolver = when (mode) {
                    BundleMode.DEV -> WebpackBundlers.dev
                    BundleMode.PROD -> WebpackBundlers.prod
                }
                val scriptPath = kobwebConf.scriptPath(mode)
                // We spot a legacy path with a webpack substring as a heuristic. It should be good enough and avoids us
                // attempting to duplicate a full path that comes from KGP.
                return if (this === webpackResolver && "webpack" in scriptPath) {
                    project.provider { project.layout.projectDirectory.file(scriptPath) }
                } else {
                    val bundleDirName = mode.name.lowercase()
                    project.layout.buildDirectory.file(moduleName.map { "kobweb/bundle/$bundleDirName/$it.js" })
                }
            }

            // Memoized. Resolving may have Gradle side effects (like registering tasks) so should only happen once.
            val resolvedBundlers = mutableMapOf<BundleMode, KobwebBundler>()
            fun KobwebBundlerResolver.resolveBundler(mode: BundleMode): KobwebBundler =
                resolvedBundlers.getOrPut(mode) { resolve(KobwebBundlerContext(project, outputFile(mode))) }

            fun TaskContainer.registerBundleTasks(
                mode: BundleMode,
                targetResolver: Provider<KobwebBundlerResolver>,
            ): TaskProvider<KobwebVerifyBundleTask> {
                val modeName = mode.name.lowercase()

                val bundleTaskName = "kobweb${mode.toDisplayString()}AppBundle"
                val verifyTaskName = "kobwebVerify${mode.toDisplayString()}AppBundle"

                // A lifecycle task, so users have one name to run regardless of which bundler is configured
                val bundleTask = register(bundleTaskName) {
                    group = "kobweb"
                    description = "Bundles this site's JS for ${modeName}, using the configured bundler"
                    dependsOn(targetResolver.map { it.resolveBundler(mode).task })
                }
                return register<KobwebVerifyBundleTask>(verifyTaskName, KobwebVerifyBundleConfInputs(kobwebConf))
                    .apply {
                        configure {
                            dependsOn(bundleTask)
                            this.mode = mode
                            bundlerName = targetResolver.map { it.resolveBundler(mode).name }
                            bundlerScriptType = targetResolver.map { it.resolveBundler(mode).scriptType }
                            userScriptType = appBlock.index.scriptAttributes.getting("type")
                            bundleFile = targetResolver.flatMap { it.outputFile(mode) }
                            requireSourceMap = appBlock.export.includeSourceMap.map { it && mode == BundleMode.PROD }
                        }
                    }
            }
            val kobwebVerifyDevelopmentAppBundleTask = project.tasks.registerBundleTasks(
                BundleMode.DEV,
                appBlock.bundlersBlock.dev,
            )
            val kobwebVerifyProductionAppBundleTask = project.tasks.registerBundleTasks(
                BundleMode.PROD,
                appBlock.bundlersBlock.prod,
            )

            kobwebGenSiteIndexTask.configure {
                // Kobweb works by always using the dev bundler to create the page in the first place. If the prod
                // bundler ends up disagreeing on the script type (which could happen if using different bundler types
                // for dev and for prod), then the export step will fix the discrepancy after taking a snapshot.
                bundlerScriptType = appBlock.bundlersBlock.dev.map { it.resolveBundler(BundleMode.DEV).scriptType }
            }

            kobwebStartTask.configure {
                // PROD env uses files copied over into a site folder by the export task, so it doesn't need to trigger
                // much.
                if (env == ServerEnvironment.DEV) {
                    dependsOn(kobwebVerifyDevelopmentAppBundleTask)
                }
            }

            kobwebExportTask.configure {
                appFrontendDataFile = kobwebCacheAppFrontendDataTask.flatMap { it.appDataFile }
                publicPath = kobwebBlock.publicPath
                publicResources.from(kobwebBlock.publicPath.map { publicPath ->
                    project.getResourceSources(jsTarget).map { srcDirSet ->
                        srcDirSet.matching {
                            include("$publicPath/**")
                            // See: KobwebCreatePublicDevFilesTask
                            exclude("$publicPath/_kobweb/dev/**")
                        }
                    }
                })
                bundlerScriptType = appBlock.bundlersBlock.prod.map { it.resolveBundler(BundleMode.PROD).scriptType }
                userScriptType = appBlock.index.scriptAttributes.getting("type")
                // Exporting ALWAYS spins up a dev server, so that way it loads the files it needs from dev locations
                // before outputting them into a final prod folder.
                check(env == ServerEnvironment.DEV)

                dependsOn(kobwebCleanSiteTask)
                dependsOn(kobwebCreateServerScriptsTask)
                dependsOn(kobwebStartTask)
                dependsOn(kobwebVerifyProductionAppBundleTask)
            }

            kobwebListRoutesTask.configure {
                appDataFile = kobwebCacheAppFrontendDataTask.flatMap { it.appDataFile }
            }
        }
        project.buildTargets.withType<KotlinJvmTarget>().configureEach {
            val jvmTarget = JvmTarget(this)

            project.setupKspJvm(jvmTarget)

            // PROD env uses files copied over into a site folder by the export task, so it doesn't need to trigger
            // much.
            kobwebStartTask.configure {
                if (env == ServerEnvironment.DEV) {
                    // If this site has server routes, make sure we built the jar that our servers can load
                    project.tasks.namedOrNull(jvmTarget.jar)?.let { dependsOn(it) }
                }
            }

            val kobwebCacheAppBackendDataTask = project.tasks.register<KobwebCacheAppBackendDataTask>("kobwebCacheAppBackendData") {
                appBackendMetadataFile = project.kspBackendFile(jvmTarget)
                compileClasspath.from(project.configurations.named(jvmTarget.compileClasspath))
                appDataFile = this.kobwebCacheFile("appData.json")
            }

            val kobwebGenApisFactoryTask = project.tasks
                .register<KobwebGenerateApisFactoryTask>("kobwebGenApisFactory", kobwebBlock.app)

            // If a user adds "includeServer = true" but doesn't add a dependency on the API artifact, we want to give
            // them a clear message now; otherwise they'll get a cryptic compilation error later.
            val hasKobwebApiDepProvider =
                project.getJvmDependencyResults().hasDependencyNamed("com.varabyte.kobweb:kobweb-api")
            kobwebGenApisFactoryTask.configure {
                appDataFile = kobwebCacheAppBackendDataTask.flatMap { it.appDataFile }

                doFirst {
                    if (!hasKobwebApiDepProvider.get()) {
                        throw GradleException("e: A required jvm dependency for a Kobweb project with includeServer=true was not found. To fix, add `compileOnly(\"com.varabyte.kobweb:kobweb-api\")`, or `compileOnly(libs.kobweb.api)` if using the standard Kobweb template, to the `sourceSets.jvmMain.dependencies` block.")
                    }
                }
            }

            kobwebExportTask.configure {
                appBackendDataFile = kobwebCacheAppBackendDataTask.flatMap { it.appDataFile }
            }

            project.kspExcludedSources.from(kobwebGenApisFactoryTask)
            project.kotlin.sourceSets.named(jvmTarget.mainSourceSet) {
                kotlin.srcDir(kobwebGenApisFactoryTask)
            }
        }

        // Convenience task in case you quickly want to run all "kobwebGen..." tasks
        project.tasks.register("kobwebGenAll") {
            group = "kobweb"
            description = "Run all Kobweb code generation tasks"

            dependsOn(project.tasks.withType<KobwebGenerateTask>())
        }
    }
}

val Project.kobwebBuildTarget get() = project.extra["kobwebBuildTarget"] as BuildTarget

/**
 * The components in this dependency graph whose icon set metadata can add stylesheets to the site.
 *
 * Only Kobweb's own artifacts are trusted, i.e. those in the `com.varabyte` groups, which only we can publish to on Maven
 * Central. Checking the group (rather than, say, whether a component is a Maven module) also covers Kobweb's own
 * projects when a build includes Kobweb's source, as its playground does. Everyone else should add `<head>` elements
 * through their `kobweb { library { index { ... } } }` block instead, which users can see and opt out of.
 */
private fun ResolvedComponentResult.trustedIconsSources(): Set<ComponentIdentifier> {
    val visited = mutableSetOf<ComponentIdentifier>()
    val trusted = mutableSetOf<ComponentIdentifier>()
    val toVisit = ArrayDeque(listOf(this))
    while (toVisit.isNotEmpty()) {
        val component = toVisit.removeFirst()
        if (!visited.add(component.id)) continue
        val group = component.moduleVersion?.group
        if (group != null && (group == "com.varabyte" || group.startsWith("com.varabyte."))) trusted.add(component.id)
        component.dependencies.filterIsInstance<ResolvedDependencyResult>().forEach { toVisit.add(it.selected) }
    }
    return trusted
}
