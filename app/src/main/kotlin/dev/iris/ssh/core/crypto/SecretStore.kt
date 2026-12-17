package dev.iris.ssh.core.crypto

import dev.iris.ssh.core.model.SecretRef

enum class RevealReason { CONNECT, USER_VIEW, EXPORT, TEST_CONNECTION }

/**
 * 秘密存储契约（P0 仅定义接口，P1 提供 Keystore 双信封实现）。
 *
 * 约束：
 *  - 任何方法不得记录明文；
 *  - [reveal] 的 [RevealReason] 为 USER_VIEW / EXPORT 时允许触发 UI 生物识别；
 *  - 返回的 ByteArray 由调用方使用后清零。
 */
interface SecretStore {
    suspend fun put(ref: SecretRef, plaintext: ByteArray)
    suspend fun reveal(ref: SecretRef, reason: RevealReason): ByteArray
    suspend fun delete(ref: SecretRef)
    suspend fun exists(ref: SecretRef): Boolean
}

/** 生物识别门禁；仅在用户主动查看/导出时调用。 */
interface BiometricGate {
    suspend fun authenticate(title: String, subtitle: String): Boolean
}

/** 加密保险箱导出（Argon2id + AES-256-GCM）；P1 实现。 */
interface VaultExporter {
    suspend fun export(destination: java.io.OutputStream, passphrase: CharArray, includeSecrets: Boolean)
    suspend fun import(source: java.io.InputStream, passphrase: CharArray): ImportSummary
}

data class ImportSummary(val hosts: Int, val identities: Int, val snippets: Int, val skipped: Int)

