import org.jetbrains.kotlin.gradle.dsl.KotlinJvmExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask

// Require older Kotlin compatibility for Gradle plugins. Gradle runs their code on its own embedded Kotlin, so pin it to
// the oldest language level the supported Gradle versions can handle. Otherwise it could call stdlib APIs missing at
// runtime, use newer language features, or carry metadata that older build scripts can't read.
//
// Libraries the plugins depend on (e.g. kobweb-common) aren't pinned, the same as third-party ones like
// kotlinx-serialization. If one of them calls a stdlib API newer than what an older Gradle embeds, users can upgrade
// Gradle to work around it.

// This version is as low as KGP allows -- older values in the `KotlinVersion` enum are unsupported.
//
// To see how the version relates to Gradle (and vice versa), see also:
// - https://docs.gradle.org/current/userguide/compatibility.html#kotlin (Kotlin embedded by each Gradle version)
// - https://kotlinlang.org/docs/gradle-configure-project.html#apply-the-plugin (Gradle versions supported by each KGP)
//
// When changing this version, also update the Gradle version that `GradleCompatibilityTest` in `:integration-tests`
// builds with.
val gradleKotlinVersion = @Suppress("DEPRECATION") KotlinVersion.KOTLIN_2_2

pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
    configure<KotlinJvmExtension> {
        compilerOptions {
            languageVersion = gradleKotlinVersion
            apiVersion = gradleKotlinVersion
            // Suppress warning about deprecated language version
            freeCompilerArgs.add("-Xsuppress-version-warnings")
        }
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
