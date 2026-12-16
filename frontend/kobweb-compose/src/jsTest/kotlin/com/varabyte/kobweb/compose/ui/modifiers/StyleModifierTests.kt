package com.varabyte.kobweb.compose.ui.modifiers

import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.compose.css.Transition
import com.varabyte.kobweb.compose.css.functions.linearGradient
import com.varabyte.kobweb.compose.css.functions.url
import com.varabyte.kobweb.compose.ui.Modifier
import com.varabyte.kobweb.compose.ui.graphics.Colors
import com.varabyte.kobweb.compose.ui.toStyles
import com.varabyte.truthish.*
import com.varabyte.truthish.assertions.*
import org.jetbrains.compose.web.css.*
import kotlin.test.Test

class StyleModifierTests {
    // Convert all properties added by all modifier styles to the String that would ultimately get put into an HTML
    // style attribute. In other words, key / values will be split by a ':' and multiple properties by a ';'
    private fun modifierToText(produceModifier: () -> Modifier): String {
        // We don't care about comparing -- but it's an easy way to construct a style scope, as Compose HTML doesn't
        // give us an easy way otherwise.
        val styleScope = ComparableStyleScope()
        val modifier = produceModifier()
        modifier.toStyles().invoke(styleScope)

        return styleScope.properties.joinToString("; ") { "${it.name}: ${it.value}" }
    }

    @Test
    fun verifyAnimation() {
        assertThat(modifierToText {
            Modifier.animation(Animation.None)
        }).isEqualTo("animation: none")

        assertThat(modifierToText {
            Modifier.animation(
                Animation.of("first", duration = 5.s, iterationCount = AnimationIterationCount.Infinite),
                Animation.of("second", duration = 3.s, delay = 2.s, direction = AnimationDirection.Reverse, iterationCount = AnimationIterationCount.of(2)),
            )
        }).isEqualTo("animation: 5s infinite first, 3s 2s 2 reverse second")

        assertThat(modifierToText {
            Modifier.animation {
                name("test")
                delay(2.s)
                duration(3.s)
                direction(AnimationDirection.Alternate)
                fillMode(AnimationFillMode.Both)
                iterationCount(2)
                playState(AnimationPlayState.Running)
                timingFunction(AnimationTimingFunction.EaseIn)
            }
        }).isEqualTo("animation-name: test; animation-delay: 2s; animation-duration: 3s; animation-direction: alternate; animation-fill-mode: both; animation-iteration-count: 2; animation-play-state: running; animation-timing-function: ease-in")

        assertThat(modifierToText {
            Modifier.animation {
                delay(0.s, 2.s)
                duration(5.s, 3.s)
            }
        }).isEqualTo("animation-delay: 0s, 2s; animation-duration: 5s, 3s")

        assertThat(modifierToText {
            Modifier.animationComposition(AnimationComposition.Accumulate)
        }).isEqualTo("animation-composition: accumulate")

        assertThat(modifierToText {
            Modifier.animationComposition(AnimationComposition.Replace, AnimationComposition.Add)
        }).isEqualTo("animation-composition: replace, add")

        assertThat(modifierToText {
            Modifier.animationComposition(listOf(AnimationComposition.Replace, AnimationComposition.Add))
        }).isEqualTo("animation-composition: replace, add")
    }

    @Test
    fun verifyBackground() {
        assertThat(modifierToText {
            Modifier.background(Colors.Red)
        }).isEqualTo("background: red")

        assertThat(modifierToText {
            Modifier.background(Colors.Blue, Background.of(BackgroundImage.of(url("test.png"))))
        }).isEqualTo("background: url(\"test.png\") blue")

        assertThat(modifierToText {
            Modifier.background { attachment(BackgroundAttachment.Fixed) }
        }).isEqualTo("background-attachment: fixed")

        assertThat(modifierToText {
            Modifier.backgroundBlendMode(BackgroundBlendMode.Multiply)
        }).isEqualTo("background-blend-mode: multiply")

        assertThat(modifierToText {
            Modifier.backgroundBlendMode(BackgroundBlendMode.Screen, BackgroundBlendMode.Overlay)
        }).isEqualTo("background-blend-mode: screen, overlay")

        assertThat(modifierToText {
            Modifier.backgroundBlendMode(listOf(BackgroundBlendMode.Multiply, BackgroundBlendMode.ColorDodge))
        }).isEqualTo("background-blend-mode: multiply, color-dodge")

        assertThat(modifierToText {
            Modifier.background { clip(BackgroundClip.ContentBox) }
        }).isEqualTo("background-clip: content-box")

        assertThat(modifierToText {
            Modifier.backgroundColor(Colors.Blue)
        }).isEqualTo("background-color: blue")

        assertThat(modifierToText {
            Modifier.backgroundColor(BackgroundColor.Inherit)
        }).isEqualTo("background-color: inherit")

        assertThat(modifierToText {
            Modifier.backgroundImage(BackgroundImage.None)
        }).isEqualTo("background-image: none")

        assertThat(modifierToText {
            Modifier.backgroundImage(url("test.png"))
        }).isEqualTo("background-image: url(\"test.png\")")

        assertThat(modifierToText {
            Modifier.backgroundImage(linearGradient(Colors.Red, Colors.Green))
        }).isEqualTo("background-image: linear-gradient(red, green)")

        assertThat(modifierToText {
            Modifier.background { origin(BackgroundOrigin.BorderBox) }
        }).isEqualTo("background-origin: border-box")

        assertThat(modifierToText {
            Modifier.background { position(BackgroundPosition.of(CSSPosition.Center)) }
        }).isEqualTo("background-position: center")

        assertThat(modifierToText {
            Modifier.background { position { x(Edge.Left); y(Edge.CenterY) } }
        }).isEqualTo("background-position-x: left; background-position-y: center")

        assertThat(modifierToText {
            Modifier.background { repeat(BackgroundRepeat.NoRepeat) }
        }).isEqualTo("background-repeat: no-repeat")

        assertThat(modifierToText {
            Modifier.background { repeat(BackgroundRepeat.Space, BackgroundRepeat.Round) }
        }).isEqualTo("background-repeat: space round")

        assertThat(modifierToText {
            Modifier.background { size(BackgroundSize.Contain) }
        }).isEqualTo("background-size: contain")
    }

