import org.gradle.api.plugins.JavaPlugin.API_ELEMENTS_CONFIGURATION_NAME
import org.jetbrains.kotlin.assignment.plugin.gradle.AssignmentExtension
import org.jetbrains.kotlin.assignment.plugin.gradle.AssignmentSubplugin
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion
import org.jetbrains.kotlin.gradle.targets.jvm.KotlinJvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.jetbrains.kotlin.samWithReceiver.gradle.SamWithReceiverExtension
import org.jetbrains.kotlin.samWithReceiver.gradle.SamWithReceiverGradleSubplugin

repositories {
    mavenCentral()
    google()
}

// Require Java 11 for a few APIs. A very important one is ProcessHandle, used for detecting if a
// server is running in a cross-platform way.
val jvmTarget = JvmTarget.JVM_11
tasks.withType<JavaCompile>().configureEach {
    sourceCompatibility = jvmTarget.target
    targetCompatibility = jvmTarget.target
}

tasks.withType<KotlinCompile>().configureEach {
    compilerOptions.jvmTarget.set(jvmTarget)
}

fun ListProperty<String>.addCommonKobwebArgs() {
    add("-Xreturn-value-checker=full")
}

// Set jdk-release for all JVM compilation targets.
// See also: https://jakewharton.com/kotlins-jdk-release-compatibility-flag/
// (Short version: resolves ambiguity Kotlin extension methods and new methods added into more recent JDKs)
fun ListProperty<String>.addJvmOnlyKobwebArgs() {
    add("-Xjdk-release=${jvmTarget.target}")
}

pluginManager.withPlugin("org.jetbrains.kotlin.multiplatform") {
    configure<KotlinMultiplatformExtension> {
        compilerOptions.freeCompilerArgs.addCommonKobwebArgs()
        targets.withType<KotlinJvmTarget>().configureEach {
            compilerOptions.freeCompilerArgs.addJvmOnlyKobwebArgs()
        }
    }
}

pluginManager.withPlugin("org.jetbrains.kotlin.jvm") {
    configure<KotlinJvmExtension> {
        compilerOptions.freeCompilerArgs.addCommonKobwebArgs()
        compilerOptions.freeCompilerArgs.addJvmOnlyKobwebArgs()
    }
}

// Configure the Kobweb Gradle plugins explicitly instead of using `kotlin-dsl` to avoid version conflicts
// See also: https://mbonnin.net/2025-07-10_the_case_against_kotlin_dsl/
pluginManager.withPlugin("java-gradle-plugin") {
    pluginManager.apply(SamWithReceiverGradleSubplugin::class)
    configure<SamWithReceiverExtension> {
        annotation(HasImplicitReceiver::class.qualifiedName!!)
    }
    pluginManager.apply(AssignmentSubplugin::class)
    configure<AssignmentExtension> {
        annotation(SupportsKotlinAssignmentOverloading::class.qualifiedName!!)
    }
    configure<KotlinJvmExtension> {
        compilerOptions {
            // Pin to the oldest supported language level to ensure compatibility with older Gradle versions.
            // https://docs.gradle.org/current/userguide/compatibility.html#kotlin
            val target = @Suppress("DEPRECATION") KotlinVersion.KOTLIN_2_0
            languageVersion = target
            apiVersion = target
            // Suppress warning about deprecated language version
            freeCompilerArgs.add("-Xsuppress-version-warnings")
        }
    }
    // Tests never ship to Gradle, so they don't need the pin above and can use the latest language features
    tasks.withType<KotlinCompile>().configureEach {
        if (name == "compileTestKotlin") {
            compilerOptions {
                languageVersion = KotlinVersion.DEFAULT
                apiVersion = KotlinVersion.DEFAULT
            }
        }
    }
    // Set minimum supported Gradle version
    configurations.named(API_ELEMENTS_CONFIGURATION_NAME) {
        attributes.attribute(GradlePluginApiVersion.GRADLE_PLUGIN_API_VERSION_ATTRIBUTE, objects.named("8.3"))
    }
}
