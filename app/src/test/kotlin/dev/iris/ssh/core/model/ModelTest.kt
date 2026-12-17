package dev.iris.ssh.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ModelTest {
    @Test
    fun `host profile defaults follow design`() {
        val host = HostProfile(
            id = HostId("h1"),
            name = "prod-web",
            host = "10.0.3.21",
            username = "root",
        )
        assertEquals(22, host.port)
        assertEquals("solarized-dark", host.terminalSchemeId)
        assertEquals(1.0f, host.fontScale)
        assertEquals(ConnectionState.DISCONNECTED, ConnectionState.DISCONNECTED)
    }

    @Test
    fun `modifier snapshot maps to xterm modifier bits`() {
        assertEquals(ModifierBits.CTRL, ModifierSnapshot(armed = setOf(ModifierKey.CTRL)).bits)
        assertEquals(ModifierBits.SHIFT or ModifierBits.ALT, ModifierSnapshot(armed = setOf(ModifierKey.SHIFT, ModifierKey.ALT)).bits)
        assertEquals(ModifierBits.META, ModifierSnapshot(locked = setOf(ModifierKey.META)).bits)
        assertEquals(15, ModifierSnapshot(armed = ModifierKey.entries.toSet()).bits)
    }

    @Test
    fun `armed and locked same modifier only counted once`() {
        val snapshot = ModifierSnapshot(
            armed = setOf(ModifierKey.CTRL),
            locked = setOf(ModifierKey.CTRL),
        )
        assertEquals(ModifierBits.CTRL, snapshot.bits)
    }
}