    @Test
    fun verifyBorder() {
        assertThat(modifierToText {
            Modifier.borderRadius(10.px)
        }).isEqualTo("border-radius: 10px")

        assertThat(modifierToText {
            Modifier.borderRadius {
                topLeft(10.px)
                bottomRight(20.px)
            }
        }).isEqualTo("border-top-left-radius: 10px; border-bottom-right-radius: 20px")

        assertThat(modifierToText {
            Modifier.borderSpacing(10.px)
        }).isEqualTo("border-spacing: 10px")

        assertThat(modifierToText {
            Modifier.borderSpacing(10.px, 20.px)
        }).isEqualTo("border-spacing: 10px 20px")

        assertThat(modifierToText {
            Modifier.borderSpacing(BorderSpacing.Inherit)
        }).isEqualTo("border-spacing: inherit")
    }

    @Test
    fun verifyBox() {
        assertThat(modifierToText {
            Modifier.boxDecorationBreak(BoxDecorationBreak.Clone)
        }).isEqualTo("box-decoration-break: clone")

        assertThat(modifierToText {
            Modifier.boxSizing(BoxSizing.BorderBox)
        }).isEqualTo("box-sizing: border-box")

        assertThat(modifierToText {
            Modifier.boxShadow(
                offsetX = 0.px,
                offsetY = 1.px,
                blurRadius = 3.px,
                spreadRadius = 1.px,
                color = Colors.Gray,
                inset = true
            )
        }).isEqualTo("box-shadow: inset 0px 1px 3px 1px gray")

        assertThat(modifierToText {
            Modifier.boxShadow(
                BoxShadow.of(0.px, 1.px, 3.px, 1.px, Colors.Red),
                BoxShadow.of(0.px, 1.px, 2.px, 0.px, Colors.Gray)
            )
        }).isEqualTo("box-shadow: 0px 1px 3px 1px red, 0px 1px 2px 0px gray")

        assertThat(modifierToText {
            Modifier.boxShadow(BoxShadow.None)
        }).isEqualTo("box-shadow: none")

        assertThat(modifierToText {
            Modifier.boxShadow(BoxShadow.Unset)
        }).isEqualTo("box-shadow: unset")

        assertThat(modifierToText {
            Modifier.boxShadow(BoxShadow.of(0.px, 1.px, 3.px, 1.px, Colors.Gray))
        }).isEqualTo("box-shadow: 0px 1px 3px 1px gray")
    }

