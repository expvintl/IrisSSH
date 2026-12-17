package dev.iris.ssh.core.terminal

import org.junit.Assert.assertEquals
import org.junit.Test

class TerminalTypesTest {
    @Test
    fun `normalize keeps supported types and falls back to default`() {
        assertEquals("xterm-256color", TerminalTypes.DEFAULT)
        assertEquals("vt100", TerminalTypes.normalize("vt100"))
        assertEquals("linux", TerminalTypes.normalize("linux"))
        assertEquals("xterm-256color", TerminalTypes.normalize("unknown"))
        assertEquals("xterm-256color", TerminalTypes.normalize(null))
    }
}
