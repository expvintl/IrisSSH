package dev.iris.ssh.core.terminal

import dev.iris.ssh.core.model.ModifierBits
import dev.iris.ssh.core.model.ModifierKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StickyModifierStateTest {
    @Test
    fun `single tap arms a modifier and termlib clearTransients consumes it`() {
        val sticky = StickyModifierState()
        sticky.toggle(ModifierKey.CTRL)
        assertEquals(ModifierBits.CTRL, sticky.bits)
        assertTrue(sticky.isCtrlActive())
        sticky.clearTransients()
        assertEquals(0, sticky.bits)
        assertFalse(sticky.isCtrlActive())
    }

    @Test
    fun `lock survives clearTransients until tapped again`() {
        val sticky = StickyModifierState()
        sticky.toggleLock(ModifierKey.SHIFT)
        assertEquals(ModifierBits.SHIFT, sticky.bits)
        sticky.clearTransients()
        assertEquals(ModifierBits.SHIFT, sticky.bits)
        sticky.toggle(ModifierKey.SHIFT)
        assertEquals(0, sticky.bits)
    }

    @Test
    fun `multiple armed modifiers combine into xterm bits`() {
        val sticky = StickyModifierState()
        sticky.toggle(ModifierKey.SHIFT)
        sticky.toggle(ModifierKey.CTRL)
        sticky.toggleLock(ModifierKey.ALT)
        assertEquals(ModifierBits.SHIFT or ModifierBits.CTRL or ModifierBits.ALT, sticky.bits)
        sticky.clearTransients()
        assertEquals(ModifierBits.ALT, sticky.bits)
    }
}
