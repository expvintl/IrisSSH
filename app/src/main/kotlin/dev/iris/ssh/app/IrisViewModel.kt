package dev.iris.ssh.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.iris.ssh.core.crypto.RevealReason
import dev.iris.ssh.core.model.AuthType
import dev.iris.ssh.core.model.HostId
import dev.iris.ssh.core.model.HostProfile
import dev.iris.ssh.core.model.Identity
import dev.iris.ssh.core.model.IdentityDraft
import dev.iris.ssh.core.model.IdentityId
import dev.iris.ssh.core.model.KnownHostEntry
import dev.iris.ssh.core.model.SecretRef
import dev.iris.ssh.core.model.SessionState
import dev.iris.ssh.core.terminal.TerminalPalettes
import dev.iris.ssh.feature.settings.AppSettings
import dev.iris.ssh.service.session.SessionHandle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import java.util.UUID

/** 应用状态与动作统一入口：数据库、秘密存储、会话管理都从这里编排。 */
class IrisViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as IrisApplication).container

    val home = container.home
    fun retryLoading() = container.retryLoading()
    private val deleting = mutableSetOf<HostId>()

    private val _identities = MutableStateFlow<List<Identity>>(emptyList())
    val identities: StateFlow<List<Identity>> = _identities.asStateFlow()

    private val _knownHosts = MutableStateFlow<List<KnownHostEntry>>(emptyList())
    val knownHosts: StateFlow<List<KnownHostEntry>> = _knownHosts.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    val settings: StateFlow<AppSettings> = container.settings.state
    val sessions get() = container.sessionManager.sessions

    init {
        viewModelScope.launch(Dispatchers.IO) {
            home.first { it is HomeData.Ready }
            collectOnIo(container.identityRepository.observeAll()) { _identities.value = it }
            collectOnIo(container.knownHostRepository.observeAll()) { _knownHosts.value = it }
            withContext(Dispatchers.Main) {
                sessions.collect { current ->
                    if (current.none { it.id == _activeSessionId.value }) {
                        _activeSessionId.value = current.firstOrNull()?.id
                    }
                }
            }
        }
    }

    private fun <T> collectOnIo(flow: Flow<T>, onEach: (T) -> Unit) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                flow.collect { onEach(it) }
            } catch (e: Exception) {
                _message.value = AppStrings.get(R.string.error_read_local_data, e.message ?: "")
            }
        }
    }

    fun clearMessage() {
        _message.value = null
    }

    // ---- 主机 ----

    fun saveHost(host: HostProfile) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { container.hostRepository.upsert(host) }
                .onFailure { _message.value = AppStrings.get(R.string.error_save_host, it.message ?: "") }
        }
    }

    fun deleteHost(host: HostProfile) {
        if (!deleting.add(host.id)) return
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { container.hostRepository.delete(host.id) }
                container.sessionManager.disconnectHost(host.id)
                val remaining = container.sessionManager.sessions.value
                if (remaining.none { it.id == _activeSessionId.value }) {
                    _activeSessionId.value = remaining.firstOrNull()?.id
                }
            } catch (_: Exception) {
                _message.value = AppStrings.get(R.string.error_delete_host_retry)
            } finally {
                deleting.remove(host.id)
            }
        }
    }

    // ---- 身份 ----

    fun saveIdentity(draft: IdentityDraft) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val existing = draft.id?.let { container.identityRepository.get(it) }
                val id = draft.id ?: IdentityId(UUID.randomUUID().toString())
                val secretRef = existing?.secretRef ?: SecretRef("identity", id.value)
                val passRef = existing?.passphraseRef ?: SecretRef("identity_pass", id.value)
                draft.secretText?.let { text ->
                    container.secretStore.put(secretRef, text.toByteArray(Charsets.UTF_8))
                }
                if (existing == null && draft.secretText == null) {
                    _message.value = AppStrings.get(R.string.error_credential_required)
                    return@launch
                }
                val hasPassphrase = existing?.passphraseRef != null || !draft.passphraseText.isNullOrBlank()
                draft.passphraseText?.let { text ->
                    container.secretStore.put(passRef, text.toByteArray(Charsets.UTF_8))
                }
                val identity = Identity(
                    id = id,
                    name = draft.name,
                    username = draft.username,
                    authType = draft.authType,
                    keyType = existing?.keyType,
                    keyFingerprintSha256 = existing?.keyFingerprintSha256,
                    publicKeyOpenSsh = existing?.publicKeyOpenSsh,
                    secretRef = secretRef,
                    passphraseRef = if (hasPassphrase) passRef else null,
                    createdAt = existing?.createdAt ?: System.currentTimeMillis(),
                    lastUsedAt = existing?.lastUsedAt,
                )
                container.identityRepository.upsert(identity)
            } catch (e: Exception) {
                _message.value = AppStrings.get(R.string.error_save_identity, e.message ?: "")
            }
        }
    }

    fun deleteIdentity(identity: Identity) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val usage = container.identityRepository.usageCount(identity.id)
                if (usage > 0) {
                    _message.value = AppStrings.get(R.string.error_identity_in_use, usage)
                    return@launch
                }
                container.secretStore.delete(identity.secretRef)
                identity.passphraseRef?.let { container.secretStore.delete(it) }
                container.identityRepository.delete(identity.id)
            } catch (e: Exception) {
                _message.value = AppStrings.get(R.string.error_delete_identity, e.message ?: "")
            }
        }
    }

    /** 查看已保存的密码/私钥（上层 UI 已做锁屏验证）。 */
    suspend fun revealIdentitySecret(identity: Identity): String? {
        return try {
            val bytes = container.secretStore.reveal(identity.secretRef, RevealReason.USER_VIEW)
            if (bytes.isEmpty()) {
                null
            } else {
                val text = String(bytes, Charsets.UTF_8)
                bytes.fill(0)
                text
            }
        } catch (e: Exception) {
            _message.value = AppStrings.get(R.string.error_decrypt, e.message ?: "")
            null
        }
    }

    // ---- 已知主机 ----

    fun deleteKnownHost(entry: KnownHostEntry) {
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { container.knownHostRepository.delete(entry.host, entry.port, entry.keyType) }
                .onFailure { _message.value = AppStrings.get(R.string.error_delete_known_host, it.message ?: "") }
        }
    }

    // ---- 设置 ----

    fun setThemeMode(mode: String) = container.settings.setThemeMode(mode)
    fun setAccent(color: Int?) = container.settings.setAccent(color)
    fun setDefaultPalette(id: String) {
        container.settings.setDefaultPalette(id)
        val palette = TerminalPalettes.byId(id)
        container.sessionManager.sessions.value.forEach { it.engine.applyPalette(palette) }
    }
    fun setFontSize(sp: Float) = container.settings.setFontSize(sp)
    fun setRequireAuthForReveal(required: Boolean) = container.settings.setRequireAuthForReveal(required)
    fun setTerminalFont(font: String) = container.settings.setTerminalFont(font)
    fun setTerminalType(type: String) = container.settings.setTerminalType(type)
    fun setPrivacyMode(enabled: Boolean) = container.settings.setPrivacyMode(enabled)
    fun setKeepScreenOn(enabled: Boolean) = container.settings.setKeepScreenOn(enabled)
    fun setLanguage(tag: String) {
        container.settings.setLanguage(tag)
        AppStrings.setLanguage(tag)
    }

    // ---- 会话 ----

    fun connect(host: HostProfile): Boolean {
        if (host.id in deleting || host.jumpChain.any { it.hostId in deleting }) return false
        if ((home.value as? HomeData.Ready)?.hosts?.none { it.id == host.id } != false) return false
        // 同一主机复用已有会话：避免每次点击都新建连接造成无限叠加。
        val existing = container.sessionManager.sessions.value.firstOrNull { it.hostId == host.id }
        if (existing != null) {
            _activeSessionId.value = existing.id
            val state = existing.state.value
            if (state is SessionState.Failed || state is SessionState.Disconnected) {
                container.sessionManager.retry(existing.id)
            }
            return true
        }
        val palette = TerminalPalettes.byId(container.settings.state.value.defaultPaletteId)
        val terminalType = container.settings.state.value.terminalType
        container.sessionManager.connect(host, palette, 1f, terminalType)
        _activeSessionId.value = container.sessionManager.sessions.value.firstOrNull { it.hostId == host.id }?.id
        return _activeSessionId.value != null
    }

    fun selectSession(id: String) {
        _activeSessionId.value = id
    }

    fun closeSession(id: String) {
        container.sessionManager.disconnect(id)
        if (_activeSessionId.value == id) {
            _activeSessionId.value = container.sessionManager.sessions.value.firstOrNull { it.id != id }?.id
        }
    }

    fun retrySession(id: String) = container.sessionManager.retry(id)

    fun respondHostKey(id: String, accept: Boolean) = container.sessionManager.respondHostKey(id, accept)

}
