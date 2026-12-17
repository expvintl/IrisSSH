package dev.iris.ssh.core.designsystem.theme

import androidx.compose.material.Colors
import androidx.compose.material.darkColors
import androidx.compose.material.lightColors
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp

/**
 * Material Design 2 固定色板（不使用 M3 动态取色）。
 * 暗色 elevation overlay 由 M2 组件按 0/5/7/8/9/11/12/14/15/16% 自动叠加。
 */
object IrisColors {
    fun foreground(background: Color): Color {
        val luminance = background.luminance() + 0.05f
        return if (luminance / 0.05f >= 1.05f / luminance) Color.Black else Color.White
    }

    // 顶栏保留用户的 HEX，文字和控件在浅色/深色表面上使用同色系的可读色。
    fun readableAccent(accent: Color, surface: Color): Color {
        val base = surface.luminance() + 0.05f
        val target = foreground(surface)
        for (step in 0..32) {
            val color = lerp(accent, target, step / 32f)
            val ink = color.luminance() + 0.05f
            if (maxOf(base, ink) / minOf(base, ink) >= 4.5f) return color
        }
        return target
    }

    fun palette(darkTheme: Boolean, accentArgb: Int?): Colors {
        val base = if (darkTheme) Dark else Light
        if (accentArgb == null) return base
        val accent = Color(accentArgb).copy(alpha = 1f)
        val ink = readableAccent(accent, base.background)
        return base.copy(
            primary = ink,
            primaryVariant = lerp(ink, Color.Black, 0.2f),
            onPrimary = foreground(ink),
            secondary = ink,
            secondaryVariant = lerp(ink, Color.Black, 0.2f),
            onSecondary = foreground(ink),
        )
    }

    val Primary = Color(0xFF00695C)
    val PrimaryVariant = Color(0xFF004D40)
    val Secondary = Color(0xFF455A64)
    val SecondaryVariant = Color(0xFF37474F)

    val PrimaryDark = Color(0xFF4DB6AC)
    val PrimaryVariantDark = Color(0xFF00695C)
    val SecondaryDark = Color(0xFF90A4AE)
    val SecondaryVariantDark = Color(0xFF455A64)

    val BackgroundLight = Color(0xFFFAFAFA)
    val SurfaceLight = Color(0xFFFFFFFF)
    val OnSurfaceLight = Color(0xFF212121)
    val BackgroundDark = Color(0xFF121212)
    val SurfaceDark = Color(0xFF121212)
    val OnSurfaceDark = Color(0xFFFFFFFF)

    val Error = Color(0xFFB00020)
    val ErrorDark = Color(0xFFCF6679)

    val Light: Colors = lightColors(
        primary = Primary,
        primaryVariant = PrimaryVariant,
        secondary = Secondary,
        secondaryVariant = SecondaryVariant,
        background = BackgroundLight,
        surface = SurfaceLight,
        error = Error,
        onPrimary = Color.White,
        onSecondary = Color.White,
        onBackground = OnSurfaceLight,
        onSurface = OnSurfaceLight,
        onError = Color.White,
    )

    val Dark: Colors = darkColors(
        primary = PrimaryDark,
        primaryVariant = PrimaryVariantDark,
        secondary = SecondaryDark,
        secondaryVariant = SecondaryVariantDark,
        background = BackgroundDark,
        surface = SurfaceDark,
        error = ErrorDark,
        onPrimary = Color.Black,
        onSecondary = Color.Black,
        onBackground = OnSurfaceDark,
        onSurface = OnSurfaceDark,
        onError = Color.Black,
    )
}
