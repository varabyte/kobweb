package com.varabyte.kobweb.gradle.core.bundler

import com.varabyte.kobweb.gradle.core.extensions.BundlerSettingsBlock
import com.varabyte.kobweb.gradle.core.extensions.KobwebBlock
import org.gradle.api.GradleException
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.findByType

/**
 * A base class for plugins that add a bundler to Kobweb projects.
 *
 * It owns common logic that all bundlers need, such as failing in a project where bundlers are not needed.
 */
abstract class KobwebBundlerPlugin : Plugin<Project> {
    /** Sets up the bundler, called once this project is known to have a [BundlerSettingsBlock]. */
    protected abstract fun onApply(project: Project)

    final override fun apply(project: Project) {
        if (project.extensions.findByType<KobwebBlock>()?.extensions?.findByType<BundlerSettingsBlock>() == null) {
            // Gradle's error report names the plugin that failed
            throw GradleException(
                "e: This bundler plugin should only be applied AFTER the com.varabyte.kobweb.application OR com.varabyte.kobweb.worker plugins."
            )
        }
        onApply(project)
    }
}
