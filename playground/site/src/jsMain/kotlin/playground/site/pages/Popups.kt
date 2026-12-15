package playground.site.pages

import androidx.compose.runtime.*
import com.varabyte.kobweb.browser.dom.ElementTarget
import com.varabyte.kobweb.compose.css.*
import com.varabyte.kobweb.compose.foundation.layout.Arrangement
import com.varabyte.kobweb.compose.foundation.layout.Box
import com.varabyte.kobweb.compose.foundation.layout.Column
import com.varabyte.kobweb.compose.foundation.layout.Row
import com.varabyte.kobweb.compose.ui.Alignment
import com.varabyte.kobweb.compose.ui.Modifier
import com.varabyte.kobweb.compose.ui.graphics.Colors
import com.varabyte.kobweb.compose.ui.modifiers.*
import com.varabyte.kobweb.compose.ui.thenIf
import com.varabyte.kobweb.compose.ui.toAttrs
import com.varabyte.kobweb.core.Page
import com.varabyte.kobweb.core.data.add
import com.varabyte.kobweb.core.init.InitRoute
import com.varabyte.kobweb.core.init.InitRouteContext
import com.varabyte.kobweb.navigation.OpenLinkStrategy
import com.varabyte.kobweb.silk.components.display.Callout
import com.varabyte.kobweb.silk.components.display.CalloutType
import com.varabyte.kobweb.silk.components.forms.Button
import com.varabyte.kobweb.silk.components.forms.TextInput
import com.varabyte.kobweb.silk.components.layout.SimpleGrid
import com.varabyte.kobweb.silk.components.layout.numColumns
import com.varabyte.kobweb.silk.components.navigation.Link
import com.varabyte.kobweb.silk.components.overlay.AdvancedPopover
import com.varabyte.kobweb.silk.components.overlay.AdvancedTooltip
import com.varabyte.kobweb.silk.components.overlay.KeepPopupOpenStrategy
import com.varabyte.kobweb.silk.components.overlay.OpenClosePopupStrategy
import com.varabyte.kobweb.silk.components.overlay.Popover
import com.varabyte.kobweb.silk.components.overlay.PopupPlacement
import com.varabyte.kobweb.silk.components.overlay.PopupPlacementStrategy
import com.varabyte.kobweb.silk.components.overlay.PopupVars
import com.varabyte.kobweb.silk.components.overlay.Tooltip
import com.varabyte.kobweb.silk.components.overlay.TooltipTextContainerStyle
import com.varabyte.kobweb.silk.components.overlay.manual
import com.varabyte.kobweb.silk.components.overlay.observed
import com.varabyte.kobweb.silk.components.overlay.onFocus
import com.varabyte.kobweb.silk.components.overlay.onHover
import com.varabyte.kobweb.silk.components.overlay.plus
import com.varabyte.kobweb.silk.components.overlay.timed
import com.varabyte.kobweb.silk.components.text.SpanText
import com.varabyte.kobweb.silk.style.CssStyle
import com.varabyte.kobweb.silk.style.base
import com.varabyte.kobweb.silk.style.breakpoint.Breakpoint
import com.varabyte.kobweb.silk.style.breakpoint.displayIfAtLeast
import com.varabyte.kobweb.silk.style.toModifier
import com.varabyte.kobweb.silk.theme.colors.ColorMode
import com.varabyte.kobweb.silk.theme.colors.palette.background
import com.varabyte.kobweb.silk.theme.colors.palette.border
import com.varabyte.kobweb.silk.theme.colors.palette.toPalette
import org.jetbrains.compose.web.css.*
import org.jetbrains.compose.web.dom.Div
import org.jetbrains.compose.web.dom.Text
import org.w3c.dom.HTMLElement
import playground.sitelib.components.layouts.PageLayoutData

val PopupTargetStyle = CssStyle.base {
    Modifier
        .padding(0.5.cssRem)
        .border(1.px, LineStyle.Solid, colorMode.toPalette().border)
        .borderRadius(5.px)
}

val PopoverContentStyle = CssStyle.base {
    Modifier
        .padding(0.5.cssRem)
        .border(1.px, LineStyle.Solid, colorMode.toPalette().border)
        .borderRadius(5.px)
        .backgroundColor(colorMode.toPalette().background)
}

