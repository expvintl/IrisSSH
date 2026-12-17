package dev.iris.ssh.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AccentContrastTest {
    @Test
    fun `reset restores both original palettes`() {
        assertSame(IrisColors.Light, IrisColors.palette(false, null))
        assertSame(IrisColors.Dark, IrisColors.palette(true, null))
    }

    @Test
    fun `extreme and midtone accents keep foregrounds legible`() {
        for (dark in listOf(true, false)) {
            for (argb in listOf(0xFF000000, 0xFFFFFFFF, 0xFFFFEE00, 0xFF777777, 0xFF001155)) {
                val accent = Color(argb)
                val palette = IrisColors.palette(dark, argb.toInt())
                checkContrast(accent, IrisColors.foreground(accent))
                checkContrast(palette.primary, palette.background)
                checkContrast(palette.primary, palette.onPrimary)
            }
        }
    }

    private fun checkContrast(a: Color, b: Color) {
        val first = a.luminance() + 0.05f
        val second = b.luminance() + 0.05f
        assertTrue(maxOf(first, second) / minOf(first, second) >= 4.5f)
    }
}
