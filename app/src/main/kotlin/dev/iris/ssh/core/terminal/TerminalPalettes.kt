package dev.iris.ssh.core.terminal

import dev.iris.ssh.core.model.TerminalPaletteInfo

/** 终端配色（与 App 的 Material 2 主题完全独立）。颜色均为 ARGB。 */
data class TerminalPalette(
    val id: String,
    val name: String,
    val foreground: Int,
    val background: Int,
    val cursor: Int,
    val selectionBackground: Int,
    val ansi: IntArray,
) {
    init {
        require(ansi.size == 16) { "ANSI palette must have exactly 16 colors" }
    }
}

object TerminalPalettes {
    private val solarizedAnsi = intArrayOf(
        0xFF073642.toInt(), 0xFFDC322F.toInt(), 0xFF859900.toInt(), 0xFFB58900.toInt(),
        0xFF268BD2.toInt(), 0xFFD33682.toInt(), 0xFF2AA198.toInt(), 0xFFEEE8D5.toInt(),
        0xFF002B36.toInt(), 0xFFCB4B16.toInt(), 0xFF586E75.toInt(), 0xFF657B83.toInt(),
        0xFF839496.toInt(), 0xFF6C71C4.toInt(), 0xFF93A1A1.toInt(), 0xFFFDF6E3.toInt(),
    )

    val SolarizedDark = TerminalPalette(
        id = "solarized-dark",
        name = "Solarized Dark",
        foreground = 0xFF839496.toInt(),
        background = 0xFF002B36.toInt(),
        cursor = 0xFF93A1A1.toInt(),
        selectionBackground = 0xFF073642.toInt(),
        ansi = solarizedAnsi,
    )

    val SolarizedLight = TerminalPalette(
        id = "solarized-light",
        name = "Solarized Light",
        foreground = 0xFF657B83.toInt(),
        background = 0xFFFDF6E3.toInt(),
        cursor = 0xFF586E75.toInt(),
        selectionBackground = 0xFFEEE8D5.toInt(),
        ansi = solarizedAnsi,
    )

    val Dracula = TerminalPalette(
        id = "dracula",
        name = "Dracula",
        foreground = 0xFFF8F8F2.toInt(),
        background = 0xFF282A36.toInt(),
        cursor = 0xFFF8F8F2.toInt(),
        selectionBackground = 0xFF44475A.toInt(),
        ansi = intArrayOf(
            0xFF21222C.toInt(), 0xFFFF5555.toInt(), 0xFF50FA7B.toInt(), 0xFFF1FA8C.toInt(),
            0xFFBD93F9.toInt(), 0xFFFF79C6.toInt(), 0xFF8BE9FD.toInt(), 0xFFF8F8F2.toInt(),
            0xFF6272A4.toInt(), 0xFFFF6E6E.toInt(), 0xFF69FF94.toInt(), 0xFFFFFFA5.toInt(),
            0xFFD6ACFF.toInt(), 0xFFFF92DF.toInt(), 0xFFA4FFFF.toInt(), 0xFFFFFFFF.toInt(),
        ),
    )

    val CatppuccinMocha = TerminalPalette(
        id = "catppuccin-mocha",
        name = "Catppuccin Mocha",
        foreground = 0xFFCDD6F4.toInt(),
        background = 0xFF1E1E2E.toInt(),
        cursor = 0xFFF5E0DC.toInt(),
        selectionBackground = 0xFF585B70.toInt(),
        ansi = intArrayOf(
            0xFF45475A.toInt(), 0xFFF38BA8.toInt(), 0xFFA6E3A1.toInt(), 0xFFF9E2AF.toInt(),
            0xFF89B4FA.toInt(), 0xFFF5C2E7.toInt(), 0xFF94E2D5.toInt(), 0xFFA6ADC8.toInt(),
            0xFF585B70.toInt(), 0xFFF37799.toInt(), 0xFF89D88B.toInt(), 0xFFEBD391.toInt(),
            0xFF74A8FC.toInt(), 0xFFF2AEDE.toInt(), 0xFF6BD7CA.toInt(), 0xFFBAC2DE.toInt(),
        ),
    )

