package dev.iris.ssh.core.designsystem.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IrisTokensTest {
    @Test
    fun `light and dark palettes use fixed M2 brand colors`() {
        assertEquals(Color(0xFF00695C), IrisColors.Light.primary)
        assertEquals(Color(0xFF4DB6AC), IrisColors.Dark.primary)
        assertEquals(Color(0xFF121212), IrisColors.Dark.background)
        assertTrue(IrisColors.Light.isLight)
        assertFalse(IrisColors.Dark.isLight)
    }

    @Test
    fun `card corner radius stays at M2 4dp`() {
        assertEquals(4f, IrisDimens.CardRadius.value)
        assertEquals(1f, IrisElevation.CardResting.value)
    }
}

