package dev.iris.ssh.core.model

/** 与 xterm 修饰位对齐：1=Shift 2=Alt 4=Ctrl 8=Meta。 */
object ModifierBits {
    const val NONE = 0
    const val SHIFT = 1
    const val ALT = 2
    const val CTRL = 4
    const val META = 8
}

enum class ModifierKey { SHIFT, CTRL, ALT, META }

/**
 * 快捷栏修饰键状态。
 *
 * armed = 单次粘滞（下一次按键后清除）；locked = 锁定（持续生效直到再次点击）。
 */
data class ModifierSnapshot(
    val armed: Set<ModifierKey> = emptySet(),
    val locked: Set<ModifierKey> = emptySet(),
) {
    private fun isActive(key: ModifierKey): Boolean = key in armed || key in locked

    val bits: Int
        get() = (if (isActive(ModifierKey.SHIFT)) ModifierBits.SHIFT else 0) or
            (if (isActive(ModifierKey.ALT)) ModifierBits.ALT else 0) or
            (if (isActive(ModifierKey.CTRL)) ModifierBits.CTRL else 0) or
            (if (isActive(ModifierKey.META)) ModifierBits.META else 0)
}

