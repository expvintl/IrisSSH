package dev.iris.ssh.core.terminal

import dev.iris.ssh.core.model.TerminalSize
import dev.iris.ssh.core.ssh.RemoteExit
import kotlinx.coroutines.flow.Flow

/**
 * 终端会话后端（SSH 连接 / 本地 shell）对会话管理器的统一接口。
 */
interface TerminalTransport {
    /** 输出流；结束表示会话结束（远端退出、本地 shell 退出或连接中断）。只应被收集一次。 */
    fun outputFlow(): Flow<ByteArray>

    suspend fun write(bytes: ByteArray)

    suspend fun resize(size: TerminalSize)

    /** 会话结束原因；返回 null 表示未收到退出信息（通常为网络中断）。 */
    suspend fun awaitExitInfo(timeoutMs: Long = 800L): RemoteExit?

    suspend fun disconnect()
}