    val CatppuccinLatte = TerminalPalette(
        id = "catppuccin-latte",
        name = "Catppuccin Latte",
        foreground = 0xFF4C4F69.toInt(),
        background = 0xFFEFF1F5.toInt(),
        cursor = 0xFFDC8A78.toInt(),
        selectionBackground = 0xFFACB0BE.toInt(),
        ansi = intArrayOf(
            0xFF5C5F77.toInt(), 0xFFD20F39.toInt(), 0xFF40A02B.toInt(), 0xFFDF8E1D.toInt(),
            0xFF1E66F5.toInt(), 0xFFEA76CB.toInt(), 0xFF179299.toInt(), 0xFFACB0BE.toInt(),
            0xFF6C6F85.toInt(), 0xFFDE293E.toInt(), 0xFF49AF3D.toInt(), 0xFFEEA02D.toInt(),
            0xFF456EFF.toInt(), 0xFFFE85D8.toInt(), 0xFF2D9FA8.toInt(), 0xFFBCC0CC.toInt(),
        ),
    )

    val TokyoNight = TerminalPalette(
        id = "tokyo-night",
        name = "Tokyo Night",
        foreground = 0xFFC0CAF5.toInt(),
        background = 0xFF1A1B26.toInt(),
        cursor = 0xFFC0CAF5.toInt(),
        selectionBackground = 0xFF283457.toInt(),
        ansi = intArrayOf(
            0xFF15161E.toInt(), 0xFFF7768E.toInt(), 0xFF9ECE6A.toInt(), 0xFFE0AF68.toInt(),
            0xFF7AA2F7.toInt(), 0xFFBB9AF7.toInt(), 0xFF7DCFFF.toInt(), 0xFFA9B1D6.toInt(),
            0xFF414868.toInt(), 0xFFFF899D.toInt(), 0xFF9FE044.toInt(), 0xFFFABA4A.toInt(),
            0xFF8DB0FF.toInt(), 0xFFC7A9FF.toInt(), 0xFFA4DAFF.toInt(), 0xFFC0CAF5.toInt(),
        ),
    )

    val Nord = TerminalPalette(
        id = "nord",
        name = "Nord",
        foreground = 0xFFD8DEE9.toInt(),
        background = 0xFF2E3440.toInt(),
        cursor = 0xFFD8DEE9.toInt(),
        selectionBackground = 0xFF434C5E.toInt(),
        ansi = intArrayOf(
            0xFF3B4252.toInt(), 0xFFBF616A.toInt(), 0xFFA3BE8C.toInt(), 0xFFEBCB8B.toInt(),
            0xFF81A1C1.toInt(), 0xFFB48EAD.toInt(), 0xFF88C0D0.toInt(), 0xFFE5E9F0.toInt(),
            0xFF4C566A.toInt(), 0xFFBF616A.toInt(), 0xFFA3BE8C.toInt(), 0xFFEBCB8B.toInt(),
            0xFF81A1C1.toInt(), 0xFFB48EAD.toInt(), 0xFF8FBCBB.toInt(), 0xFFECEFF4.toInt(),
        ),
    )

    val OneDark = TerminalPalette(
        id = "one-dark",
        name = "One Dark",
        foreground = 0xFFABB2BF.toInt(),
        background = 0xFF282C34.toInt(),
        cursor = 0xFF528BFF.toInt(),
        selectionBackground = 0xFF3E4451.toInt(),
        ansi = intArrayOf(
            0xFF1E2127.toInt(), 0xFFE06C75.toInt(), 0xFF98C379.toInt(), 0xFFD19A66.toInt(),
            0xFF61AFEF.toInt(), 0xFFC678DD.toInt(), 0xFF56B6C2.toInt(), 0xFFABB2BF.toInt(),
            0xFF5C6370.toInt(), 0xFFE06C75.toInt(), 0xFF98C379.toInt(), 0xFFD19A66.toInt(),
            0xFF61AFEF.toInt(), 0xFFC678DD.toInt(), 0xFF56B6C2.toInt(), 0xFFFFFFFF.toInt(),
        ),
    )