    @Test
    fun verifyContain() {
        assertThat(modifierToText {
            Modifier.contain(Contain.Strict)
        }).isEqualTo("contain: strict")

        assertThat(modifierToText {
            Modifier.contain(Contain.Size, Contain.Paint)
        }).isEqualTo("contain: size paint")
        assertThat(modifierToText {
            Modifier.contain(listOf(Contain.Size, Contain.Layout, Contain.Paint))
        }).isEqualTo("contain: size layout paint")

        assertThat(modifierToText {
            Modifier.containIntrinsicBlockSize(ContainIntrinsicBlockSize.None)
        }).isEqualTo("contain-intrinsic-block-size: none")
        assertThat(modifierToText {
            Modifier.containIntrinsicBlockSize(ContainIntrinsicBlockSize.of(100.px))
        }).isEqualTo("contain-intrinsic-block-size: 100px")
        assertThat(modifierToText {
            Modifier.containIntrinsicBlockSize(100.px)
        }).isEqualTo("contain-intrinsic-block-size: 100px")

        assertThat(modifierToText {
            Modifier.containIntrinsicInlineSize(ContainIntrinsicInlineSize.None)
        }).isEqualTo("contain-intrinsic-inline-size: none")
        assertThat(modifierToText {
            Modifier.containIntrinsicInlineSize(ContainIntrinsicInlineSize.of(100.px))
        }).isEqualTo("contain-intrinsic-inline-size: 100px"
        )
        assertThat(modifierToText {
            Modifier.containIntrinsicInlineSize(100.px)
        }).isEqualTo("contain-intrinsic-inline-size: 100px")

        assertThat(modifierToText {
            Modifier.containIntrinsicWidth(ContainIntrinsicWidth.None)
        }).isEqualTo("contain-intrinsic-width: none")
        assertThat(modifierToText {
            Modifier.containIntrinsicWidth(ContainIntrinsicWidth.of(100.px))
        }).isEqualTo("contain-intrinsic-width: 100px")
        assertThat(modifierToText {
            Modifier.containIntrinsicWidth(100.px)
        }).isEqualTo("contain-intrinsic-width: 100px")

        assertThat(modifierToText {
            Modifier.containIntrinsicHeight(ContainIntrinsicHeight.None)
        }).isEqualTo("contain-intrinsic-height: none")
        assertThat(modifierToText {
            Modifier.containIntrinsicHeight(ContainIntrinsicHeight.of(100.px))
        }).isEqualTo("contain-intrinsic-height: 100px")
        assertThat(modifierToText {
            Modifier.containIntrinsicHeight(100.px)
        }).isEqualTo("contain-intrinsic-height: 100px")

        assertThat(modifierToText {
            Modifier.containIntrinsicSize(ContainIntrinsicSize.None)
        }).isEqualTo("contain-intrinsic-size: none")
        assertThat(modifierToText {
            Modifier.containIntrinsicSize(ContainIntrinsicSize.of(100.px))
        }).isEqualTo("contain-intrinsic-size: 100px")
        assertThat(modifierToText {
            Modifier.containIntrinsicSize(ContainIntrinsicSize.of(100.px, 200.px))
        }).isEqualTo("contain-intrinsic-size: 100px 200px")
        assertThat(modifierToText {
            Modifier.containIntrinsicSize(100.px)
        }).isEqualTo("contain-intrinsic-size: 100px")
        assertThat(modifierToText {
            Modifier.containIntrinsicSize(100.px, 200.px)
        }).isEqualTo("contain-intrinsic-size: 100px 200px")
        assertThat(modifierToText {
            Modifier.containIntrinsicSize(ContainIntrinsicWidth.Auto(100.px), 200.px)
        }).isEqualTo("contain-intrinsic-size: auto 100px 200px")
        assertThat(modifierToText {
            Modifier.containIntrinsicSize(100.px, ContainIntrinsicHeight.Auto(200.px))
        }).isEqualTo("contain-intrinsic-size: 100px auto 200px")
        assertThat(modifierToText {
            Modifier.containIntrinsicSize(ContainIntrinsicWidth.Auto(100.px), ContainIntrinsicHeight.Auto(200.px))
        }).isEqualTo("contain-intrinsic-size: auto 100px auto 200px")
    }

    @Test
    fun verifyLayout() {
        assertThat(modifierToText {
            Modifier.aspectRatio(1.5)
        }).isEqualTo("aspect-ratio: 1.5")

        assertThat(modifierToText {
            Modifier.aspectRatio(16, 9)
        }).isEqualTo("aspect-ratio: 16 / 9")

        assertThat(modifierToText {
            Modifier.aspectRatio(AspectRatio.Auto)
        }).isEqualTo("aspect-ratio: auto")

        assertThat(modifierToText {
            Modifier.clear(Clear.Both)
        }).isEqualTo("clear: both")

        assertThat(modifierToText {
            Modifier.lineHeight(20.px)
        }).isEqualTo("line-height: 20px")

        assertThat(modifierToText {
            Modifier.lineHeight(1.5)
        }).isEqualTo("line-height: 1.5")

        assertThat(modifierToText {
            Modifier.lineHeight(LineHeight.Normal)
        }).isEqualTo("line-height: normal")

        assertThat(modifierToText {
            Modifier.margin(10.px)
        }).isEqualTo("margin: 10px")

        assertThat(modifierToText {
            Modifier.margin {
                top(10.px)
                right(20.px)
                bottom(30.px)
                left(40.px)
            }
        }).isEqualTo("margin-top: 10px; margin-right: 20px; margin-bottom: 30px; margin-left: 40px")

        assertThat(modifierToText {
            Modifier.margin(10.px, 20.px)
        }).isEqualTo("margin: 10px 20px")

        assertThat(modifierToText {
            Modifier.margin(10.px, 20.px, 30.px)
        }).isEqualTo("margin: 10px 20px 30px")

        assertThat(modifierToText {
            Modifier.margin(10.px, 20.px, 30.px, 40.px)
        }).isEqualTo("margin: 10px 20px 30px 40px")

        assertThat(modifierToText {
            Modifier.marginBlock(10.px)
        }).isEqualTo("margin-block: 10px")

        assertThat(modifierToText {
            Modifier.marginBlock(10.px, 20.px)
        }).isEqualTo("margin-block: 10px 20px")

        assertThat(modifierToText {
            Modifier.marginBlock {
                start(10.px)
                end(20.px)
            }
        }).isEqualTo("margin-block-start: 10px; margin-block-end: 20px")

        assertThat(modifierToText { Modifier.marginInline(both = 10.px) }).isEqualTo("margin-inline: 10px")
        assertThat(modifierToText {
            Modifier.marginInline(start = 10.px, end = 20.px)
        }).isEqualTo("margin-inline: 10px 20px")
        assertThat(modifierToText { Modifier.marginInline(end = 20.px) }).isEqualTo("margin-inline: 0px 20px")

        assertThat(modifierToText {
            Modifier.marginInline {
                start(10.px)
                end(20.px)
            }
        }).isEqualTo("margin-inline-start: 10px; margin-inline-end: 20px")

        assertThat(modifierToText {
            Modifier.marginInline {
                end(20.px)
            }
        }).isEqualTo("margin-inline-end: 20px")

        assertThat(modifierToText {
            Modifier.overflow(Overflow.Hidden)
        }).isEqualTo("overflow: hidden")

        assertThat(modifierToText {
            Modifier.overflow(Overflow.Auto, Overflow.Scroll)
        }).isEqualTo("overflow: auto scroll")

        assertThat(modifierToText {
            Modifier.overflow {
                x(Overflow.Inherit)
                y(Overflow.Scroll)
            }
        }).isEqualTo("overflow-x: inherit; overflow-y: scroll")

        assertThat(modifierToText {
            Modifier.overflowWrap(OverflowWrap.BreakWord)
        }).isEqualTo("overflow-wrap: break-word")

        assertThat(modifierToText {
            Modifier.padding(10.px)
        }).isEqualTo("padding: 10px")

        assertThat(modifierToText {
            Modifier.padding {
                top(10.px)
                right(20.px)
                bottom(30.px)
                left(40.px)
            }
        }).isEqualTo("padding-top: 10px; padding-right: 20px; padding-bottom: 30px; padding-left: 40px")

        assertThat(modifierToText {
            Modifier.padding(10.px, 20.px)
        }).isEqualTo("padding: 10px 20px")

        assertThat(modifierToText {
            Modifier.padding(10.px, 20.px, 30.px)
        }).isEqualTo("padding: 10px 20px 30px")

        assertThat(modifierToText {
            Modifier.padding(10.px, 20.px, 30.px, 40.px)
        }).isEqualTo("padding: 10px 20px 30px 40px")

        assertThat(modifierToText {
            Modifier.paddingBlock(10.px)
        }).isEqualTo("padding-block: 10px")

        assertThat(modifierToText {
            Modifier.paddingBlock(10.px, 20.px)
        }).isEqualTo("padding-block: 10px 20px")

        assertThat(modifierToText {
            Modifier.paddingBlock {
                start(10.px)
                end(20.px)
            }
        }).isEqualTo("padding-block-start: 10px; padding-block-end: 20px")

        assertThat(modifierToText {
            Modifier.resize(Resize.Both)
        }).isEqualTo("resize: both")

        assertThat(modifierToText {
            Modifier.verticalAlign(VerticalAlign.Middle)
        }).isEqualTo("vertical-align: middle")

        assertThat(modifierToText {
            Modifier.verticalAlign(10.px)
        }).isEqualTo("vertical-align: 10px")

        assertThat(modifierToText {
            Modifier.zIndex(100)
        }).isEqualTo("z-index: 100")
    }

