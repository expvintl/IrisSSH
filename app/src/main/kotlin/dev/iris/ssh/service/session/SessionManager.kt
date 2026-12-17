package dev.iris.ssh.service.session

import android.content.Context
import dev.iris.ssh.app.AppStrings
import dev.iris.ssh.app.R
import dev.iris.ssh.core.crypto.RevealReason
import dev.iris.ssh.core.crypto.SecretStore
import dev.iris.ssh.core.data.HostRepository
import dev.iris.ssh.core.data.IdentityRepository
import dev.iris.ssh.core.data.KnownHostRepository
import dev.iris.ssh.core.model.AuthType
import dev.iris.ssh.core.model.HostId
import dev.iris.ssh.core.model.HostKeyPromptInfo
import dev.iris.ssh.core.model.HostProfile
import dev.iris.ssh.core.model.KnownHostEntry
import dev.iris.ssh.core.model.SessionState
import dev.iris.ssh.core.model.TerminalSize
import dev.iris.ssh.core.ssh.RemoteExit
import dev.iris.ssh.core.ssh.ResolvedAuth
import dev.iris.ssh.core.ssh.ResolvedHop
import dev.iris.ssh.core.ssh.ResolvedPlan
import dev.iris.ssh.core.ssh.SshConnection
import dev.iris.ssh.core.ssh.SshConnectionException
import dev.iris.ssh.core.ssh.SshConnector
import dev.iris.ssh.core.terminal.TerminalKeys
import dev.iris.ssh.core.terminal.LocalShellConnection
import dev.iris.ssh.core.terminal.TerminalPalette
import dev.iris.ssh.core.terminal.TerminalSessionEngine
import dev.iris.ssh.core.terminal.TerminalTransport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min
import kotlin.time.Duration.Companion.milliseconds

/**
 * 终端会话句柄：UI 只读状态与画布引擎，输入/重连/断开都通过 [SessionManager]。
 */
class SessionHandle internal constructor(
    val id: String,
    val hostId: HostId,
    val title: String,
    val hostName: String,
    val palette: TerminalPalette,
    val fontScale: Float,
    val terminalType: String,
    val engine: TerminalSessionEngine,
    internal val input: Channel<ByteArray>,
    @Volatile internal var jumpIds: Set<HostId>,
) {
    val state = MutableStateFlow<SessionState>(SessionState.Connecting)
    val prompt = MutableStateFlow<HostKeyPromptInfo?>(null)
    val error = MutableStateFlow<String?>(null)

    @Volatile
    internal var connection: TerminalTransport? = null

    @Volatile internal var pendingPrompt: CompletableDeferred<Boolean>? = null
}

/**
 * 多会话管理器（进程内单例，由 AppContainer 持有）。
 *
 * 职责：
 *  - 解析身份/跳板链并建立 SSH 连接（输出泵、输入 FIFO、resize 防抖）；
 *  - 主机密钥 TOFU / 变更拦截（通过 prompt 状态与 UI 交互）；
 *  - 断线重连（指数退避）；
 *  - 刷新前台服务通知。
 */
