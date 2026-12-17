package dev.iris.ssh.core.ssh

import dev.iris.ssh.app.AppStrings
import dev.iris.ssh.app.R
import dev.iris.ssh.core.model.TerminalSize
import dev.iris.ssh.core.terminal.TerminalTransport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.connectbot.sshlib.AuthResult
import org.connectbot.sshlib.ConnectResult
import org.connectbot.sshlib.HostKeyVerifier
import org.connectbot.sshlib.KeyFingerprint
import org.connectbot.sshlib.PublicKey
import org.connectbot.sshlib.SessionExit
import org.connectbot.sshlib.SshClient
import org.connectbot.sshlib.SshClientConfig
import org.connectbot.sshlib.SshSession

/** 已在内存中解封的认证材料；用后由调用方清零。 */
sealed interface ResolvedAuth {
    class Password(val password: ByteArray) : ResolvedAuth
    class PublicKey(val privateKey: ByteArray, val passphrase: ByteArray?) : ResolvedAuth
}

data class ResolvedHop(
    val host: String,
    val port: Int,
    val username: String,
    val auth: ResolvedAuth,
)

/** hops 为跳板序列，target 为最终主机。 */
data class ResolvedPlan(
    val hops: List<ResolvedHop>,
    val target: ResolvedHop,
    val compression: Boolean = true,
)

