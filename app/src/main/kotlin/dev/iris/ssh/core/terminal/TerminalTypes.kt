package dev.iris.ssh.core.terminal

/**
 * 终端类型：SSH PTY 请求时通过 TERM 环境变量告知远端程序本端模拟的终端能力。
 *
 * 默认 [DEFAULT]（xterm-256color）与 termlib/libvterm 的能力最匹配，兼容绝大多数服务器；
 * 仅在远端缺少对应 terminfo 或运行特定老系统/程序时才需要切换。
 */
object TerminalTypes {
    const val DEFAULT = "xterm-256color"

    /** id（即发送给远端的 TERM 值）与设置页展示名，默认项在最前。 */
    val options: List<Pair<String, String>> = listOf(
        "xterm-256color" to "xterm-256color（推荐）",
        "xterm" to "xterm",
        "xterm-color" to "xterm-color",
        "linux" to "linux",
        "vt100" to "vt100",
    )

    fun normalize(value: String?): String =
        options.firstOrNull { it.first == value }?.first ?: DEFAULT
}
