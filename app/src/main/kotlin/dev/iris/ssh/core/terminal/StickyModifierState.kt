package dev.iris.ssh.core.terminal

import dev.iris.ssh.core.model.ModifierKey
import dev.iris.ssh.core.model.ModifierSnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import org.connectbot.terminal.ModifierManager

/**
 * 快捷栏修饰键状态机：单击 = 单次粘滞（ARMED），双击 = 锁定（LOCKED）。
 *
 * 同时实现 termlib 的 [ModifierManager]，这样软键盘/硬件键盘输入也会带上粘滞修饰键
 * （例如：点 CTRL 后在软键盘按 c → 0x03）。termlib 在每次按键后会调用 [clearTransients]。
 */
class StickyModifierState : ModifierManager {
    private val _snapshot = MutableStateFlow(ModifierSnapshot())
    val snapshot: StateFlow<ModifierSnapshot> = _snapshot

    val bits: Int get() = _snapshot.value.bits

    /** 单击：OFF → ARMED；ARMED → OFF；LOCKED → OFF。 */
    fun toggle(key: ModifierKey) {
        _snapshot.update { s ->
            when {
                key in s.locked -> s.copy(locked = s.locked - key)
                key in s.armed -> s.copy(armed = s.armed - key)
                else -> s.copy(armed = s.armed + key)
            }
        }
    }

    /** 双击：ARMED/无 → LOCKED；已 LOCKED → 解除。 */
    fun toggleLock(key: ModifierKey) {
        _snapshot.update { s ->
            if (key in s.locked) {
                s.copy(locked = s.locked - key, armed = s.armed - key)
            } else {
                s.copy(armed = s.armed - key, locked = s.locked + key)
            }
        }
    }

    fun reset() {
        _snapshot.value = ModifierSnapshot()
    }

    override fun isCtrlActive(): Boolean = active(ModifierKey.CTRL)

    override fun isAltActive(): Boolean = active(ModifierKey.ALT)

    override fun isShiftActive(): Boolean = active(ModifierKey.SHIFT)

    override fun clearTransients() {
        _snapshot.update { s -> if (s.armed.isEmpty()) s else s.copy(armed = emptySet()) }
    }

    private fun active(key: ModifierKey): Boolean {
        val s = _snapshot.value
        return key in s.armed || key in s.locked
    }
}

