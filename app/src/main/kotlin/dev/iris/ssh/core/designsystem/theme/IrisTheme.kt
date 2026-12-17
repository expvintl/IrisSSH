package dev.iris.ssh.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

data class IrisBarColors(val background: Color, val foreground: Color)

val LocalIrisBarColors = staticCompositionLocalOf { IrisBarColors(IrisColors.Primary, Color.White) }

/**
 * IrisSSH 的 Material 2 主题入口。
 *
 * 只使用 `androidx.compose.material`（M2），不引入 `material3`、不使用动态取色。
 * 终端画布颜色由终端配色单独管理，不跟随这里的 colors。
 */
@Composable
fun IrisTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accentArgb: Int? = null,
    content: @Composable () -> Unit,
) {
    val colors = remember(darkTheme, accentArgb) { IrisColors.palette(darkTheme, accentArgb) }
    val bar = remember(darkTheme, accentArgb) {
        val background = accentArgb?.let { Color(it).copy(alpha = 1f) } ?: colors.primary
        IrisBarColors(background, IrisColors.foreground(background))
    }
    CompositionLocalProvider(LocalIrisBarColors provides bar) {
        MaterialTheme(colors = colors, typography = IrisTypography, shapes = IrisShapes, content = content)
    }
}