    val GruvboxDark = TerminalPalette(
        id = "gruvbox-dark",
        name = "Gruvbox Dark",
        foreground = 0xFFEBDBB2.toInt(),
        background = 0xFF282828.toInt(),
        cursor = 0xFFEBDBB2.toInt(),
        selectionBackground = 0xFF504945.toInt(),
        ansi = intArrayOf(
            0xFF282828.toInt(), 0xFFCC241D.toInt(), 0xFF98971A.toInt(), 0xFFD79921.toInt(),
            0xFF458588.toInt(), 0xFFB16286.toInt(), 0xFF689D6A.toInt(), 0xFFA89984.toInt(),
            0xFF928374.toInt(), 0xFFFB4934.toInt(), 0xFFB8BB26.toInt(), 0xFFFABD2F.toInt(),
            0xFF83A598.toInt(), 0xFFD3869B.toInt(), 0xFF8EC07C.toInt(), 0xFFEBDBB2.toInt(),
        ),
    )

    val RosePine = TerminalPalette(
        id = "rose-pine",
        name = "Rosé Pine",
        foreground = 0xFFE0DEF4.toInt(),
        background = 0xFF191724.toInt(),
        cursor = 0xFF524F67.toInt(),
        selectionBackground = 0xFF403D52.toInt(),
        ansi = intArrayOf(
            0xFF26233A.toInt(), 0xFFEB6F92.toInt(), 0xFF31748F.toInt(), 0xFFF6C177.toInt(),
            0xFF9CCFD8.toInt(), 0xFFC4A7E7.toInt(), 0xFFEBBCBA.toInt(), 0xFFE0DEF4.toInt(),
            0xFF6E6A86.toInt(), 0xFFEB6F92.toInt(), 0xFF31748F.toInt(), 0xFFF6C177.toInt(),
            0xFF9CCFD8.toInt(), 0xFFC4A7E7.toInt(), 0xFFEBBCBA.toInt(), 0xFFE0DEF4.toInt(),
        ),
    )

    val Monokai = TerminalPalette(
        id = "monokai",
        name = "Monokai",
        foreground = 0xFFF8F8F2.toInt(),
        background = 0xFF272822.toInt(),
        cursor = 0xFFF8F8F0.toInt(),
        selectionBackground = 0xFF49483E.toInt(),
        ansi = intArrayOf(
            0xFF272822.toInt(), 0xFFF92672.toInt(), 0xFFA6E22E.toInt(), 0xFFF4BF75.toInt(),
            0xFF66D9EF.toInt(), 0xFFAE81FF.toInt(), 0xFFA1EFE4.toInt(), 0xFFF8F8F2.toInt(),
            0xFF75715E.toInt(), 0xFFF92672.toInt(), 0xFFA6E22E.toInt(), 0xFFF4BF75.toInt(),
            0xFF66D9EF.toInt(), 0xFFAE81FF.toInt(), 0xFFA1EFE4.toInt(), 0xFFF9F8F5.toInt(),
        ),
    )

    val HighContrast = TerminalPalette(
        id = "high-contrast",
        name = "纯黑高对比",
        foreground = 0xFFFFFFFF.toInt(),
        background = 0xFF000000.toInt(),
        cursor = 0xFFFFFFFF.toInt(),
        selectionBackground = 0xFF333333.toInt(),
        ansi = intArrayOf(
            0xFF000000.toInt(), 0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFFFFFF00.toInt(),
            0xFF0000FF.toInt(), 0xFFFF00FF.toInt(), 0xFF00FFFF.toInt(), 0xFFFFFFFF.toInt(),
            0xFF808080.toInt(), 0xFFFF5555.toInt(), 0xFF55FF55.toInt(), 0xFFFFFF55.toInt(),
            0xFF5555FF.toInt(), 0xFFFF55FF.toInt(), 0xFF55FFFF.toInt(), 0xFFFFFFFF.toInt(),
        ),
    )

    val all: List<TerminalPalette> = listOf(
        SolarizedDark,
        SolarizedLight,
        Dracula,
        CatppuccinMocha,
        CatppuccinLatte,
        TokyoNight,
        Nord,
        OneDark,
        GruvboxDark,
        RosePine,
        Monokai,
        HighContrast,
    )

    val default: TerminalPalette = SolarizedDark

    fun byId(id: String): TerminalPalette = all.firstOrNull { it.id == id } ?: default

    fun infos(): List<TerminalPaletteInfo> = all.map { TerminalPaletteInfo(it.id, it.name) }
}
