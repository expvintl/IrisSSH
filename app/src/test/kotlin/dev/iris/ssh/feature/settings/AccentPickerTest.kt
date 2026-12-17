package dev.iris.ssh.feature.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccentPickerTest {
    @Test
    fun `hex supports paste and keeps leading zeros`() {
        assertEquals(0xFF00695C.toInt(), parseHex(" #00695c "))
        assertEquals(0xFF00695C.toInt(), parseHex("00695C"))
        assertEquals("#000001", formatHex(0xFF000001.toInt()))
    }

    @Test
    fun `incomplete transparent or invalid colors cannot be applied`() {
        listOf("", "#F00", "#00FF00FF", "#GG1122", "+12345", "##00695C").forEach {
            assertNull(parseHex(it))
        }
    }
}
