package dev.iris.ssh.core.model

/** 终端网格尺寸；像素尺寸用于向远端声明窗口大小。 */
data class TerminalSize(
    val rows: Int,
    val cols: Int,
    val widthPx: Int = 0,
    val heightPx: Int = 0,
)

/** 跳板链中的一跳：只保存引用，不冗余凭据。 */
data class JumpHopRef(
    val hostId: HostId,
    val identityId: IdentityId? = null,
    val order: Int,
)

data class ReconnectPolicy(
    val enabled: Boolean = true,
    val maxAttempts: Int = 8,
    val initialDelayMs: Long = 1_000,
    val maxDelayMs: Long = 30_000,
) {
    companion object {
        val Default = ReconnectPolicy()
    }
}

/** 连接类型：远程 SSH 主机，或直接运行 Android 系统 shell 的本地终端。 */
enum class HostType {
    SSH,
    LOCAL,
}

/**
 * 主机配置（不含任何秘密）。
 * 秘密通过 [Identity.secretRef] 引用加密存储，永不进入模型层。
 */
data class HostProfile(
    val id: HostId,
    val type: HostType = HostType.SSH,
    val groupId: String? = null,
    val name: String,
    val host: String,
    val port: Int = 22,
    val username: String,
    val identityId: IdentityId? = null,
    val jumpChain: List<JumpHopRef> = emptyList(),
    val terminalSchemeId: String = DEFAULT_TERMINAL_SCHEME,
    val fontScale: Float = 1.0f,
    val initialCommand: String? = null,
    val resumeCommand: String? = null,
    val reconnectPolicy: ReconnectPolicy = ReconnectPolicy.Default,
    val compression: Boolean = true,
    val lastUsedAt: Long? = null,
    val useCount: Int = 0,
) {
    val isLocal: Boolean get() = type == HostType.LOCAL

    companion object {
        const val DEFAULT_PORT = 22
        const val DEFAULT_TERMINAL_SCHEME = "solarized-dark"
    }
}
