package dev.iris.ssh.core.terminal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class TerminalPalettesTest {
    @Test
    fun `built-in palettes follow the design set`() {
        assertEquals(12, TerminalPalettes.all.size)
        assertEquals(
            listOf(
                "solarized-dark",
                "solarized-light",
                "dracula",
                "catppuccin-mocha",
                "catppuccin-latte",
                "tokyo-night",
                "nord",
                "one-dark",
                "gruvbox-dark",
                "rose-pine",
                "monokai",
                "high-contrast",
            ),
            TerminalPalettes.all.map { it.id },
        )
        assertEquals(16, TerminalPalettes.SolarizedDark.ansi.size)
        assertSame(TerminalPalettes.SolarizedDark, TerminalPalettes.byId("solarized-dark"))
        assertSame(TerminalPalettes.default, TerminalPalettes.byId("does-not-exist"))
    }
}
