@file:Suppress("FunctionName")

package com.varabyte.kobwebx.gradle.markdown.ext.footnotes

import com.varabyte.kobweb.gradle.core.util.Reporter
import com.varabyte.kobwebx.gradle.markdown.MarkdownRenderFixture
import com.varabyte.kobwebx.gradle.markdown.assertContainsKotlin
import com.varabyte.truthish.assertThat
import com.varabyte.truthish.assertions.containsExactly
import org.junit.Rule
import org.junit.Test
import kotlin.test.fail

class FootnotesTest {
    /** Collects warnings for a test to check, and fails the test on any error. */
    private class CollectWarningsReporter : Reporter {
        val warnings: List<String>
            field = mutableListOf<String>()

        override fun error(message: String) = fail(message)
        override fun warn(message: String) {
            warnings.add(message)
        }
    }

    @get:Rule
    val fixture = MarkdownRenderFixture()

    @Test
    fun `numbers footnotes in order of first reference`() {
        val output = fixture.renderMarkdown(
            """
            First[^zebra] and second[^apple].

            [^apple]: Apple note
            [^zebra]: Zebra note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("First")
                    org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-zebra") }) { org.jetbrains.compose.web.dom.A("#fn-zebra") { org.jetbrains.compose.web.dom.Text("1") } }
                    org.jetbrains.compose.web.dom.Text(" and second")
                    org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-apple") }) { org.jetbrains.compose.web.dom.A("#fn-apple") { org.jetbrains.compose.web.dom.Text("2") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes") }) {
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-zebra") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Zebra note")
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-zebra", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 1") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E") }
                            }
                        }
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-apple") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Apple note")
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-apple", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 2") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `gives each repeated reference its own id`() {
        val output = fixture.renderMarkdown(
            """
            One[^note], two[^note].

            [^note]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("One")
                    org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-note") }) { org.jetbrains.compose.web.dom.A("#fn-note") { org.jetbrains.compose.web.dom.Text("1") } }
                    org.jetbrains.compose.web.dom.Text(", two")
                    org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-note-2") }) { org.jetbrains.compose.web.dom.A("#fn-note") { org.jetbrains.compose.web.dom.Text("1") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes") }) {
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-note") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Note")
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-note", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 1") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E") }
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-note-2", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 1-2") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E"); org.jetbrains.compose.web.dom.Sup { org.jetbrains.compose.web.dom.Text("2") } }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `numbers references inside definitions after the page references`() {
        val output = fixture.renderMarkdown(
            """
            First[^a].

            [^a]: See also[^c]

            And second[^b].

            [^b]: Second note
            [^c]: Third note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("First")
                    org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-a") }) { org.jetbrains.compose.web.dom.A("#fn-a") { org.jetbrains.compose.web.dom.Text("1") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("And second")
                    org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-b") }) { org.jetbrains.compose.web.dom.A("#fn-b") { org.jetbrains.compose.web.dom.Text("2") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes") }) {
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-a") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("See also")
                                org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-c") }) { org.jetbrains.compose.web.dom.A("#fn-c") { org.jetbrains.compose.web.dom.Text("3") } }
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-a", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 1") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E") }
                            }
                        }
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-b") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Second note")
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-b", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 2") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E") }
                            }
                        }
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-c") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Third note")
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-c", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 3") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `uses the definition label for ids even when a reference differs in case`() {
        val output = fixture.renderMarkdown(
            """
            Text[^NOTE].

            [^Note]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            // Keep the label's case, so the test can see which label the IDs came from
            configureHandlers = { idGenerator.set { it } },
        )

        output.assertContainsKotlin(
            """
            org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-Note") }) { org.jetbrains.compose.web.dom.A("#fn-Note") { org.jetbrains.compose.web.dom.Text("1") } }
            """
        )
        output.assertContainsKotlin(
            """
            org.jetbrains.compose.web.dom.Li(attrs = { id("fn-Note") }) {
            """
        )
    }

    @Test
    fun `generates ids from labels with the id generator`() {
        val output = fixture.renderMarkdown(
            """
            Text[^My_Note].

            [^My_Note]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-my-note") }) { org.jetbrains.compose.web.dom.A("#fn-my-note") { org.jetbrains.compose.web.dom.Text("1") } }
            """
        )
        output.assertContainsKotlin(
            """
            org.jetbrains.compose.web.dom.Li(attrs = { id("fn-my-note") }) {
            """
        )
    }

    @Test
    fun `keeps footnote ids unique when they clash with heading ids`() {
        val output = fixture.renderMarkdown(
            """
            # Fn Note

            Text[^note].

            # Fnref Note

            [^note]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.H1(attrs = { id("fn-note") }) {
                    org.jetbrains.compose.web.dom.Text("Fn Note")
                }
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text")
                    org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-note") }) { org.jetbrains.compose.web.dom.A("#fn-note-2") { org.jetbrains.compose.web.dom.Text("1") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.H1(attrs = { id("fnref-note-2") }) {
                    org.jetbrains.compose.web.dom.Text("Fnref Note")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes") }) {
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-note-2") }) {
            """
        )
    }

    @Test
    fun `puts the footnote list inside the default root`() {
        val output = fixture.renderMarkdown(
            """
            Text[^1].

            [^1]: Note

            After
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            defaultRoot = ".components.Root",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.Root {
                    org.jetbrains.compose.web.dom.P {
                        org.jetbrains.compose.web.dom.Text("Text")
                        org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-1") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("1") } }
                        org.jetbrains.compose.web.dom.Text(".")
                    }
                    org.jetbrains.compose.web.dom.P {
                        org.jetbrains.compose.web.dom.Text("After")
                    }
                    org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes") }) {
                        org.jetbrains.compose.web.dom.Ol {
                            org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                                org.jetbrains.compose.web.dom.P {
                                    org.jetbrains.compose.web.dom.Text("Note")
                                    org.jetbrains.compose.web.dom.Text(" ")
                                    org.jetbrains.compose.web.dom.A("#fnref-1", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 1") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E") }
                                }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `lists footnotes referenced inside a block call at the page end`() {
        val output = fixture.renderMarkdown(
            """
            {{{ .components.Box
            Inside[^1].

            [^1]: Inner note
            }}}

            After
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.Box {
                    org.jetbrains.compose.web.dom.P {
                        org.jetbrains.compose.web.dom.Text("Inside")
                        org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-1") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("1") } }
                        org.jetbrains.compose.web.dom.Text(".")
                    }
                }
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("After")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes") }) {
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Inner note")
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-1", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 1") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `resolves a reference outside a kobweb call to a definition inside it`() {
        val output = fixture.renderMarkdown(
            """
            {{{ .components.Box
            [^1]: Inner note
            }}}

            Outside[^1].
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.Box {
                }
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Outside")
                    org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-1") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("1") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes") }) {
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Inner note")
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-1", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 1") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `resolves a reference inside a kobweb call to a definition outside it`() {
        val output = fixture.renderMarkdown(
            """
            {{{ .components.Box
            Inside[^1].
            }}}

            [^1]: Outer note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.Box {
                    org.jetbrains.compose.web.dom.P {
                        org.jetbrains.compose.web.dom.Text("Inside")
                        org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-1") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("1") } }
                        org.jetbrains.compose.web.dom.Text(".")
                    }
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes") }) {
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Outer note")
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-1", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 1") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `back links insert a new paragraph if necessary`() {
        // Normally a back link is appended to the end of the definition's last paragraph, so it sits on the same line
        // as the text. But a definition can end with something else, like a list, and it doesn't make sense to simply
        // append the back link in that case, so the code inserts a new paragraph instead.
        val output = fixture.renderMarkdown(
            """
            Text[^list].

            [^list]: Items:

                * One
                * Two
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text")
                    org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-list") }) { org.jetbrains.compose.web.dom.A("#fn-list") { org.jetbrains.compose.web.dom.Text("1") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes") }) {
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-list") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Items:")
                            }
                            org.jetbrains.compose.web.dom.Ul {
                                org.jetbrains.compose.web.dom.Li {
                                    org.jetbrains.compose.web.dom.Text("One")
                                }
                                org.jetbrains.compose.web.dom.Li {
                                    org.jetbrains.compose.web.dom.Text("Two")
                                }
                            }
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.A("#fnref-list", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 1") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `leaves out definitions nobody references`() {
        // Also warns as a side effect
        val reporter = CollectWarningsReporter()
        val output = fixture.renderMarkdown(
            """
            Plain text.

            [^unused]: Unused note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            reporter = reporter,
        )

        assertThat(reporter.warnings).containsExactly(
            "Hello.md:3:1 Footnote `[^unused]` is left out because no text on the page references it."
        )
        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Plain text.")
                }
            }
            """
        )
    }

    @Test
    fun `warns about definitions only referenced by other unreferenced definitions`() {
        val reporter = CollectWarningsReporter()
        val output = fixture.renderMarkdown(
            """
            Plain text.

            [^a]: See also[^b]
            [^b]: Only cited by a
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            reporter = reporter,
        )

        assertThat(reporter.warnings).containsExactly(
            "Hello.md:3:1 Footnote `[^a]` is left out because no text on the page references it.",
            "Hello.md:4:1 Footnote `[^b]` is left out because no text on the page references it.",
        )
        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Plain text.")
                }
            }
            """
        )
    }

    @Test
    fun `leaves out duplicate definitions`() {
        // Also warns as a side effect
        val reporter = CollectWarningsReporter()
        val output = fixture.renderMarkdown(
            """
            Text[^note].

            [^note]: First note
            [^NOTE]: Second note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            reporter = reporter,
        )

        assertThat(reporter.warnings).containsExactly(
            "Hello.md:4:1 Footnote `[^NOTE]` is defined more than once, so only the first definition is used."
        )
        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text")
                    org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-note") }) { org.jetbrains.compose.web.dom.A("#fn-note") { org.jetbrains.compose.web.dom.Text("1") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes") }) {
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-note") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("First note")
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-note", attrs = { classes("footnote-backref"); attr("aria-label", "Back to reference 1") }) { org.jetbrains.compose.web.dom.Text("↩\uFE0E") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `keeps a reference without a definition as plain text`() {
        val output = fixture.renderMarkdown(
            "Text[^missing].",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text[^missing].")
                }
            }
            """
        )
    }

    @Test
    fun `does not treat ordinary links as footnotes`() {
        val output = fixture.renderMarkdown(
            """
            An [inline](https://example.com) link, a [reference][id] link and [^caret](https://example.org).

            [id]: https://example.net
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("An ")
                    org.jetbrains.compose.web.dom.A("https://example.com") {
                        org.jetbrains.compose.web.dom.Text("inline")
                    }
                    org.jetbrains.compose.web.dom.Text(" link, a ")
                    org.jetbrains.compose.web.dom.A("https://example.net") {
                        org.jetbrains.compose.web.dom.Text("reference")
                    }
                    org.jetbrains.compose.web.dom.Text(" link and ")
                    org.jetbrains.compose.web.dom.A("https://example.org") {
                        org.jetbrains.compose.web.dom.Text("^caret")
                    }
                    org.jetbrains.compose.web.dom.Text(".")
                }
            }
            """
        )
    }

    // A user's `link` override should apply to footnote links too, not only to Markdown links
    @Test
    fun `renders the reference link with the link handler`() {
        val output = fixture.renderMarkdown(
            """
            Text[^1].

            [^1]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureHandlers = { link.set { link -> "com.example.MyLink(\"${link.destination}\")" } },
        )

        output.assertContainsKotlin(
            """
            org.jetbrains.compose.web.dom.Sup(attrs = { classes("footnote-ref"); id("fnref-1") }) { com.example.MyLink("#fn-1") { org.jetbrains.compose.web.dom.Text("1") } }
            """
        )
    }

    @Test
    fun `custom handlers can share footnote ids`() {
        val output = fixture.renderMarkdown(
            """
            Text[^note].

            [^note]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureHandlers = {
                footnoteReference.set { reference ->
                    "org.example.FootnoteLink(\"#${footnoteIds.definitionId(reference.label)}\")"
                }
                footnoteDefinition.set { definition ->
                    "org.example.Footnote(id = \"${footnoteIds.definitionId(definition.label)}\")"
                }
            },
        )

        output.assertContainsKotlin(
            """
            org.example.FootnoteLink("#fn-note")
            """
        )
        output.assertContainsKotlin(
            """
            org.example.Footnote(id = "fn-note") {
            """
        )
    }

    @Test
    fun `treats footnote syntax as an ordinary link reference when the feature is off`() {
        val output = fixture.renderMarkdown(
            """
            Text[^1].

            [^1]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(false) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text")
                    org.jetbrains.compose.web.dom.A("Note") {
                        org.jetbrains.compose.web.dom.Text("^1")
                    }
                    org.jetbrains.compose.web.dom.Text(".")
                }
            }
            """
        )
    }
}