class SshConnectionException(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * sshlib 适配：负责多跳建连、认证与 PTY 会话，业务层不直接接触 sshlib 类型。
 *
 * 主机密钥校验通过 [trust] 回调交给上层：上层负责 known_hosts 比对与用户确认，
 * 不允许出现“默认全部信任”的实现。
 */
class SshConnector {
    suspend fun connect(
        plan: ResolvedPlan,
        size: TerminalSize,
        terminalType: String = "xterm-256color",
        trust: suspend (hop: ResolvedHop, keyType: String, fingerprint: String, keyBlob: ByteArray) -> Boolean,
    ): SshConnection {
        val clients = mutableListOf<SshClient>()
        var previous: SshClient? = null
        try {
            for (hop in plan.hops + plan.target) {
                currentCoroutineContext().ensureActive()
                val verifier = object : HostKeyVerifier {
                    override suspend fun verify(key: PublicKey): Boolean = trust(
                        hop,
                        key.type,
                        KeyFingerprint.sha256(key.encoded),
                        key.encoded,
                    )
                }
                val config = SshClientConfig {
                    host = hop.host
                    port = hop.port
                    hostKeyVerifier = verifier
                    transportFactory = previous?.let { jump ->
                        jump.openDirectTcpipTransport(hop.host, hop.port)
                            ?: throw SshConnectionException(AppStrings.get(R.string.err_jump_disconnected))
                    }
                    keepAliveIntervalMs = 30_000L
                    enableCompression = plan.compression
                    autoDisconnectOnLastChannelClose = false
                    handshakeTimeoutMs = 0L // 主机密钥需用户确认，握手不能设超时
                }
                val client = SshClient(config)
                // 认证和主机密钥确认均可能被用户取消，创建后立即纳入清理范围。
                clients += client
                when (val result = client.connect()) {
                    is ConnectResult.Success -> Unit
                    is ConnectResult.HostKeyRejected -> throw SshConnectionException(AppStrings.get(R.string.err_host_key_untrusted, hop.host))
                    is ConnectResult.TransportError -> throw SshConnectionException(
                        AppStrings.get(R.string.err_connect_hop, hop.host, hop.port, result.cause.message ?: result.cause.javaClass.simpleName),
                        result.cause,
                    )
                    is ConnectResult.ProtocolError -> throw SshConnectionException(AppStrings.get(R.string.err_ssh_protocol, result.message), result.cause)
                    is ConnectResult.AlgorithmMismatch -> throw SshConnectionException(AppStrings.get(R.string.err_no_common_algorithms, result.message))
                }
                val authResult = when (val auth = hop.auth) {
                    is ResolvedAuth.Password -> client.authenticatePassword(hop.username, auth.password.decodeToString())
                    is ResolvedAuth.PublicKey -> client.authenticatePublicKey(
                        hop.username,
                        auth.privateKey,
                        auth.passphrase?.takeIf { it.isNotEmpty() }?.decodeToString(),
                    )
                }
                if (authResult !is AuthResult.Success) {
                    val detail = when (authResult) {
                        is AuthResult.Failure -> AppStrings.get(R.string.err_auth_rejected, authResult.allowedMethods.joinToString().ifEmpty { AppStrings.get(R.string.none) })
                        is AuthResult.Error -> authResult.message
                        else -> AppStrings.get(R.string.err_unknown)
                    }
                    throw SshConnectionException(AppStrings.get(R.string.err_auth_failed, detail))
                }
                previous = client
            }
            val target = previous ?: throw SshConnectionException(AppStrings.get(R.string.err_empty_plan))
            val session = target.openSession() ?: throw SshConnectionException(AppStrings.get(R.string.err_open_channel))
            try {
                if (!session.requestPty(
                        terminalType = terminalType,
                        widthChars = size.cols,
                        heightRows = size.rows,
                        widthPixels = size.widthPx,
                        heightPixels = size.heightPx,
                    )
                ) {
                    throw SshConnectionException(AppStrings.get(R.string.err_pty_denied))
                }
                if (!session.requestShell()) {
                    throw SshConnectionException(AppStrings.get(R.string.err_shell_denied))
                }
            } catch (e: Exception) {
                try {
                    session.close()
                } catch (_: Exception) {
                }
                throw e
            }
            return SshConnection(session, clients, target)
        } catch (e: Throwable) {
            closeChain(clients)
            throw e
        }
    }
}

private suspend fun closeChain(clients: List<SshClient>) = withContext(NonCancellable) {
    clients.asReversed().forEach { client ->
        try {
            client.disconnect()
        } catch (_: Exception) {
            // 单跳断开失败时仍要释放其余跳板。
        }
    }
}

/** 远端 shell 结束原因（来自 SSH 的 exit-status / exit-signal 请求）。 */
sealed interface RemoteExit {
    data class ExitCode(val code: Long) : RemoteExit

    data class Signal(
        val signalName: String,
        val coreDumped: Boolean,
        val errorMessage: String,
    ) : RemoteExit
}

/** 一条已建立的 SSH shell 会话；持有整条跳板链的客户端以便统一释放。 */
class SshConnection internal constructor(
    val session: SshSession,
    private val clients: List<SshClient>,
    val targetClient: SshClient,
) : TerminalTransport {
    /**
     * 合并 stdout 与 stderr 的输出流；当远端 stdout 关闭（channel 结束）时该 Flow 完成。
     * 只应被收集一次。
     */
    override fun outputFlow(): Flow<ByteArray> = channelFlow {
        val stderrJob = launch {
            try {
                for (chunk in session.stderr) send(chunk)
            } catch (_: Exception) {
            }
        }
        try {
            for (chunk in session.stdout) send(chunk)
        } finally {
            stderrJob.cancel()
        }
    }

    override suspend fun write(bytes: ByteArray) = session.write(bytes)

    /**
     * 等待远端在关闭通道前上报的 exit-status / exit-signal。
     *
     * 返回非 null 说明是远端 shell 正常退出或被信号终止（例如执行了 `exit`）；
     * 返回 null 说明在超时内没有收到退出信息，通常是网络/传输层中断（或服务端直接关闭通道）。
     * 调用方应在主动 disconnect() 之前调用，否则关闭本地连接会把结果置空。
     */
    override suspend fun awaitExitInfo(timeoutMs: Long): RemoteExit? {
        val exitInfo = session.exitInfo
        val exit = if (exitInfo.isCompleted) {
            try {
                exitInfo.await()
            } catch (_: Exception) {
                null
            }
        } else {
            withTimeoutOrNull(timeoutMs) {
                try {
                    exitInfo.await()
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    null
                }
            }
        }
        return when (exit) {
            is SessionExit.Status -> RemoteExit.ExitCode(exit.code)
            is SessionExit.Signal -> RemoteExit.Signal(exit.signalName, exit.coreDumped, exit.errorMessage)
            else -> null
        }
    }

    override suspend fun resize(size: TerminalSize) {
        session.resizeTerminal(
            widthChars = size.cols,
            heightRows = size.rows,
            widthPixels = size.widthPx,
            heightPixels = size.heightPx,
        )
    }

    override suspend fun disconnect() {
        try {
            session.close()
        } catch (_: Exception) {
        }
        closeChain(clients)
    }
}
