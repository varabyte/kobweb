package com.varabyte.kobweb.silk.components.overlay

import com.varabyte.kobweb.browser.dom.DocumentVisibilityState
import com.varabyte.kobweb.browser.dom.visibilityState
import com.varabyte.kobweb.browser.events.EventListenerManager
import kotlinx.browser.document
import kotlinx.browser.window
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.flow.onEach
import org.w3c.dom.HTMLElement

enum class OpenClose {
    OPEN,
    CLOSE,
}

/**
 * A contract for a strategy that determines when a popup should open or close.
 *
 * The strategy will be informed about some target element, which represents the element that the popup is anchored to.
 * In other words, interaction with that element is what should trigger the popup to open or close.
 *
 * Children classes should implement this and fire [emitRequest] when they want to request opening or closing the popup.
 */
abstract class OpenClosePopupStrategy {
    companion object; // Declared so we can extend it with strategies

    private val _requestFlow = MutableStateFlow(OpenClose.CLOSE)

    val requestFlow: StateFlow<OpenClose> = _requestFlow.asStateFlow()

    /**
     * Initialize this strategy with some target element.
     *
     * This is *not* the element that represents the popup itself, but rather the element that the popup is anchored to.
     */
    open fun init(targetElement: HTMLElement) = Unit

    /**
     * Release resources (if necessary) allocated by [init].
     *
     * This is called when the strategy is detached from its target element, either because the popup is going away or
     * because it's moving to a different target, in which case [init] is called again afterwards.
     *
     * If this strategy's requests only come from listeners registered on the target element, consider requesting
     * [OpenClose.CLOSE] here. Otherwise, a popup those listeners opened could be left open, since nothing else would
     * close it.
     */
    open fun reset() = Unit

    protected fun emitRequest(request: OpenClose) {
        _requestFlow.tryEmit(request)
    }
}

/** A readable convenience property that queries the underlying state flow. */
val OpenClosePopupStrategy.isOpen: Boolean get() = requestFlow.value == OpenClose.OPEN

/**
 * A strategy that opens the popup when the cursor enters some target element and closes it when the cursor leaves.
 */
fun OpenClosePopupStrategy.Companion.onHover() = object : OpenClosePopupStrategy() {
    private var manager: EventListenerManager? = null
    private var documentManager: EventListenerManager? = null

    override fun init(targetElement: HTMLElement) {
        manager = EventListenerManager(targetElement).apply {
            addEventListener("mouseenter") { emitRequest(OpenClose.OPEN) }
            addEventListener("mouseleave") { emitRequest(OpenClose.CLOSE) }
            if (targetElement.matches(":hover")) emitRequest(OpenClose.OPEN)
        }

        // Leaving the page doesn't end a hover for touch screens. They send a mouseenter when you tap, but no
        // mouseleave until you tap somewhere else, so a link that opens a new tab would still have its popup open on
        // return.
        documentManager = EventListenerManager(document).apply {
            addEventListener("visibilitychange") {
                if (document.visibilityState == DocumentVisibilityState.HIDDEN) emitRequest(OpenClose.CLOSE)
            }
        }
    }

    override fun reset() {
        manager!!.clearAllListeners()
        manager = null
        documentManager!!.clearAllListeners()
        documentManager = null
        // Without its listeners, nothing could end a hover that's in progress
        emitRequest(OpenClose.CLOSE)
    }
}

/**
 * A strategy that opens the popup when an element gains focus and closes it when it loses focus.
 */
fun OpenClosePopupStrategy.Companion.onFocus() = object : OpenClosePopupStrategy() {
    private var manager: EventListenerManager? = null

    override fun init(targetElement: HTMLElement) {
        manager = EventListenerManager(targetElement).apply {
            addEventListener("focusin") { emitRequest(OpenClose.OPEN) }
            addEventListener("focusout") {
                // The `focusout` event can be triggered by the browser tab/window losing focus, which we do not want to
                // treat as a close event. If you don't check for this and click on an element (with a popup) that opens
                // a new tab, you'll see the popup open when you switch back to the page.
                if (document.hasFocus()) {
                    emitRequest(OpenClose.CLOSE)
                }
            }
            if (targetElement.contains(document.activeElement)) emitRequest(OpenClose.OPEN)
        }
    }

    override fun reset() {
        manager!!.clearAllListeners()
        manager = null
        // Without its listeners, nothing could end a focus that's in progress
        emitRequest(OpenClose.CLOSE)
    }
}

class ManualOpenClosePopupStrategy internal constructor() : OpenClosePopupStrategy() {
    var isOpen: Boolean
        get() = requestFlow.value == OpenClose.OPEN
        set(value) {
            emitRequest(if (value) OpenClose.OPEN else OpenClose.CLOSE)
        }
}

/**
 * A strategy that allows the user to manually control when a popup should open or close.
 */
fun OpenClosePopupStrategy.Companion.manual() = ManualOpenClosePopupStrategy()

class TimedOpenClosePopupStrategy internal constructor(val timeoutMs: Int) : OpenClosePopupStrategy() {
    private var timeoutHandle: Int? = null

    /**
     * Show the popup and kick off a timer.
     *
     * If a second call to this method is made before the timer expires, the timer will be reset.
     *
     * The user can also call [stopEarly] to stop the timer early and hide the popup immediately.
     */
    fun showAndStartTimer() {
        timeoutHandle?.let { window.clearTimeout(it) }
        emitRequest(OpenClose.OPEN)
        timeoutHandle = window.setTimeout({
            emitRequest(OpenClose.CLOSE)
            timeoutHandle = null
        }, timeoutMs)
    }

    /**
     * Interrupt the timer, if running, and hide the popup immediately.
     *
     * If the popup is already hidden, this method is a no-op.
     */
    fun stopEarly() {
        if (timeoutHandle != null) {
            window.clearTimeout(timeoutHandle!!)
            emitRequest(OpenClose.CLOSE)
            timeoutHandle = null
        }
    }
}

/**
 * A strategy that opens when the user starts a timer and then closes when the timer expires.
 */
fun OpenClosePopupStrategy.Companion.timed(timeoutMs: Int) = TimedOpenClosePopupStrategy(timeoutMs)


/**
 * A [KeepPopupOpenStrategy] that combines multiple orthogonal strategies into one.
 *
 * If any single strategy requests that the popup should open, then the popup will open. If any strategy requests that
 * the popup should close, then it will close. In other words, this is not a democratic strategy but rather a
 * dictatorial one.
 */
fun OpenClosePopupStrategy.Companion.combine(vararg strategies: OpenClosePopupStrategy) =
    object : OpenClosePopupStrategy() {
        init {
            strategies
                .map { it.requestFlow }
                .merge()
                .onEach { emitRequest(it) }
                .launchIn(CoroutineScope(window.asCoroutineDispatcher()))
        }

        override fun init(targetElement: HTMLElement) {
            strategies.forEach { it.init(targetElement) }
        }

        override fun reset() {
            strategies.forEach { it.reset() }
        }
    }

operator fun OpenClosePopupStrategy.plus(other: OpenClosePopupStrategy) = OpenClosePopupStrategy.combine(this, other)
