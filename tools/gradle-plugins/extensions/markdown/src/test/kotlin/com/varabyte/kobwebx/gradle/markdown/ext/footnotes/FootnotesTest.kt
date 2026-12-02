@file:Suppress("FunctionName")

package com.varabyte.kobwebx.gradle.markdown.ext.footnotes

import com.varabyte.kobwebx.gradle.markdown.MarkdownRenderFixture
import com.varabyte.kobwebx.gradle.markdown.assertContainsKotlin
import com.varabyte.kobwebx.gradle.markdown.handlers.conventions.FOOTNOTE_BACK_LINK_SYMBOL
import org.junit.Rule
import org.junit.Test

class FootnotesTest {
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
            configureFeatures = { footnotes.set(true) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("First")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-zebra") }) { org.jetbrains.compose.web.dom.A("#fn-zebra") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(" and second")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-apple") }) { org.jetbrains.compose.web.dom.A("#fn-apple") { org.jetbrains.compose.web.dom.Text("[2]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    org.jetbrains.compose.web.dom.Hr()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-zebra") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Zebra note ")
                                org.jetbrains.compose.web.dom.A("#fnref-zebra", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                            }
                        }
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-apple") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Apple note ")
                                org.jetbrains.compose.web.dom.A("#fnref-apple", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("$FOOTNOTE_BACK_LINK_SYMBOL") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `gives each repeated reference its own id and back link`() {
        val output = fixture.renderMarkdown(
            """
            One[^1] and two[^1].

            [^1]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("One")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-1") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(" and two")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-1-2") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    org.jetbrains.compose.web.dom.Hr()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Note ")
                                org.jetbrains.compose.web.dom.A("#fnref-1", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-1-2", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}"); org.jetbrains.compose.web.dom.Sup { org.jetbrains.compose.web.dom.Text("2") } }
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
            First[^a] and second[^b].

            [^a]: See also[^c]
            [^b]: Second note
            [^c]: Third note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("First")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-a") }) { org.jetbrains.compose.web.dom.A("#fn-a") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(" and second")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-b") }) { org.jetbrains.compose.web.dom.A("#fn-b") { org.jetbrains.compose.web.dom.Text("[2]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    org.jetbrains.compose.web.dom.Hr()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-a") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("See also")
                                org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-c") }) { org.jetbrains.compose.web.dom.A("#fn-c") { org.jetbrains.compose.web.dom.Text("[3]") } }
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-a", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                            }
                        }
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-b") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Second note ")
                                org.jetbrains.compose.web.dom.A("#fnref-b", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                            }
                        }
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-c") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Third note ")
                                org.jetbrains.compose.web.dom.A("#fnref-c", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `matches labels regardless of case`() {
        val output = fixture.renderMarkdown(
            """
            Text[^NOTE].

            [^note]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-note") }) { org.jetbrains.compose.web.dom.A("#fn-note") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    org.jetbrains.compose.web.dom.Hr()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-note") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Note ")
                                org.jetbrains.compose.web.dom.A("#fnref-note", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                            }
                        }
                    }
                }
            }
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
            configureFeatures = { footnotes.set(true) },
            defaultRoot = ".components.Root",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.Root {
                    org.jetbrains.compose.web.dom.P {
                        org.jetbrains.compose.web.dom.Text("Text")
                        org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-1") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("[1]") } }
                        org.jetbrains.compose.web.dom.Text(".")
                    }
                    org.jetbrains.compose.web.dom.P {
                        org.jetbrains.compose.web.dom.Text("After")
                    }
                    org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                        org.jetbrains.compose.web.dom.Hr()
                        org.jetbrains.compose.web.dom.Ol {
                            org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                                org.jetbrains.compose.web.dom.P {
                                    org.jetbrains.compose.web.dom.Text("Note ")
                                    org.jetbrains.compose.web.dom.A("#fnref-1", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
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
    fun `puts the back link inside the item when the definition ends in a list`() {
        val output = fixture.renderMarkdown(
            """
            Text[^1].

            [^1]: Note

                - item
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-1") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    org.jetbrains.compose.web.dom.Hr()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Note")
                            }
                            org.jetbrains.compose.web.dom.Ul {
                                org.jetbrains.compose.web.dom.Li {
                                    org.jetbrains.compose.web.dom.Text("item")
                                }
                            }
                            org.jetbrains.compose.web.dom.Text(" ")
                            org.jetbrains.compose.web.dom.A("#fnref-1", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `leaves out definitions nobody references`() {
        val output = fixture.renderMarkdown(
            """
            Plain text.

            [^unused]: Unused note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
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
    fun `keeps a reference without a definition as plain text`() {
        val output = fixture.renderMarkdown(
            "Text[^missing].",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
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
    fun `keeps an escaped reference as plain text`() {
        val output = fixture.renderMarkdown(
            """
            Text\[^1] and real[^1].

            [^1]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text[^1] and real")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-1") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    org.jetbrains.compose.web.dom.Hr()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Note ")
                                org.jetbrains.compose.web.dom.A("#fnref-1", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                            }
                        }
                    }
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
            configureFeatures = { footnotes.set(true) },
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

    @Test
    fun `links footnotes inside the same block call and lists them at the page end`() {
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
            configureFeatures = { footnotes.set(true) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.Box {
                    org.jetbrains.compose.web.dom.P {
                        org.jetbrains.compose.web.dom.Text("Inside")
                        org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-1") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("[1]") } }
                        org.jetbrains.compose.web.dom.Text(".")
                    }
                }
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("After")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    org.jetbrains.compose.web.dom.Hr()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Inner note ")
                                org.jetbrains.compose.web.dom.A("#fnref-1", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `keeps a reference without a definition inside a block call as plain text`() {
        val output = fixture.renderMarkdown(
            """
            {{{ .components.Box
            Inside[^missing].
            }}}
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.Box {
                    org.jetbrains.compose.web.dom.P {
                        org.jetbrains.compose.web.dom.Text("Inside[^missing].")
                    }
                }
            }
            """
        )
    }

    @Test
    fun `uses the Silk link when Silk is available`() {
        val output = fixture.renderMarkdown(
            """
            Text[^1].

            [^1]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
            configureHandlers = { useSilk.set(true) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-1") }) { com.varabyte.kobweb.silk.components.navigation.Link("#fn-1") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    com.varabyte.kobweb.silk.components.layout.HorizontalDivider()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Note ")
                                com.varabyte.kobweb.silk.components.navigation.Link("#fnref-1") { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `back link content can be custom text`() {
        val output = fixture.renderMarkdown(
            """
            Text[^1].

            [^1]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
            configureHandlers = { footnoteBackReference.set { backReference -> "org.jetbrains.compose.web.dom.A(\"#${backReference.referenceId}\") { org.jetbrains.compose.web.dom.Text(\"Back\") }" } },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-1") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    org.jetbrains.compose.web.dom.Hr()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Note ")
                                org.jetbrains.compose.web.dom.A("#fnref-1") { org.jetbrains.compose.web.dom.Text("Back") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `back link content can be an icon`() {
        val output = fixture.renderMarkdown(
            """
            Text[^1].

            [^1]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
            configureHandlers = {
                useSilk.set(true)
                footnoteBackReference.set { backReference -> "com.varabyte.kobweb.silk.components.navigation.Link(\"#${backReference.referenceId}\") { com.varabyte.kobweb.silk.components.icons.fa.FaArrowTurnUp() }" }
            },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-1") }) { com.varabyte.kobweb.silk.components.navigation.Link("#fn-1") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    com.varabyte.kobweb.silk.components.layout.HorizontalDivider()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Note ")
                                com.varabyte.kobweb.silk.components.navigation.Link("#fnref-1") { com.varabyte.kobweb.silk.components.icons.fa.FaArrowTurnUp() }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `back link content can tell repeated references apart`() {
        val output = fixture.renderMarkdown(
            """
            One[^1] and two[^1].

            [^1]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
            configureHandlers = {
                footnoteBackReference.set { backReference -> "org.jetbrains.compose.web.dom.A(\"#${backReference.referenceId}\") { org.jetbrains.compose.web.dom.Text(\"Back ${backReference.occurrence}\") }" }
            },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("One")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-1") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(" and two")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-1-2") }) { org.jetbrains.compose.web.dom.A("#fn-1") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    org.jetbrains.compose.web.dom.Hr()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Note ")
                                org.jetbrains.compose.web.dom.A("#fnref-1") { org.jetbrains.compose.web.dom.Text("Back 1") }
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-1-2") { org.jetbrains.compose.web.dom.Text("Back 2") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `keeps reference ids unique when a repeated label looks like another label`() {
        val output = fixture.renderMarkdown(
            """
            One[^a], two[^a] and three[^a-2].

            [^a]: First note
            [^a-2]: Second note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("One")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-a") }) { org.jetbrains.compose.web.dom.A("#fn-a") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(", two")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-a-2") }) { org.jetbrains.compose.web.dom.A("#fn-a") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(" and three")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-a-2-2") }) { org.jetbrains.compose.web.dom.A("#fn-a-2") { org.jetbrains.compose.web.dom.Text("[2]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    org.jetbrains.compose.web.dom.Hr()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-a") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("First note ")
                                org.jetbrains.compose.web.dom.A("#fnref-a", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                                org.jetbrains.compose.web.dom.Text(" ")
                                org.jetbrains.compose.web.dom.A("#fnref-a-2", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}"); org.jetbrains.compose.web.dom.Sup { org.jetbrains.compose.web.dom.Text("2") } }
                            }
                        }
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-a-2") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Second note ")
                                org.jetbrains.compose.web.dom.A("#fnref-a-2-2", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `keeps heading ids and suffixes footnote ids that clash with them`() {
        val output = fixture.renderMarkdown(
            """
            # Fn a

            # Fnref a

            Text[^a].

            [^a]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.H1(attrs = { id("fn-a") }) {
                    org.jetbrains.compose.web.dom.Text("Fn a")
                }
                org.jetbrains.compose.web.dom.H1(attrs = { id("fnref-a") }) {
                    org.jetbrains.compose.web.dom.Text("Fnref a")
                }
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-a-2") }) { org.jetbrains.compose.web.dom.A("#fn-a-2") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    org.jetbrains.compose.web.dom.Hr()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-a-2") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Note ")
                                org.jetbrains.compose.web.dom.A("#fnref-a-2", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("${FOOTNOTE_BACK_LINK_SYMBOL}") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `escapes custom ids that contain Kotlin string characters`() {
        val output = fixture.renderMarkdown(
            """
            Text[^1].

            [^1]: Note
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { footnotes.set(true) },
            configureHandlers = {
                idGenerator.set { text -> text.replace(':', '-') + $$"$\"\\" }
            },
        )

        output.assertContainsKotlin(
            $$"""
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Text")
                    org.jetbrains.compose.web.dom.Sup(attrs = { id("fnref-1${'$'}\"\\") }) { org.jetbrains.compose.web.dom.A("#fn-1${'$'}\"\\") { org.jetbrains.compose.web.dom.Text("[1]") } }
                    org.jetbrains.compose.web.dom.Text(".")
                }
                org.jetbrains.compose.web.dom.Section(attrs = { classes("footnotes"); attr("data-footnotes", "") }) {
                    org.jetbrains.compose.web.dom.Hr()
                    org.jetbrains.compose.web.dom.Ol {
                        org.jetbrains.compose.web.dom.Li(attrs = { id("fn-1${'$'}\"\\") }) {
                            org.jetbrains.compose.web.dom.P {
                                org.jetbrains.compose.web.dom.Text("Note ")
                                org.jetbrains.compose.web.dom.A("#fnref-1${'$'}\"\\", attrs = { classes("footnote-backref"); attr("aria-label", "Back to content") }) { org.jetbrains.compose.web.dom.Text("$${FOOTNOTE_BACK_LINK_SYMBOL}") }
                            }
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `does not render footnotes when the feature is off`() {
        val output = fixture.renderMarkdown(
            """
            Text[^1].

            [^1]: Note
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