    @Test
    fun verifyImage() {
        assertThat(modifierToText {
            Modifier.imageOrientation(ImageOrientation.FromImage)
        }).isEqualTo("image-orientation: from-image")

        assertThat(modifierToText {
            Modifier.imageRendering(ImageRendering.Pixelated)
        }).isEqualTo("image-rendering: pixelated")
    }

    @Test
    fun verifyMedia() {
        assertThat(modifierToText {
            Modifier.objectFit(ObjectFit.ScaleDown)
        }).isEqualTo("object-fit: scale-down")

        assertThat(modifierToText {
            Modifier.objectPosition(CSSPosition(25.percent, 75.percent))
        }).isEqualTo("object-position: 25% 75%")


        assertThat(modifierToText {
            Modifier.mixBlendMode(MixBlendMode.ColorBurn)
        }).isEqualTo("mix-blend-mode: color-burn")
    }

    @Test
    fun verifyOutline() {
        assertThat(modifierToText {
            Modifier.outline(
                Outline.of(
                    OutlineWidth.of(2.px),
                    LineStyle.Dotted,
                    Colors.Green
                )
            )
        }).isEqualTo("outline: 2px dotted green")

        assertThat(modifierToText {
            Modifier.outline(3.px, LineStyle.Solid, Colors.Magenta)
        }).isEqualTo("outline: 3px solid magenta")

        assertThat(modifierToText {
            Modifier.outline(Outline.Inherit)
        }).isEqualTo("outline: inherit")

        assertThat(modifierToText {
            Modifier.outline {
                color(Colors.Red)
                style(LineStyle.Dotted)
                width(2.px)
            }
        }).isEqualTo("outline-color: red; outline-style: dotted; outline-width: 2px")

        assertThat(modifierToText {
            Modifier.outline {
                color(Colors.Blue)
                width(OutlineWidth.Medium)
            }
        }).isEqualTo("outline-color: blue; outline-width: medium")
    }

    @Test
    fun verifyPerformance() {
        assertThat(modifierToText {
            Modifier.willChange(WillChange.ScrollPosition)
        }).isEqualTo("will-change: scroll-position")

        assertThat(modifierToText {
            Modifier.willChange("top", "left")
        }).isEqualTo("will-change: top, left")
    }

    @Test
    fun verifyPosition() {
        assertThat(modifierToText {
            Modifier.inset(10.px)
        }).isEqualTo("inset: 10px")

        assertThat(modifierToText {
            Modifier.inset {
                top(10.px)
                right(20.px)
                bottom(30.px)
                left(40.px)
            }
        }).isEqualTo("top: 10px; right: 20px; bottom: 30px; left: 40px")

        assertThat(modifierToText {
            Modifier.inset(10.px, 20.px)
        }).isEqualTo("inset: 10px 20px")

        assertThat(modifierToText {
            Modifier.inset(10.px, 20.px, 30.px)
        }).isEqualTo("inset: 10px 20px 30px")

        assertThat(modifierToText {
            Modifier.inset(10.px, 20.px, 30.px, 40.px)
        }).isEqualTo("inset: 10px 20px 30px 40px")

        assertThat(modifierToText {
            Modifier.inset(0.px, autoLength)
        }).isEqualTo("inset: 0px auto")
    }