/**
 * A single manual test case, with instructions on what to do and what should happen.
 *
 * The instructions show up in a tooltip next to the title.
 */
@Composable
private fun PopupCase(title: String, instructions: String, content: @Composable () -> Unit) {
    Box(WidgetSectionStyle.toModifier()) {
        Box(WidgetLabelStyle.toModifier()) {
            Row(Modifier.gap(0.3.cssRem)) {
                SpanText(title)
                SpanText("ℹ️", Modifier.cursor(Cursor.Help))
                Tooltip(
                    ElementTarget.PreviousSibling,
                    instructions,
                    Modifier.maxWidth(20.cssRem),
                    placement = PopupPlacement.Top,
                )
            }
        }
        Box(WidgetPaddingStyle.toModifier()) {
            content()
        }
    }
}

@Composable
private fun PopupTarget(text: String, modifier: Modifier = Modifier) {
    Box(PopupTargetStyle.toModifier().then(modifier)) { SpanText(text) }
}

@Composable
private fun ColorModeButton(colorModeState: MutableState<ColorMode> = ColorMode.currentState) {
    var colorMode by colorModeState
    Button(onClick = { colorMode = colorMode.opposite }) {
        Text("Toggle color mode")
    }
}

@InitRoute
fun initPopupsPage(ctx: InitRouteContext) {
    ctx.data.add(PageLayoutData("POPUPS"))
}

