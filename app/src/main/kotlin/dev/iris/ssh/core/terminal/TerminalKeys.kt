package dev.iris.ssh.core.terminal

import org.connectbot.terminal.VTermKey

/** 逻辑键常量（与 termlib 的 VTermKey 对齐，避免 feature 模块直接依赖 termlib 类型）。 */
object TerminalKeys {
    const val ENTER = VTermKey.ENTER
    const val TAB = VTermKey.TAB
    const val BACKSPACE = VTermKey.BACKSPACE
    const val ESCAPE = VTermKey.ESCAPE
    const val UP = VTermKey.UP
    const val DOWN = VTermKey.DOWN
    const val LEFT = VTermKey.LEFT
    const val RIGHT = VTermKey.RIGHT
    const val INS = VTermKey.INS
    const val DEL = VTermKey.DEL
    const val HOME = VTermKey.HOME
    const val END = VTermKey.END
    const val PAGEUP = VTermKey.PAGEUP
    const val PAGEDOWN = VTermKey.PAGEDOWN
    const val F1 = VTermKey.FUNCTION_1
    const val F2 = VTermKey.FUNCTION_2
    const val F3 = VTermKey.FUNCTION_3
    const val F4 = VTermKey.FUNCTION_4
    const val F5 = VTermKey.FUNCTION_5
    const val F6 = VTermKey.FUNCTION_6
    const val F7 = VTermKey.FUNCTION_7
    const val F8 = VTermKey.FUNCTION_8
    const val F9 = VTermKey.FUNCTION_9
    const val F10 = VTermKey.FUNCTION_10
    const val F11 = VTermKey.FUNCTION_11
    const val F12 = VTermKey.FUNCTION_12
}