    @Test
    fun verifyReset() {
        assertThat(modifierToText {
            Modifier.all(All.Revert)
        }).isEqualTo("all: revert")
    }

    @Test
    fun verifyScroll() {
        assertThat(modifierToText {
            Modifier.overscrollBehavior(OverscrollBehavior.Contain)
        }).isEqualTo("overscroll-behavior: contain")

        assertThat(modifierToText {
            Modifier.overscrollBehavior(OverscrollBehavior.Auto, OverscrollBehavior.None)
        }).isEqualTo("overscroll-behavior: auto none")

        assertThat(modifierToText {
            Modifier.overscrollBehavior {
                x(OverscrollBehavior.None)
                y(OverscrollBehavior.Contain)
            }
        }).isEqualTo("overscroll-behavior-x: none; overscroll-behavior-y: contain")

        assertThat(modifierToText {
            Modifier.overscrollBehaviorBlock(OverscrollBehaviorBlock.Contain)
        }).isEqualTo("overscroll-behavior-block: contain")

        assertThat(modifierToText {
            Modifier.overscrollBehaviorInline(OverscrollBehaviorInline.None)
        }).isEqualTo("overscroll-behavior-inline: none")

        assertThat(modifierToText {
            Modifier.scrollBehavior(ScrollBehavior.Smooth)
        }).isEqualTo("scroll-behavior: smooth")

        assertThat(modifierToText {
            Modifier.scrollSnapType(ScrollSnapType.X)
        }).isEqualTo("scroll-snap-type: x")

        assertThat(modifierToText {
            Modifier.scrollSnapType(ScrollSnapType.Y, ScrollSnapType.Strictness.Mandatory)
        }).isEqualTo("scroll-snap-type: y mandatory")

        assertThat(modifierToText {
            Modifier.scrollPadding(10.px)
        }).isEqualTo("scroll-padding: 10px")

        assertThat(modifierToText {
            Modifier.scrollPadding(10.px, 20.px)
        }).isEqualTo("scroll-padding: 10px 20px")

        assertThat(modifierToText {
            Modifier.scrollPadding(10.px, 20.px, 30.px)
        }).isEqualTo("scroll-padding: 10px 20px 30px")

        assertThat(modifierToText {
            Modifier.scrollPadding(10.px, 20.px, 30.px, 40.px)
        }).isEqualTo("scroll-padding: 10px 20px 30px 40px")

        assertThat(modifierToText {
            Modifier.scrollPaddingInline(10.px)
        }).isEqualTo("scroll-padding-inline: 10px")

        assertThat(modifierToText {
            Modifier.scrollPaddingInline(10.px, 20.px)
        }).isEqualTo("scroll-padding-inline: 10px 20px")

        assertThat(modifierToText {
            Modifier.scrollPaddingBlock(10.px)
        }).isEqualTo("scroll-padding-block: 10px")

        assertThat(modifierToText {
            Modifier.scrollPaddingBlock(10.px, 20.px)
        }).isEqualTo("scroll-padding-block: 10px 20px")

        assertThat(modifierToText {
            Modifier.scrollSnapAlign(ScrollSnapAlign.Center)
        }).isEqualTo("scroll-snap-align: center")

        assertThat(modifierToText {
            Modifier.scrollSnapAlign(ScrollSnapAlign.Start, ScrollSnapAlign.End)
        }).isEqualTo("scroll-snap-align: start end")

        assertThat(modifierToText {
            Modifier.scrollSnapStop(ScrollSnapStop.Always)
        }).isEqualTo("scroll-snap-stop: always")

        assertThat(modifierToText {
            Modifier.scrollMargin(10.px)
        }).isEqualTo("scroll-margin: 10px")

        assertThat(modifierToText {
            Modifier.scrollMargin(10.px, 20.px)
        }).isEqualTo("scroll-margin: 10px 20px")

        assertThat(modifierToText {
            Modifier.scrollMargin(10.px, 20.px, 30.px)
        }).isEqualTo("scroll-margin: 10px 20px 30px")

        assertThat(modifierToText {
            Modifier.scrollMargin(10.px, 20.px, 30.px, 40.px)
        }).isEqualTo("scroll-margin: 10px 20px 30px 40px")

        assertThat(modifierToText {
            Modifier.scrollMarginInline(10.px)
        }).isEqualTo("scroll-margin-inline: 10px")

        assertThat(modifierToText {
            Modifier.scrollMarginInline(10.px, 20.px)
        }).isEqualTo("scroll-margin-inline: 10px 20px")

        assertThat(modifierToText {
            Modifier.scrollMarginBlock(10.px)
        }).isEqualTo("scroll-margin-block: 10px")

        assertThat(modifierToText {
            Modifier.scrollMarginBlock(10.px, 20.px)
        }).isEqualTo("scroll-margin-block: 10px 20px")

        assertThat(modifierToText {
            Modifier.scrollbarWidth(ScrollbarWidth.Thin)
        }).isEqualTo("scrollbar-width: thin")
    }

