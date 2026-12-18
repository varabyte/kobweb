@file:Suppress("FunctionName")

package com.varabyte.kobwebx.gradle.markdown.handlers

import com.varabyte.kobwebx.gradle.markdown.testutil.MarkdownRenderFixture
import com.varabyte.kobwebx.gradle.markdown.testutil.RecordingReporter
import com.varabyte.kobwebx.gradle.markdown.testutil.RecordingReporter.Allow
import com.varabyte.kobwebx.gradle.markdown.testutil.TRIPLE_QUOTE
import com.varabyte.kobwebx.gradle.markdown.testutil.assertContainsKotlin
import com.varabyte.truthish.*
import com.varabyte.truthish.assertions.*
import org.junit.Rule
import org.junit.Test

class HtmlHandlersTest {
    @get:Rule
    val fixture = MarkdownRenderFixture()

    // Handler under test: html
    @Test
    fun `renders html block with nested elements and attributes`() {
        val output = fixture.renderMarkdown(
            """
            <div class="note">
            <p>Hi <b>there</b></p>
            </div>
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            $$"""
            fun Hello() {
                com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("div", attrs = {attr("class", "note")}) {
                    com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("p") {
                        org.jetbrains.compose.web.dom.Text($${TRIPLE_QUOTE}Hi $${TRIPLE_QUOTE})
                        com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("b") {
                            org.jetbrains.compose.web.dom.Text($${TRIPLE_QUOTE}there$${TRIPLE_QUOTE})
                        }
                    }
                }
            }
            """
        )
    }

    // Handler under test: html
    @Test
    fun `escapes text inside html block and drops its leading newline`() {
        val output = fixture.renderMarkdown(
            $$"""
            <pre>
            price: $5 $${TRIPLE_QUOTE}
            </pre>
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            $$"""
            fun Hello() {
                com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("pre") {
                    org.jetbrains.compose.web.dom.Text($${TRIPLE_QUOTE}price: ${'$'}5 ${"\"\"\""}
            $${TRIPLE_QUOTE})
                }
            }
            """
        )
    }

    // Handler under test: html
    @Test
    fun `renders html block element without children`() {
        val output = fixture.renderMarkdown(
            """<img src="a.png">""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("img", attrs = {attr("src", "a.png")})
            }
            """
        )
    }

    // Handler under test: html
    @Test
    fun `renders sibling html block elements on separate lines`() {
        val output = fixture.renderMarkdown(
            """<div></div><div></div>""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("div")
                com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("div")
            }
            """
        )
    }

    // Handler under test: html
    @Test
    fun `escapes html attribute values`() {
        val output = fixture.renderMarkdown(
            $$"""<div title='say "hi" $5'></div>""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            $$"""
            fun Hello() {
                com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("div", attrs = {attr("title", "say \"hi\" ${'$'}5")})
            }
            """
        )
    }

    // Handlers under test: inlineTag, rawTag
    @Test
    fun `renders inline html tag around its content`() {
        val output = fixture.renderMarkdown(
            """Hello <span id="x">there</span>!""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Hello ")
                    com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("span", attrs = {attr("id", "x")}) {
                        org.jetbrains.compose.web.dom.Text("there")
                    }
                    org.jetbrains.compose.web.dom.Text("!")
                }
            }
            """
        )
    }

    // Handlers under test: inlineTag, rawTag
    @Test
    fun `renders inline void and self-closing tags without content`() {
        val output = fixture.renderMarkdown(
            """a<br>b<img src="a.png"/>c""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("a")
                    com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("br", attrs = {})
                    org.jetbrains.compose.web.dom.Text("b")
                    com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("img", attrs = {attr("src", "a.png")})
                    org.jetbrains.compose.web.dom.Text("c")
                }
            }
            """
        )
    }

    // Handlers under test: inlineTag, rawTag
    @Test
    fun `renders inline void tags with attributes without content`() {
        val output = fixture.renderMarkdown(
            """a<img src="a.png">b<input type="checkbox">c""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("a")
                    com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("img", attrs = {attr("src", "a.png")})
                    org.jetbrains.compose.web.dom.Text("b")
                    com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("input", attrs = {attr("type", "checkbox")})
                    org.jetbrains.compose.web.dom.Text("c")
                }
            }
            """
        )
    }

    // Handler under test: inlineTag
    @Test
    fun `renders nested inline tags with the same name`() {
        val output = fixture.renderMarkdown(
            """<span>a<span>b</span>c</span>""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("span", attrs = {}) {
                        org.jetbrains.compose.web.dom.Text("a")
                        com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("span", attrs = {}) {
                            org.jetbrains.compose.web.dom.Text("b")
                        }
                        org.jetbrains.compose.web.dom.Text("c")
                    }
                }
            }
            """
        )
    }

    // Handler under test: inlineTag
    @Test
    fun `reports inline tag that is never closed and renders it empty`() {
        val reporter = RecordingReporter(Allow.ERRORS_ONLY)
        val output = fixture.renderMarkdown(
            """This is <span class="hint">important.""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            reporter = reporter,
        )

        assertThat(reporter.errors).containsExactly(
            """Hello.md:1:9 Inline HTML tag `<span class="hint">` isn't closed within its paragraph"""
        )
        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("This is ")
                    com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("span", attrs = {attr("class", "hint")})
                    org.jetbrains.compose.web.dom.Text("important.")
                }
            }
            """
        )
    }

    // Handler under test: inlineTag
    @Test
    fun `reports both ends of an inline tag closed in a later paragraph`() {
        val reporter = RecordingReporter(Allow.ERRORS_ONLY)
        val output = fixture.renderMarkdown(
            """
            <span>One

            Two</span>
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            reporter = reporter,
        )

        assertThat(reporter.errors).containsExactly(
            "Hello.md:1:1 Inline HTML tag `<span>` isn't closed within its paragraph",
            "Hello.md:3:4 Inline HTML tag `</span>` has no opening tag within its paragraph",
        ).inOrder()
        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    com.varabyte.kobweb.compose.dom.GenericTag<org.w3c.dom.Element>("span", attrs = {})
                    org.jetbrains.compose.web.dom.Text("One")
                }
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Two")
                }
            }
            """
        )
    }

    // Handler under test: inlineTag
    @Test
    fun `reports inline closing tag without an opening tag and drops it`() {
        val reporter = RecordingReporter(Allow.ERRORS_ONLY)
        val output = fixture.renderMarkdown(
            """Oops</span>""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            reporter = reporter,
        )

        assertThat(reporter.errors).containsExactly(
            "Hello.md:1:5 Inline HTML tag `</span>` has no opening tag within its paragraph"
        )
        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Oops")
                }
            }
            """
        )
    }

    // Handler under test: rawTag
    @Test
    fun `raw tag handler receives the text inside each opening tag`() {
        val rawTags = mutableListOf<String>()
        val _ = fixture.renderMarkdown(
            """Hello <span id="x">there</span><br><img src="a.png" />!""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureHandlers = {
                rawTag.set { tag ->
                    rawTags.add(tag)
                    "Tag()"
                }
            },
        )

        assertThat(rawTags).containsExactly("""span id="x"""", "br", """img src="a.png"""").inOrder()
    }
}
