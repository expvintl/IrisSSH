package dev.iris.ssh.core.model

/** 终端会话状态（与连接流程解耦，供 UI 展示）。 */
sealed interface SessionState {
    data object Connecting : SessionState
    data object Connected : SessionState
    data class Reconnecting(val attempt: Int, val maxAttempts: Int) : SessionState
    data class Failed(val message: String) : SessionState
    data class Disconnected(val reason: String) : SessionState
}

/** 首次连接/密钥变更时等待用户确认的主机密钥提示。 */
data class HostKeyPromptInfo(
    val host: String,
    val port: Int,
    val keyType: String,
    val fingerprint: String,
    val changed: Boolean,
    val oldFingerprint: String?,
)

/** 终端配色在主机编辑页/设置页使用的轻量描述。 */
data class TerminalPaletteInfo(val id: String, val name: String)

/** 已信任的主机密钥（known_hosts）条目。 */
data class KnownHostEntry(
    val host: String,
    val port: Int,
    val keyType: String,
    val fingerprint: String,
    val keyBlob: ByteArray,
    val firstSeen: Long,
    val lastSeen: Long,
)