    @Test
    fun verifyShape() {
        assertThat(modifierToText {
            Modifier.shapeMargin(ShapeMargin.Initial)
        }).isEqualTo("shape-margin: initial")
        assertThat(modifierToText {
            Modifier.shapeMargin(25.px)
        }).isEqualTo("shape-margin: 25px")

        assertThat(modifierToText {
            Modifier.shapeMargin(15.percent)
        }).isEqualTo("shape-margin: 15%")

        assertThat(modifierToText {
            Modifier.shapeMargin(15.em)
        }).isEqualTo("shape-margin: 15em")
    }

    @Test
    fun verifySize() {
        assertThat(modifierToText {
            Modifier.fillMaxWidth(80.percent)
        }).isEqualTo("width: 80%")

        assertThat(modifierToText {
            Modifier.fillMaxHeight(90.percent)
        }).isEqualTo("height: 90%")

        assertThat(modifierToText {
            Modifier.fillMaxSize()
        }).isEqualTo("width: 100%; height: 100%")

        assertThat(modifierToText {
            Modifier
                .blockSize(150.px)
                .writingMode(WritingMode.HorizontalTb)
        }).isEqualTo("block-size: 150px; writing-mode: horizontal-tb")

        assertThat(modifierToText {
            Modifier
                .blockSize(BlockSize.MinContent)
                .writingMode(WritingMode.VerticalRl)
        }).isEqualTo("block-size: min-content; writing-mode: vertical-rl")

        assertThat(modifierToText {
            Modifier.width(10.px)
        }).isEqualTo("width: 10px")

        assertThat(modifierToText {
            Modifier.size(3.cssRem)
        }).isEqualTo("width: 3rem; height: 3rem")

        assertThat(modifierToText {
            Modifier.minWidth(10.px)
        }).isEqualTo("min-width: 10px")

        assertThat(modifierToText {
            Modifier.minWidth(MinWidth.MinContent)
        }).isEqualTo("min-width: min-content")

        assertThat(modifierToText {
            Modifier.minHeight(MinHeight.MinContent)
        }).isEqualTo("min-height: min-content")

        assertThat(modifierToText {
            Modifier.minHeight(10.px)
        }).isEqualTo("min-height: 10px")

        assertThat(modifierToText {
            Modifier.maxWidth(MaxWidth.MaxContent)
        }).isEqualTo("max-width: max-content")

        assertThat(modifierToText {
            Modifier.maxWidth(90.percent)
        }).isEqualTo("max-width: 90%")

        assertThat(modifierToText {
            Modifier.maxHeight(MaxHeight.MaxContent)
        }).isEqualTo("max-height: max-content")

        assertThat(modifierToText {
            Modifier.maxHeight(90.percent)
        }).isEqualTo("max-height: 90%")

        assertThat(modifierToText {
            Modifier.minSize(1.cssRem)
        }).isEqualTo("min-width: 1rem; min-height: 1rem")

        assertThat(modifierToText {
            Modifier.minSize(1.cssRem, 5.cssRem)
        }).isEqualTo("min-width: 1rem; min-height: 5rem")

        assertThat(modifierToText {
            Modifier.maxSize(25.percent)
        }).isEqualTo("max-width: 25%; max-height: 25%")

        assertThat(modifierToText {
            Modifier.maxSize(25.percent, 100.percent)
        }).isEqualTo("max-width: 25%; max-height: 100%")

        assertThat(modifierToText {
            Modifier.widthIn(25.percent, 100.percent)
        }).isEqualTo("min-width: 25%; max-width: 100%")

        assertThat(modifierToText {
            Modifier.heightIn(25.percent, 100.percent)
        }).isEqualTo("min-height: 25%; max-height: 100%")

        assertThat(modifierToText {
            Modifier.sizeIn(25.percent, 50.percent, maxWidth = 90.percent, maxHeight = 100.percent)
        }).isEqualTo("min-width: 25%; min-height: 50%; max-width: 90%; max-height: 100%")
    }

