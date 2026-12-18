package com.varabyte.kobwebx.gradle.markdown.testutil

import com.varabyte.kobweb.gradle.core.util.Reporter
import kotlin.test.fail

/**
 * Records reports for a test to check, and fails the test on any kind of report it doesn't [allow].
 *
 * Unlike a reporter that throws on the first report, this one lets the render keep going, as the real Gradle task does.
 */
class RecordingReporter(private val allow: Allow) : Reporter {
    enum class Allow {
        ANY,
        WARNINGS_ONLY,
        ERRORS_ONLY,
    }

    val warnings: List<String>
        field = mutableListOf<String>()

    val errors: List<String>
        field = mutableListOf<String>()

    override fun warn(message: String) {
        if (allow == Allow.ERRORS_ONLY) fail("Unexpected warning: $message")
        warnings.add(message)
    }

    override fun error(message: String) {
        if (allow == Allow.WARNINGS_ONLY) fail("Unexpected error: $message")
        errors.add(message)
    }
}