// This page collects manual test cases for popovers and tooltips. Popup logic is full of timing and DOM lifecycle
// subtleties, so check these cases after any change to it. Cases go from everyday use down to edge cases.
@Page
@Composable
fun PopupsPage() {
    Column(
        Modifier.gap(2.cssRem).fillMaxWidth().padding(2.cssRem).maxWidth(800.px).textAlign(TextAlign.Left),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Callout(
            CalloutType.TIP,
            "These examples should also work if you visit this page on a phone (or emulate a phone session using " +
                "browser dev tools). Tapping and mouse clicks behave slightly differently, but the user experience " +
                "should be valid in both cases.",
            Modifier.displayIfAtLeast(Breakpoint.MD)
        )

        PopupCase(
            "All placements",
            "Hover over each box. Its popover should show up in the position named inside it."
        ) {
            SimpleGrid(numColumns(3), Modifier.gap(0.5.cssRem)) {
                for (y in -1..1) {
                    for (x in -1..1) {
                        Box(
                            Modifier.size(150.px).backgroundColor(Colors.Blue)
                                .borderRadius(5.px),
                        )
                        if (y != 0 || x != 0) {
                            val placement = when {
                                y == -1 && x == -1 -> PopupPlacement.TopLeft
                                y == -1 && x == 0 -> PopupPlacement.Top
                                y == -1 && x == 1 -> PopupPlacement.TopRight
                                y == 0 && x == -1 -> PopupPlacement.Left
                                y == 0 && x == 1 -> PopupPlacement.Right
                                y == 1 && x == -1 -> PopupPlacement.BottomLeft
                                y == 1 && x == 0 -> PopupPlacement.Bottom
                                y == 1 && x == 1 -> PopupPlacement.BottomRight
                                else -> error("Unexpected coordinates ($x, $y)")
                            }

                            Popover(
                                ElementTarget.PreviousSibling,
                                placement = placement,
                            ) {
                                Box(Modifier.backgroundColor(Colors.Green).padding(0.3.cssRem)) {
                                    Text(placement.name)
                                }
                            }
                        }
                    }
                }
            }
        }

        PopupCase(
            "Keyboard focus",
            "Click into the text field, then press Tab. Each button's tooltip should show up while it has focus and " +
                "hide when focus moves on."
        ) {
            Row(Modifier.gap(0.5.cssRem), verticalAlignment = Alignment.CenterVertically) {
                var text by remember { mutableStateOf("") }
                TextInput(text, onTextChange = { text = it }, placeholder = "Start here")
                Button({}) { Text("First") }
                Tooltip(ElementTarget.PreviousSibling, "First tooltip")
                Button({}) { Text("Second") }
                Tooltip(ElementTarget.PreviousSibling, "Second tooltip")
            }
        }

        PopupCase(
            "Mouse over",
            "This tooltip shows up anytime the mouse is over the button. You can click the button, giving it focus, " +
                "and move the cursor away, and the tooltip should still disappear."
        ) {
            Row {
                Button({}) { Text("Click me") }
                Tooltip(ElementTarget.PreviousSibling, "Tooltip", placement = PopupPlacement.Right)
            }
        }

        PopupCase(
            "Show and hide delays",
            "This tooltip has a 500ms show and hide delay. Hover, then leave and come back while it fades out. It " +
                "should stay up. Passing over the target quickly shouldn't show it at all."
        ) {
            Row {
                PopupTarget("Hover over me")
                Tooltip(
                    ElementTarget.PreviousSibling,
                    "Delayed tooltip",
                    placement = PopupPlacement.Right,
                    showDelayMs = 500,
                    hideDelayMs = 500,
                )
            }
        }

        PopupCase(
            "Timed",
            "Click the button. Its tooltip should show up for two seconds, at which point it will close, even if " +
                "the mouse stays over the button. Clicking again restarts the timer."
        ) {
            val openCloseStrategy = remember { OpenClosePopupStrategy.timed(2000) }
            Row {
                Button({ openCloseStrategy.showAndStartTimer() }) { Text("Copy") }
                AdvancedTooltip(
                    ElementTarget.PreviousSibling,
                    "Copied!",
                    placementStrategy = remember { PopupPlacementStrategy.of(PopupPlacement.Right) },
                    openCloseStrategy = openCloseStrategy,
                )
            }
        }

        PopupCase(
            "Show and hide animation",
            "Hover over the target. Its popover grows in as it fades in, and it should end up centered under the " +
                "target, not off to one side."
        ) {
            Row {
                PopupTarget("Hover over me")
                AdvancedPopover(
                    ElementTarget.PreviousSibling,
                    Modifier.transition(
                        Transition.group(listOf("opacity", "scale"), PopupVars.TransitionDuration.value())
                    ),
                    hiddenModifier = Modifier.scale(0.5),
                ) {
                    Box(PopoverContentStyle.toModifier()) { SpanText("A popover that grows in") }
                }
            }
        }

        PopupCase(
            "Switching tabs",
            "Click the link to open a new tab, then come back to this one. The tooltip should be closed.\n\n" +
                "Then hover over the target and click the link inside its popover. After coming back, the popover " +
                "should be closed too."
        ) {
            Column(Modifier.gap(0.5.cssRem)) {
                Row {
                    Link(
                        "https://example.com",
                        "Click to open a new tab",
                        openExternalLinksStrategy = OpenLinkStrategy.IN_NEW_TAB
                    )
                    Tooltip(
                        ElementTarget.PreviousSibling,
                        "This tooltip should not remain open after coming back to this page",
                        placement = PopupPlacement.Right
                    )
                }
                Row {
                    PopupTarget("Hover over me")
                    Popover(ElementTarget.PreviousSibling, placement = PopupPlacement.Right, hideDelayMs = 300) {
                        Box(PopoverContentStyle.toModifier()) {
                            Link(
                                "https://example.com",
                                "Click to open a new tab",
                                openExternalLinksStrategy = OpenLinkStrategy.IN_NEW_TAB
                            )
                        }
                    }
                }
            }
        }

        PopupCase(
            "Interactive popover",
            "Hover over the target, then move into the popover. It should stay open while the mouse is over it. " +
                "Click its button and move the mouse away. It should stay open while the button has focus."
        ) {
            Row {
                PopupTarget("Hover over me")
                Popover(ElementTarget.PreviousSibling, placement = PopupPlacement.Right, hideDelayMs = 300) {
                    Column(PopoverContentStyle.toModifier().gap(0.5.cssRem)) {
                        Link("#", "A link")
                        ColorModeButton()
                    }
                }
            }
        }

        PopupCase(
            "Interactive tooltip",
            "Hover over the target, then move into the tooltip. It should stay open while the mouse is over it.\n\n" +
                "In both light and dark mode, its link and button should use colors that suit the tooltip's inverted " +
                "background."
        ) {
            val pageColorModeState = ColorMode.currentState
            Row {
                PopupTarget("Hover over me")
                Tooltip(
                    ElementTarget.PreviousSibling,
                    placement = PopupPlacement.Right,
                    hideDelayMs = 300,
                    keepOpenStrategy = KeepPopupOpenStrategy.onHover(),
                ) {
                    Column(Modifier.padding(0.5.cssRem).gap(0.5.cssRem)) {
                        Link("#", "A link")
                        ColorModeButton(pageColorModeState)
                    }
                }
            }
        }

        PopupCase(
            "Nested popovers",
            "Hover over the target, then move into its popover and over the inner target there. Move into the inner " +
                "popover. Both popovers should stay open while the mouse is over the inner one, and both should " +
                "close once it leaves."
        ) {
            val innerKeepOpenStrategy = remember { KeepPopupOpenStrategy.onHover() + KeepPopupOpenStrategy.onFocus() }
            val outerKeepOpenStrategy = remember {
                KeepPopupOpenStrategy.onHover() + KeepPopupOpenStrategy.onFocus() + innerKeepOpenStrategy.observed()
            }
            Row {
                PopupTarget("Hover over me")
                Popover(
                    ElementTarget.PreviousSibling,
                    placement = PopupPlacement.Right,
                    hideDelayMs = 300,
                    keepOpenStrategy = outerKeepOpenStrategy,
                ) {
                    Box(PopoverContentStyle.toModifier()) {
                        PopupTarget("Inner target")
                        Popover(
                            ElementTarget.PreviousSibling,
                            placement = PopupPlacement.Bottom,
                            hideDelayMs = 300,
                            keepOpenStrategy = innerKeepOpenStrategy,
                        ) {
                            Box(PopoverContentStyle.toModifier()) { SpanText("Inner popover") }
                        }
                    }
                }
            }
        }

        PopupCase(
            "Manual keep open",
            "Hover over the button. Its tooltip should stay open after the mouse leaves, until you click the button."
        ) {
            Row {
                val manualStrat = remember { KeepPopupOpenStrategy.manual() }
                Button(onClick = { manualStrat.shouldKeepOpen = false }) {
                    Text("Click to close tooltip")
                }
                Tooltip(
                    ElementTarget.PreviousSibling,
                    "tooltip",
                    placement = PopupPlacement.Right,
                    keepOpenStrategy = manualStrat
                )
            }
        }

        PopupCase(
            "Content resized while open",
            "Hover over the button, then click it. The tooltip's text changes length, and it should stay centered " +
                "under the button."
        ) {
            var isLong by remember { mutableStateOf(false) }
            Row {
                Button({ isLong = !isLong }) { Text("Toggle tooltip text length") }
                Tooltip(
                    ElementTarget.PreviousSibling,
                    if (isLong) "A much longer tooltip text, which should still be centered" else "Short",
                )
            }
        }

        PopupCase(
            "Content filled in by a ref",
            "Hover over the target. Its tooltip content is filled in by a ref, and the tooltip should still be " +
                "centered under the target."
        ) {
            Row {
                PopupTarget("Hover over me")
                Tooltip(ElementTarget.PreviousSibling, Modifier.maxWidth(300.px)) {
                    Div(TooltipTextContainerStyle.toModifier().toAttrs {
                        ref { element ->
                            element.textContent = "Some text long enough to make the tooltip wide"
                            onDispose { }
                        }
                    })
                }
            }
        }

        PopupCase(
            "Moving target",
            "Show the tooltip, then move the target. The tooltip should follow it. It should also follow the target " +
                "when you scroll the page."
        ) {
            val openCloseStrategy = remember { OpenClosePopupStrategy.manual() }
            var isOpen by remember { mutableStateOf(false) }
            var isShifted by remember { mutableStateOf(false) }
            Column(Modifier.gap(0.5.cssRem)) {
                Row(Modifier.gap(0.3.cssRem)) {
                    Button({
                        isOpen = !isOpen
                        openCloseStrategy.isOpen = isOpen
                    }) { Text(if (isOpen) "Hide tooltip" else "Show tooltip") }
                    Button({ isShifted = !isShifted }) { Text("Move target") }
                }
                Row {
                    PopupTarget("Target", Modifier.margin(left = if (isShifted) 10.cssRem else 0.cssRem))
                    AdvancedTooltip(
                        ElementTarget.PreviousSibling,
                        "Following the target",
                        openCloseStrategy = openCloseStrategy,
                    )
                }
            }
        }

        PopupCase(
            "Custom placement strategy",
            "Hover over the button. Its popover uses a custom placement strategy that puts it at the button's " +
                "bottom right corner. Click the button to change its width. The popover should stay at the corner."
        ) {
            val placementStrategy = remember {
                object : PopupPlacementStrategy() {
                    private var placementElement: HTMLElement? = null

                    override fun init(placementElement: HTMLElement, popupElement: HTMLElement) {
                        this.placementElement = placementElement
                    }

                    override fun calculate(): PositionAndPlacement {
                        val bounds = placementElement!!.getBoundingClientRect()
                        return PositionAndPlacement(Position(top = bounds.bottom.px, left = bounds.right.px))
                    }

                    override fun reset() {
                        placementElement = null
                    }
                }
            }
            var isWide by remember { mutableStateOf(false) }
            Row {
                Button({ isWide = !isWide }) { Text(if (isWide) "A much wider button" else "Button") }
                AdvancedPopover(ElementTarget.PreviousSibling, placementStrategy = placementStrategy) {
                    Box(PopoverContentStyle.toModifier()) { SpanText("Corner") }
                }
            }
        }

        PopupCase(
            "Added under the cursor",
            "Click the button. Its tooltip is only added then, and it should show up even though the mouse is " +
                "already over the button."
        ) {
            var showTooltipOnClick by remember { mutableStateOf(false) }
            Button(
                { showTooltipOnClick = true },
                Modifier.onMouseOut { showTooltipOnClick = false }
                    .onFocusOut { showTooltipOnClick = false }
            ) { Text("Click to show tooltip") }
            if (showTooltipOnClick) {
                Tooltip(
                    ElementTarget.PreviousSibling,
                    "You clicked me!",
                    placement = PopupPlacement.Right,
                )
            }
        }

        PopupCase(
            "Changing and removing",
            "Click the first button a few times. The tooltip should update its count, and disappear at 10. " +
                "\"Reset\" should bring it back."
        ) {
            Row(Modifier.gap(0.3.cssRem)) {
                var count by remember { mutableStateOf(0) }
                Button({ count++ }) { Text("Click to increment popup value") }
                if (count < 10) {
                    Tooltip(
                        ElementTarget.PreviousSibling,
                        "Lorem ipsum $count",
                    )
                }
                Button({ count = 0 }, enabled = count > 0) { Text("Reset") }
            }
        }

        PopupCase(
            "Changing target and placement elements",
            "Hover over the active target element, which will bring up a popup relative to the active placement " +
                "element. Toggles for both are provided to show this can be changed dynamically."
        ) {
            var targetId by remember { mutableStateOf("a") }
            var placementId by remember { mutableStateOf("c") }
            Column(Modifier.fillMaxWidth().gap(0.5.cssRem)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Box(
                        Modifier.id("a").thenIf(targetId == "a", Modifier.fontWeight(FontWeight.Bold))
                    ) { SpanText("Element a") }
                    Box(
                        Modifier.id("b").thenIf(targetId == "b", Modifier.fontWeight(FontWeight.Bold))
                    ) { SpanText("Element b") }
                    Box(
                        Modifier.id("c").thenIf(placementId == "c", Modifier.fontStyle(FontStyle.Italic))
                    ) { SpanText("Element c") }
                    Box(
                        Modifier.id("d").thenIf(placementId == "d", Modifier.fontStyle(FontStyle.Italic))
                    ) { SpanText("Element d") }
                }
                Row(Modifier.gap(0.3.cssRem)) {
                    Button({
                        targetId = if (targetId == "a") "b" else "a"
                    }) { Text("Toggle Target ($targetId)") }
                    Button({
                        placementId = if (placementId == "c") "d" else "c"
                    }) { Text("Toggle Placement ($placementId)") }
                }
            }
            Tooltip(
                ElementTarget.withId(targetId),
                "Popup",
                placement = PopupPlacement.Top,
                placementTarget = ElementTarget.withId(placementId),
            )
        }
    }
}