    @Test
    fun verifyText() {
        assertThat(modifierToText {
            Modifier.hyphenateCharacter(HyphenateCharacter.Auto)
        }).isEqualTo("hyphenate-character: auto")

        assertThat(modifierToText {
            Modifier.hyphenateCharacter("-")
        }).isEqualTo("hyphenate-character: \"-\"")

        assertThat(modifierToText {
            Modifier.letterSpacing(25.px)
        }).isEqualTo("letter-spacing: 25px")

        assertThat(modifierToText {
            Modifier.lineBreak(LineBreak.Anywhere)
        }).isEqualTo("line-break: anywhere")

        assertThat(modifierToText {
            Modifier.rubyPosition(RubyPosition.Under)
        }).isEqualTo("ruby-position: under")

        assertThat(modifierToText {
            Modifier.tabSize(TabSize.Initial)
        }).isEqualTo("tab-size: initial")
        assertThat(modifierToText {
            Modifier.tabSize(25.px)
        }).isEqualTo("tab-size: 25px")
        assertThat(modifierToText {
            Modifier.tabSize(10)
        }).isEqualTo("tab-size: 10")

        assertThat(modifierToText {
            Modifier.textAlign(TextAlign.Center)
        }).isEqualTo("text-align: center")

        assertThat(modifierToText {
            Modifier.textAlignLast(TextAlignLast.Justify)
        }).isEqualTo("text-align-last: justify")

        assertThat(modifierToText {
            Modifier.textCombineUpright(TextCombineUpright.All)
        }).isEqualTo("text-combine-upright: all")

        assertThat(modifierToText {
            Modifier.textDecorationLine(TextDecorationLine.Underline)
        }).isEqualTo("text-decoration-line: underline")

        assertThat(modifierToText {
            Modifier.textDecorationSkipInk(TextDecorationSkipInk.Auto)
        }).isEqualTo("text-decoration-skip-ink: auto")

        assertThat(modifierToText {
            Modifier.textEmphasisPosition(TextEmphasisPosition.Over)
        }).isEqualTo("text-emphasis-position: over")

        assertThat(modifierToText {
            Modifier.textEmphasisPosition(TextEmphasisPosition.Over, TextEmphasisPosition.Side.Right)
        }).isEqualTo("text-emphasis-position: over right")

        assertThat(modifierToText {
            Modifier.textOverflow(TextOverflow.Ellipsis)
        }).isEqualTo("text-overflow: ellipsis")

        assertThat(modifierToText {
            Modifier.textRendering(TextRendering.OptimizeLegibility)
        }).isEqualTo("text-rendering: optimizeLegibility")

        assertThat(modifierToText {
            Modifier.textShadow(2.px, 2.px, 2.px, Colors.Gray)
        }).isEqualTo("text-shadow: 2px 2px 2px gray")

        assertThat(modifierToText {
            Modifier.textShadow(TextShadow.of(2.px, 2.px), TextShadow.of(4.px, 4.px, 2.px, Colors.Red))
        }).isEqualTo("text-shadow: 2px 2px, 4px 4px 2px red")

        assertThat(modifierToText {
            Modifier.textShadow(listOf(TextShadow.of(1.px, 2.px), TextShadow.of(3.px, 4.px, 1.px, Colors.Green)))
        }).isEqualTo("text-shadow: 1px 2px, 3px 4px 1px green")

        assertThat(modifierToText {
            Modifier.textShadow(TextShadow.Initial)
        }).isEqualTo("text-shadow: initial")

        assertThat(modifierToText {
            Modifier.textIndent(TextIndent.of(25.px))
        }).isEqualTo("text-indent: 25px")
        assertThat(modifierToText {
            Modifier.textIndent(15.percent)
        }).isEqualTo("text-indent: 15%")

        assertThat(modifierToText {
            Modifier.textOrientation(TextOrientation.Mixed)
        }).isEqualTo("text-orientation: mixed")

        assertThat(modifierToText {
            Modifier.textUnderlineOffset(TextUnderlineOffset.Auto)
        }).isEqualTo("text-underline-offset: auto")

        assertThat(modifierToText {
            Modifier.textUnderlineOffset(TextUnderlineOffset.of(0.1.em))
        }).isEqualTo("text-underline-offset: 0.1em")

        assertThat(modifierToText {
            Modifier.textUnderlineOffset(20.percent)
        }).isEqualTo("text-underline-offset: 20%")

        assertThat(modifierToText {
            Modifier.textUnderlinePosition(TextUnderlinePosition.Auto)
        }).isEqualTo("text-underline-position: auto")

        assertThat(modifierToText {
            Modifier.textUnderlinePosition(TextUnderlinePosition.FromFont, TextUnderlinePosition.Right)
        }).isEqualTo("text-underline-position: from-font right")

        assertThat(modifierToText {
            Modifier.textWrap(TextWrap.Pretty)
        }).isEqualTo("text-wrap: pretty")

        assertThat(modifierToText {
            Modifier.textWrap {
                mode(TextWrap.Wrap)
                style(TextWrap.Pretty)
            }
        }).isEqualTo("text-wrap-mode: wrap; text-wrap-style: pretty")

        assertThat(modifierToText {
            Modifier.textTransform(TextTransform.Capitalize)
        }).isEqualTo("text-transform: capitalize")

        assertThat(modifierToText {
            Modifier.whiteSpace(WhiteSpace.NoWrap)
        }).isEqualTo("white-space: nowrap")

        assertThat(modifierToText {
            Modifier.wordBreak(WordBreak.BreakAll)
        }).isEqualTo("word-break: break-all")

        assertThat(modifierToText {
            Modifier.wordSpacing(WordSpacing.Normal)
        }).isEqualTo("word-spacing: normal")

        assertThat(modifierToText {
            Modifier.wordSpacing(20.px)
        }).isEqualTo("word-spacing: 20px")

        assertThat(modifierToText {
            Modifier.writingMode(WritingMode.VerticalRl)
        }).isEqualTo("writing-mode: vertical-rl")
    }

