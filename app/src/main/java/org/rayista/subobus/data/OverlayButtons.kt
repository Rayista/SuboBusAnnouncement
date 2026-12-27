package org.rayista.subobus.data

/** 悬浮窗上可以显示的主界面按钮（用稳定 id 存设置，不随语言变化）。 */
object OverlayButton {
    const val ANNOUNCE = "announce"
    const val STOP = "stop"
    const val REPEAT = "repeat"
    const val SETTINGS = "settings"
    const val DIRECTION = "direction"
    const val KEYPAD = "keypad"
    const val PREV = "prev"
    const val NEXT = "next"
}

val OVERLAY_BUTTON_IDS: List<String> = listOf(
    OverlayButton.ANNOUNCE,
    OverlayButton.STOP,
    OverlayButton.REPEAT,
    OverlayButton.SETTINGS,
    OverlayButton.DIRECTION,
    OverlayButton.KEYPAD,
    OverlayButton.PREV,
    OverlayButton.NEXT
)

/** 默认和以前一样：报站、终止、上一站、下一站。 */
val DEFAULT_OVERLAY_BUTTONS: Set<String> = setOf(
    OverlayButton.ANNOUNCE,
    OverlayButton.STOP,
    OverlayButton.PREV,
    OverlayButton.NEXT
)