class SessionManager(
    context: Context,
    private val scope: CoroutineScope,
    private val hostRepository: HostRepository,
    private val identityRepository: IdentityRepository,
    private val knownHostRepository: KnownHostRepository,
    private val secretStore: SecretStore,
) {
    private val appContext = context.applicationContext
    private val connector = SshConnector()
    private val _sessions = MutableStateFlow<List<SessionHandle>>(emptyList())
    val sessions: StateFlow<List<SessionHandle>> = _sessions.asStateFlow()

    private val jobs = ConcurrentHashMap<String, Job>()
    private val resizeJobs = ConcurrentHashMap<String, Job>()
    private val latestSizes = ConcurrentHashMap<String, TerminalSize>()

    @Synchronized
    fun connect(
        host: HostProfile,
        palette: TerminalPalette,
        fontScale: Float,
        terminalType: String = "xterm-256color",
    ) {
        if (_sessions.value.any { it.hostId == host.id }) return
        val id = UUID.randomUUID().toString()
        val inputChannel = Channel<ByteArray>(Channel.UNLIMITED)
        val engine = TerminalSessionEngine(
            initialRows = 24,
            initialCols = 80,
            initialPalette = palette,
            onInput = { bytes -> inputChannel.trySend(bytes) },
            onSizeChanged = { size -> scheduleResize(id, size) },
        )
        val handle = SessionHandle(
            id = id,
            hostId = host.id,
            title = host.name.ifBlank { if (host.isLocal) AppStrings.get(R.string.local_terminal) else host.host },
            hostName = if (host.isLocal) AppStrings.get(R.string.local_terminal) else host.host,
            palette = palette,
            fontScale = fontScale,
            terminalType = terminalType,
            engine = engine,
            input = inputChannel,
            jumpIds = host.jumpChain.map { it.hostId }.toSet(),
        )
        _sessions.update { it + handle }

        jobs["$id:input"] = scope.launch {
            for (bytes in inputChannel) {
                val conn = handle.connection ?: continue
                try {
                    conn.write(bytes)
                } catch (_: Exception) {
                    // 连接异常由输出泵结束触发重连
                }
            }
        }
        startConnection(handle, host)
    }

    private fun startConnection(handle: SessionHandle, original: HostProfile?) {
        val job = scope.launch(start = CoroutineStart.LAZY) {
            val host = try {
                original ?: hostRepository.get(handle.hostId)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                handle.state.value = SessionState.Failed(AppStrings.get(R.string.err_no_host_config))
                return@launch
            }
            if (host == null) {
                handle.state.value = SessionState.Failed(AppStrings.get(R.string.err_host_deleted))
                return@launch
            }
            handle.jumpIds = host.jumpChain.map { it.hostId }.toSet()
            runSession(handle, host)
        }
        jobs[handle.id] = job
        job.invokeOnCompletion {
            synchronized(this) {
                if (jobs.remove(handle.id, job)) refreshNotification()
            }
        }
        job.start()
        refreshNotification()
    }

    internal fun activeIds(): List<String> = sessions.value.map { it.id }.filter { jobs[it]?.isActive == true }

    private fun refreshNotification() {
        SessionService.update(appContext, this)
    }

    fun getHandle(id: String): SessionHandle? = _sessions.value.firstOrNull { it.id == id }

    fun respondHostKey(id: String, accept: Boolean) {
        getHandle(id)?.pendingPrompt?.complete(accept)
    }

    @Synchronized
    fun retry(id: String) {
        val handle = getHandle(id) ?: return
        if (jobs[id]?.isActive == true) return
        handle.state.value = SessionState.Connecting
        handle.error.value = null
        startConnection(handle, null)
    }

    @Synchronized
    fun disconnectHost(id: HostId) {
        disconnectSessions(sessions.value.filter { it.hostId == id || id in it.jumpIds }.map { it.id })
    }

    fun disconnect(id: String) = disconnectSessions(listOf(id))

    @Synchronized
    internal fun disconnectSessions(ids: List<String>) {
        val closing = sessions.value.filter { it.id in ids }
        if (closing.isEmpty()) return
        _sessions.value = sessions.value - closing.toSet()
        for (handle in closing) {
            val id = handle.id
            val sessionJob = jobs.remove(id)
            sessionJob?.cancel()
            handle.pendingPrompt?.complete(false)
            handle.prompt.value = null
            handle.input.cancel()
            val writer = jobs.remove("$id:input")
            writer?.cancel()
            resizeJobs.remove(id)?.cancel()
            latestSizes.remove(id)
            handle.state.value = SessionState.Disconnected(AppStrings.get(R.string.state_disconnected))
            scope.launch {
                // runSession 的 finally 独占 SSH 释放，防止两个协程互相抢占断开操作。
                delay(300)
                sessionJob?.join()
                writer?.join()
                runCatching { handle.engine.close() }
            }
        }
        refreshNotification()
    }

    fun sendRawText(id: String, text: String) {
        getHandle(id)?.engine?.paste(text)
    }

    /**
     * 远端 shell 退出（执行 exit 或被信号终止）时直接关闭会话：
     * 从会话列表移除（单会话时 UI 自动返回上一页，多会话时关闭该标签），不提示断开/重连。
     * 由 runSession 在连接已释放后调用，因此不取消当前任务，仅清理附属任务并延后关闭引擎。
     */
    @Synchronized
    private fun closeAfterRemoteExit(handle: SessionHandle) {
        val id = handle.id
        if (_sessions.value.none { it.id == id }) return
        _sessions.value = _sessions.value.filterNot { it.id == id }
        handle.pendingPrompt?.complete(false)
        handle.prompt.value = null
        handle.input.cancel()
        val writer = jobs.remove("$id:input")
        writer?.cancel()
        resizeJobs.remove(id)?.cancel()
        latestSizes.remove(id)
        handle.state.value = SessionState.Disconnected(AppStrings.get(R.string.state_disconnected))
        val sessionJob = jobs[id]
        scope.launch {
            delay(300)
            sessionJob?.join()
            writer?.join()
            runCatching { handle.engine.close() }
        }
        refreshNotification()
    }

    @Synchronized
    private fun scheduleResize(id: String, size: TerminalSize) {
        if (getHandle(id) == null) return
        latestSizes[id] = size
        if (resizeJobs[id]?.isActive == true) return
        resizeJobs[id] = scope.launch {
            delay(150)
            val latest = latestSizes[id] ?: return@launch
            val conn = getHandle(id)?.connection ?: return@launch
            try {
                conn.resize(latest)
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun runSession(handle: SessionHandle, host: HostProfile) {
        if (host.isLocal) {
            runLocalSession(handle, host)
            return
        }
        val policy = host.reconnectPolicy
        var everConnected = false
        var attempt = 0
        try {
            while (currentCoroutineContext().isActive) {
                // 远端 shell 正常退出/信号终止时上报的退出信息；网络掉线时为 null
                var remoteExit: RemoteExit? = null
                try {
                    handle.state.value = if (everConnected) {
                        SessionState.Reconnecting(attempt.coerceAtLeast(1), policy.maxAttempts)
                    } else {
                        SessionState.Connecting
                    }
                    handle.error.value = null
                    val plan = buildPlan(host)
                    val conn = connector.connect(plan, handle.engine.size.value, handle.terminalType) { hop, keyType, fingerprint, keyBlob ->
                        verifyHostKey(handle, hop.host, hop.port, keyType, fingerprint, keyBlob)
                    }
                    handle.connection = conn
                    currentCoroutineContext().ensureActive()
                    val reconnected = everConnected
                    everConnected = true
                    attempt = 0
                    handle.state.value = SessionState.Connected

                    val command = if (reconnected) host.resumeCommand else host.initialCommand
                    if (!command.isNullOrBlank()) {
                        CoroutineScope(currentCoroutineContext()).launch {
                            delay(300)
                            if (handle.connection === conn) {
                                try {
                                    conn.write((command + "\r").toByteArray(Charsets.UTF_8))
                                } catch (_: Exception) {
                                }
                            }
                        }
                    }
                    try {
                        hostRepository.markUsed(host.id, System.currentTimeMillis())
                    } catch (_: Exception) {
                    }

                    // 阻塞直到 stdout 关闭（远端退出/网络断开）
                    conn.outputFlow().collect { chunk -> handle.engine.feed(chunk) }
                    // stdout 正常关闭后，服务器通常还会紧接着发送 exit-status / exit-signal，
                    // 在 finally 主动 disconnect() 之前短暂等待一下，用于区分正常退出与网络中断
                    remoteExit = conn.awaitExitInfo(800L)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handle.error.value = e.message ?: e.javaClass.simpleName
                    if (!everConnected) {
                        handle.state.value = SessionState.Failed(handle.error.value ?: AppStrings.get(R.string.state_connection_failed))
                        return
                    }
                } finally {
                    val conn = handle.connection
                    handle.connection = null
                    if (conn != null) {
                        try {
                            conn.disconnect()
                        } catch (_: Exception) {
                        }
                    }
                }

                if (!currentCoroutineContext().isActive) return
                if (!everConnected) return
                // 收到了远端退出信息（如执行 exit / 被信号终止）：直接关闭会话，不提示断开/重连
                if (remoteExit != null) {
                    closeAfterRemoteExit(handle)
                    return
                }
                if (!policy.enabled) {
                    handle.state.value = SessionState.Disconnected(AppStrings.get(R.string.state_connection_lost))
                    return
                }
                attempt += 1
                if (attempt > policy.maxAttempts) {
                    handle.state.value = SessionState.Disconnected(
                        AppStrings.get(R.string.err_reconnect_failed, handle.error.value ?: AppStrings.get(R.string.err_connection_interrupted)),
                    )
                    return
                }
                handle.state.value = SessionState.Reconnecting(attempt, policy.maxAttempts)
                val delayMs = min(
                    policy.initialDelayMs * (1L shl (attempt - 1).coerceAtMost(5)),
                    policy.maxDelayMs,
                )
                delay(delayMs.milliseconds)
            }
        } catch (e: CancellationException) {
            throw e
        }
    }

    /** 本地终端：直接运行 Android 系统 shell；进程结束即关闭会话，不做网络重连。 */
    private suspend fun runLocalSession(handle: SessionHandle, host: HostProfile) {
        handle.state.value = SessionState.Connecting
        handle.error.value = null
        var conn: LocalShellConnection? = null
        try {
            val local = LocalShellConnection.start(appContext, handle.terminalType)
            conn = local
            handle.connection = local
            currentCoroutineContext().ensureActive()
            handle.state.value = SessionState.Connected
            try {
                hostRepository.markUsed(host.id, System.currentTimeMillis())
            } catch (_: Exception) {
            }
            if (!host.initialCommand.isNullOrBlank()) {
                scope.launch {
                    delay(300)
                    if (handle.connection === local) {
                        try {
                            local.write((host.initialCommand + "\n").toByteArray(Charsets.UTF_8))
                        } catch (_: Exception) {
                        }
                    }
                }
            }
            local.outputFlow().collect { chunk -> handle.engine.feed(chunk) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handle.error.value = e.message ?: e.javaClass.simpleName
            if (conn == null) {
                handle.state.value = SessionState.Failed(AppStrings.get(R.string.err_start_local_terminal, handle.error.value ?: ""))
                return
            }
        } finally {
            val active = handle.connection
            handle.connection = null
            if (active != null) runCatching { active.disconnect() }
            if (conn != null) runCatching { conn.disconnect() }
        }
        if (!currentCoroutineContext().isActive) return
        // 本地 shell 正常退出（exit / EOF）或进程异常结束：直接关闭会话，不展示断线/重连遮罩。
        closeAfterRemoteExit(handle)
    }

    private suspend fun buildPlan(host: HostProfile): ResolvedPlan {
        val hops = mutableListOf<ResolvedHop>()
        for (ref in host.jumpChain.sortedBy { it.order }) {
            val jump = hostRepository.get(ref.hostId)
                ?: throw SshConnectionException(AppStrings.get(R.string.err_jump_deleted, ref.hostId.value))
            hops += resolveHop(jump)
        }
        return ResolvedPlan(hops = hops, target = resolveHop(host), compression = host.compression)
    }

    private suspend fun resolveHop(host: HostProfile): ResolvedHop {
        val identityId = host.identityId
            ?: throw SshConnectionException(AppStrings.get(R.string.err_host_no_identity, host.name))
        val identity = identityRepository.get(identityId)
            ?: throw SshConnectionException(AppStrings.get(R.string.err_identity_deleted))
        val secret = secretStore.reveal(identity.secretRef, RevealReason.CONNECT)
        if (secret.isEmpty()) {
            throw SshConnectionException(AppStrings.get(R.string.err_identity_no_secret, identity.name))
        }
        val phrase = identity.passphraseRef?.let { ref -> secretStore.reveal(ref, RevealReason.CONNECT) }
        val auth = when (identity.authType) {
            AuthType.PRIVATE_KEY -> ResolvedAuth.PublicKey(secret, phrase)
            else -> ResolvedAuth.Password(secret)
        }
        return ResolvedHop(
            host = host.host,
            port = host.port,
            username = host.username.ifBlank { identity.username },
            auth = auth,
        )
    }

    private suspend fun verifyHostKey(
        handle: SessionHandle,
        host: String,
        port: Int,
        keyType: String,
        fingerprint: String,
        keyBlob: ByteArray,
    ): Boolean {
        val now = System.currentTimeMillis()
        val existing = knownHostRepository.find(host, port, keyType)
        if (existing != null && existing.fingerprint == fingerprint) {
            knownHostRepository.save(existing.copy(lastSeen = now))
            return true
        }
        val completer = CompletableDeferred<Boolean>()
        handle.pendingPrompt = completer
        handle.prompt.value = HostKeyPromptInfo(
            host = host,
            port = port,
            keyType = keyType,
            fingerprint = fingerprint,
            changed = existing != null,
            oldFingerprint = existing?.fingerprint,
        )
        val accepted = try {
            if (getHandle(handle.id) == null) return false
            withTimeoutOrNull(180_000L) { completer.await() } ?: false
        } finally {
            handle.prompt.value = null
            handle.pendingPrompt = null
        }
        if (accepted) {
            knownHostRepository.save(
                KnownHostEntry(
                    host = host,
                    port = port,
                    keyType = keyType,
                    fingerprint = fingerprint,
                    keyBlob = keyBlob,
                    firstSeen = existing?.firstSeen ?: now,
                    lastSeen = now,
                ),
            )
            return true
        }
        return false
    }
}