    @Test
    fun verifyTransform() {
        assertThat(modifierToText {
            Modifier.backfaceVisibility(BackfaceVisibility.Hidden)
        }).isEqualTo("backface-visibility: hidden")

        assertThat(modifierToText {
            Modifier.transform {
                translateX(10.px)
                scale(2.0)
            }
        }).isEqualTo("transform: translateX(10px) scale(2)")

        assertThat(modifierToText {
            Modifier.transform(Transform.None)
        }).isEqualTo("transform: none")

        assertThat(modifierToText {
            Modifier.rotate(45.deg)
        }).isEqualTo("rotate: 45deg")

        assertThat(modifierToText {
            Modifier.rotate(1, 0, 0, 45.deg)
        }).isEqualTo("rotate: 1 0 0 45deg")

        assertThat(modifierToText {
            Modifier.rotateX(90.deg)
        }).isEqualTo("rotate: x 90deg")

        assertThat(modifierToText {
            Modifier.rotateY(180.deg)
        }).isEqualTo("rotate: y 180deg")

        assertThat(modifierToText {
            Modifier.rotateZ(270.deg)
        }).isEqualTo("rotate: z 270deg")

        assertThat(modifierToText {
            Modifier.scale(2)
        }).isEqualTo("scale: 2")

        assertThat(modifierToText {
            Modifier.scale(2, 3)
        }).isEqualTo("scale: 2 3")

        assertThat(modifierToText {
            Modifier.scale(2, 3, 4)
        }).isEqualTo("scale: 2 3 4")

        assertThat(modifierToText {
            Modifier.scaleX(2)
        }).isEqualTo("scale: 2 1")

        assertThat(modifierToText {
            Modifier.scaleY(2)
        }).isEqualTo("scale: 1 2")

        assertThat(modifierToText {
            Modifier.scaleZ(2)
        }).isEqualTo("scale: 1 1 2")

        assertThat(modifierToText {
            Modifier.scale(50.percent)
        }).isEqualTo("scale: 50%")

        assertThat(modifierToText {
            Modifier.scale(50.percent, 75.percent)
        }).isEqualTo("scale: 50% 75%")

        assertThat(modifierToText {
            Modifier.scale(50.percent, 75.percent, 100.percent)
        }).isEqualTo("scale: 50% 75% 100%")

        assertThat(modifierToText {
            Modifier.scaleX(50.percent)
        }).isEqualTo("scale: 50% 100%")

        assertThat(modifierToText {
            Modifier.scaleY(60.percent)
        }).isEqualTo("scale: 100% 60%")

        assertThat(modifierToText {
            Modifier.scaleZ(70.percent)
        }).isEqualTo("scale: 100% 100% 70%")

        assertThat(modifierToText {
            Modifier.transformBox(TransformBox.ContentBox)
        }).isEqualTo("transform-box: content-box")

        assertThat(modifierToText {
            Modifier.transformOrigin(TransformOrigin.Center)
        }).isEqualTo("transform-origin: center center")

        assertThat(modifierToText {
            Modifier.transformStyle(TransformStyle.Preserve3d)
        }).isEqualTo("transform-style: preserve-3d")

        assertThat(modifierToText {
            Modifier.translate(10.px)
        }).isEqualTo("translate: 10px")

        assertThat(modifierToText {
            Modifier.translate(10.px, 20.px)
        }).isEqualTo("translate: 10px 20px")

        assertThat(modifierToText {
            Modifier.translate(10.px, 20.px, 30.px)
        }).isEqualTo("translate: 10px 20px 30px")

        assertThat(modifierToText {
            Modifier.translateX(10.px)
        }).isEqualTo("translate: 10px")

        assertThat(modifierToText {
            Modifier.translateY(20.px)
        }).isEqualTo("translate: 0% 20px")

        assertThat(modifierToText {
            Modifier.translateZ(30.px)
        }).isEqualTo("translate: 0% 0% 30px")
    }

    @Test
    fun verifyTransition() {
        assertThat(modifierToText {
            Modifier.transition(Transition.of(TransitionProperty.All, 200.ms))
        }).isEqualTo("transition: all 200ms")

        assertThat(modifierToText {
            Modifier.transition(
                Transition.of("color", 2.s, TransitionTimingFunction.EaseIn),
                Transition.of("transform", 500.ms)
            )
        }).isEqualTo("transition: color 2s ease-in, transform 500ms")

        assertThat(modifierToText {
            val transitions = listOf(
                Transition.of("color", 2.s, TransitionTimingFunction.EaseIn),
                Transition.of("transform", 500.ms)
            )
            Modifier.transition(transitions)
        }).isEqualTo("transition: color 2s ease-in, transform 500ms")

        assertThat(modifierToText {
            Modifier.transition(
                Transition.group(listOf("width", "height"), 2.s)
            )
        }).isEqualTo("transition: width 2s, height 2s")

        assertThat(modifierToText {
            Modifier.transition {
                property("color")
                duration(300.ms)
                timingFunction(TransitionTimingFunction.Linear)
                delay(100.ms)
                behavior(TransitionBehavior.AllowDiscrete)
            }
        }).isEqualTo("transition-property: color; transition-duration: 300ms; transition-timing-function: linear; transition-delay: 100ms; transition-behavior: allow-discrete")

        assertThat(modifierToText {
            Modifier.transition {
                property("margin-right", "color")
                duration(2.s, 1.s)
            }
        }).isEqualTo("transition-property: margin-right, color; transition-duration: 2s, 1s")
    }

    @Test
    fun verifyTypography() {
        assertThat(modifierToText {
            Modifier.orphans(2)
        }).isEqualTo("orphans: 2")

        assertThat(modifierToText {
            Modifier.orphans(Orphans.Inherit)
        }).isEqualTo("orphans: inherit")

        assertThat(modifierToText { Modifier.widows(Widows.of(2)) }).isEqualTo("widows: 2")
        assertThat(modifierToText { Modifier.widows(3) }).isEqualTo("widows: 3")
        assertThat(modifierToText { Modifier.widows(Widows.Revert) }).isEqualTo("widows: revert")
    }
}
