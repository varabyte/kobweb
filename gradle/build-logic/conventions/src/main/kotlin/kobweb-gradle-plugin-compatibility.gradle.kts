import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.KotlinCommonCompilerOptions
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.dsl.ReturnValueCheckerMode
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

// Require older Kotlin compatibility for any module whose code Gradle loads, meaning Gradle plugins and the libraries
// they depend on. Gradle runs that code on its own embedded Kotlin, so pin it to the oldest language level the
// supported Gradle versions can handle. Otherwise it could call stdlib APIs missing at runtime, use newer language
// features, or carry metadata that older build scripts can't read.

// This version is as low as KGP allows -- older values in the `KotlinVersion` enum are unsupported.
//
// To see how the version relates to Gradle (and vice versa), see also:
// - https://docs.gradle.org/current/userguide/compatibility.html#kotlin (Kotlin embedded by each Gradle version)
// - https://kotlinlang.org/docs/gradle-configure-project.html#apply-the-plugin (Gradle versions supported by each KGP)
//
// When changing this version, also update the Gradle version that `GradleCompatibilityTest` in `:integration-tests`
// builds with.
val gradleKotlinVersion = @Suppress("DEPRECATION") KotlinVersion.KOTLIN_2_2

fun KotlinCommonCompilerOptions.pinToGradleKotlin() {
    languageVersion = gradleKotlinVersion
    apiVersion = gradleKotlinVersion
    // Suppress warning about deprecated language version
    freeCompilerArgs.add("-Xsuppress-version-warnings")
}

// The return value checker and its `@IgnorableReturnValue` opt-out need Kotlin 2.3. Left on below that, the checker
// would still mark this module's API as must-use, warning callers about every ignored result, with no way to opt out.
// Once the pin reaches 2.3, the checker comes back on, and its warnings point at the builder methods (e.g. in
// `FrontMatterElement`) that should get `@IgnorableReturnValue` again. We should delete this variable at that time.
val disableReturnValueChecker = gradleKotlinVersion < KotlinVersion.KOTLIN_2_3

@OptIn(ExperimentalKotlinGradlePluginApi::class)
pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
    configure<KotlinJvmExtension> {
        compilerOptions { pinToGradleKotlin() }
        if (disableReturnValueChecker) returnValueCheckerMode = ReturnValueCheckerMode.Disabled
    }
}
@OptIn(ExperimentalKotlinGradlePluginApi::class)
pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
    configure<KotlinMultiplatformExtension> {
        compilerOptions { pinToGradleKotlin() }
        if (disableReturnValueChecker) returnValueCheckerMode = ReturnValueCheckerMode.Disabled
    }
}

// Tests never run inside Gradle, so they don't need to constrain their Kotlin version and can use the latest language
// features.
tasks.withType<KotlinCompilationTask<*>>().configureEach {
    if (name.startsWith("compileTest")) {
        compilerOptions {
            languageVersion = KotlinVersion.DEFAULT
            apiVersion = KotlinVersion.DEFAULT
        }
    }
}
