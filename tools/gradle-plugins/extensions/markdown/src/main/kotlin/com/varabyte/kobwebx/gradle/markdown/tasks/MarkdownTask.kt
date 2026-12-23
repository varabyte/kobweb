package com.varabyte.kobwebx.gradle.markdown.tasks

import com.varabyte.kobweb.common.path.invariantSeparatorsPath
import com.varabyte.kobweb.common.text.suffixIfNot
import com.varabyte.kobweb.gradle.core.tasks.KobwebTask
import com.varabyte.kobweb.project.common.PackageName
import com.varabyte.kobweb.project.common.PackageShortcut
import com.varabyte.kobweb.project.common.toPath
import com.varabyte.kobwebx.gradle.markdown.MarkdownBlock
import com.varabyte.kobwebx.gradle.markdown.MarkdownFolder
import org.gradle.api.file.FileTreeElement
import org.gradle.api.file.RelativePath
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.Nested
import org.gradle.work.DisableCachingByDefault
import java.io.File
import java.nio.file.Path
import javax.inject.Inject
import kotlin.io.path.Path
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.relativeTo

@DisableCachingByDefault(because = "Base task; up to children to decide caching strategy for themselves.")
abstract class MarkdownTask @Inject constructor(
    @get:Internal protected val markdownBlock: MarkdownBlock,
    desc: String
) : KobwebTask(desc) {
    @get:Input
    abstract val pagesPackage: Property<String>

    @get:Input
    abstract val projectGroup: Property<Any>

    @get:Nested
    abstract val markdownFolders: ListProperty<MarkdownFolder>

    // Should only be called during the `execute` phase
    @get:Internal
    protected val pagesPath: Path get() {
        return PackageName(projectGroup.get().toString()).resolve(PackageShortcut(pagesPackage.get())).toPath()
    }

    /**
     * [MarkdownFolder.targetPackage] but resolved against [projectGroup] to ensure it is an absolute package.
     */
    protected val MarkdownFolder.resolvedTargetPackage: PackageName
        get() {
            return PackageName(projectGroup.get().toString()).resolve(PackageShortcut(targetPackage.get()))
        }

    protected fun Path.toRelativePagePath(): Path? {
        val pagesPath = Path(pagesPath.invariantSeparatorsPathString.suffixIfNot("/"))
        return if (this.startsWith(pagesPath)) {
            this.relativeTo(pagesPath)
        } else null
    }

    protected val FileTreeElement.rootDir: File
        get() {
            val absolutePath = file.absolutePath.invariantSeparatorsPath
            val relPath = relativePath.toPath().invariantSeparatorsPathString

            check(absolutePath.endsWith(relPath)) {
                "Relative path $relPath is not a suffix of absolute path $absolutePath"
            }

            return File(absolutePath.substring(0, absolutePath.length - relPath.length))
        }

    /** This file's name (without its extension) converted into a Kotlin identifier. */
    protected val File.kotlinName get(): String {
        val identifier = nameWithoutExtension
            .map { if (it.isLetterOrDigit() || it == '_') it else ' ' }
            .joinToString("")
            .split(' ')
            .joinToString("") { part -> part.replaceFirstChar { it.uppercase() } }
        check(identifier.isNotEmpty()) { "Cannot convert \"$name\" to a Kotlin name, all characters are invalid" }
        return if (identifier.first().isDigit()) "_$identifier" else identifier
    }

    protected val Path.kotlinName get(): String {
        return toFile().kotlinName
    }

    protected fun RelativePath.toPath(): Path {
        return Path(this.pathString)
    }

    /** Recursively delete the contents of this directory without deleting the directory itself. */
    protected fun File.clearDirectory() {
        deleteRecursively()
        mkdirs()
    }
}
