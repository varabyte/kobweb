@file:Suppress("FunctionName")

package com.varabyte.kobwebx.gradle.markdown.ext.kobwebcall

import com.varabyte.kobwebx.gradle.markdown.testutil.MarkdownRenderFixture
import com.varabyte.kobwebx.gradle.markdown.testutil.assertContainsKotlin
import com.varabyte.truthish.*
import com.varabyte.truthish.assertions.*
import org.junit.Rule
import org.junit.Test

class KobwebCallTest {
    @get:Rule
    val fixture = MarkdownRenderFixture()

    @Test
    fun `block call adds parentheses when missing`() {
        val output = fixture.renderMarkdown(
            "{{{ .components.widgets.Counter }}}",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.widgets.Counter()
            }
            """
        )
    }

    @Test
    fun `block call keeps its arguments`() {
        val output = fixture.renderMarkdown(
            """{{{ .components.widgets.Video(src = "intro.mp4") }}}""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.widgets.Video(src = "intro.mp4")
            }
            """
        )
    }

    @Test
    fun `block call wraps the markdown inside it`() {
        val output = fixture.renderMarkdown(
            """
            {{{ .components.layouts.Card

            Inside a *card*

            }}}
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.layouts.Card {
                    org.jetbrains.compose.web.dom.P {
                        org.jetbrains.compose.web.dom.Text("Inside a ")
                        org.jetbrains.compose.web.dom.Em {
                            org.jetbrains.compose.web.dom.Text("card")
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `reference links resolve across block call boundaries`() {
        val output = fixture.renderMarkdown(
            """
            {{{ .components.layouts.Card
            [Outside][outer]

            [inner]: /inner
            }}}

            [Inside][inner]

            [outer]: /outer
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.layouts.Card {
                    org.jetbrains.compose.web.dom.P {
                        org.jetbrains.compose.web.dom.A("/outer") {
                            org.jetbrains.compose.web.dom.Text("Outside")
                        }
                    }
                }
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.A("/inner") {
                        org.jetbrains.compose.web.dom.Text("Inside")
                    }
                }
            }
            """
        )
    }

    @Test
    fun `block calls can nest`() {
        val output = fixture.renderMarkdown(
            """
            {{{ .components.layouts.Outer

            {{{ .components.layouts.Inner

            Deep

            }}}

            }}}
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.layouts.Outer {
                    org.example.components.layouts.Inner {
                        org.jetbrains.compose.web.dom.P {
                            org.jetbrains.compose.web.dom.Text("Deep")
                        }
                    }
                }
            }
            """
        )
    }

    @Test
    fun `single-line block call can sit last inside a block call`() {
        val output = fixture.renderMarkdown(
            """
            {{{ .components.layouts.Outer
            {{{ .components.widgets.Counter }}}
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
                org.example.components.layouts.Outer {
                    org.example.components.widgets.Counter()
                }
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("After")
                }
            }
            """
        )
    }

    @Test
    fun `indented block calls can nest several levels deep`() {
        val output = fixture.renderMarkdown(
            """
            {{{ .components.layouts.Outer
               {{{ .components.layouts.Middle
                  {{{ .components.widgets.Inner }}}
               }}}
            }}}
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.layouts.Outer {
                    org.example.components.layouts.Middle {
                        org.example.components.widgets.Inner()
                    }
                }
            }
            """
        )
    }

    @Test
    fun `block call content keeps indentation relative to its first line`() {
        val output = fixture.renderMarkdown(
            """
            {{{ .components.layouts.Card
                Indented text

                * Item
                    * Nested
            }}}
            """,
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.layouts.Card {
                    org.jetbrains.compose.web.dom.P {
                        org.jetbrains.compose.web.dom.Text("Indented text")
                    }
                    org.jetbrains.compose.web.dom.Ul {
                        org.jetbrains.compose.web.dom.Li {
                            org.jetbrains.compose.web.dom.Text("Item")
                            org.jetbrains.compose.web.dom.Ul {
                                org.jetbrains.compose.web.dom.Li {
                                    org.jetbrains.compose.web.dom.Text("Nested")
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
    fun `inline call sits between surrounding text`() {
        val output = fixture.renderMarkdown(
            $$"""Hello ${.components.widgets.Fancy("World")}, welcome!""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Hello ")
                    org.example.components.widgets.Fancy("World")
                    org.jetbrains.compose.web.dom.Text(", welcome!")
                }
            }
            """
        )
    }

    @Test
    fun `inline call adds parentheses when missing`() {
        val output = fixture.renderMarkdown(
            $$"""${.components.widgets.Counter} clicks""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.example.components.widgets.Counter()
                    org.jetbrains.compose.web.dom.Text(" clicks")
                }
            }
            """
        )
    }

    @Test
    fun `leaves braces without a dollar sign as text`() {
        val output = fixture.renderMarkdown(
            "Plain {braces} stay",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("Plain {braces} stay")
                }
            }
            """
        )
    }

    @Test
    fun `block call delimiters can be changed`() {
        val output = fixture.renderMarkdown(
            "((( .components.widgets.Counter )))",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { kobwebCallDelimiters.set('(' to ')') },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.example.components.widgets.Counter()
            }
            """
        )
    }

    @Test
    fun `inline call delimiters can be changed`() {
        val output = fixture.renderMarkdown(
            $$"""$(.components.widgets.Counter) clicks""",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { kobwebCallDelimiters.set('(' to ')') },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.example.components.widgets.Counter()
                    org.jetbrains.compose.web.dom.Text(" clicks")
                }
            }
            """
        )
    }

    @Test
    fun `square bracket delimiters are rejected`() {
        val e = assertThrows<IllegalArgumentException> {
            fixture.renderMarkdown(
                "[[[ .components.widgets.Counter ]]]",
                filePath = "Hello.md",
                route = null,
                funName = "Hello",
                configureFeatures = { kobwebCallDelimiters.set('[' to ']') },
            )
        }

        assertThat(e.message).isEqualTo(
            "Kobweb call delimiters can't be square brackets, since Markdown reserves them for links."
        )
    }

    @Test
    fun `calls can be turned off`() {
        val output = fixture.renderMarkdown(
            "{{{ .components.widgets.Counter }}}",
            filePath = "Hello.md",
            route = null,
            funName = "Hello",
            configureFeatures = { kobwebCall.set(false) },
        )

        output.assertContainsKotlin(
            """
            fun Hello() {
                org.jetbrains.compose.web.dom.P {
                    org.jetbrains.compose.web.dom.Text("{{{ .components.widgets.Counter }}}")
                }
            }
            """
        )
    }

    @Test
    fun `toFqn leaves fully qualified names alone`() {
        assertThat(KobwebCall("com.example.Widget").toFqn("org.example")).isEqualTo("com.example.Widget()")
    }

    @Test
    fun `toFqn adds parentheses after type arguments`() {
        assertThat(KobwebCall(".widgets.Picker<String>").toFqn("org.example")).isEqualTo("org.example.widgets.Picker<String>()")
    }

    @Test
    fun `toFqn opens a block without adding parentheses`() {
        assertThat(KobwebCall(".layouts.Card", appendBrace = true).toFqn("org.example")).isEqualTo("org.example.layouts.Card {")
    }
}
