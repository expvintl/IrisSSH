package dev.iris.ssh.core.crypto

import android.content.Context
import dev.iris.ssh.core.model.SecretRef
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Keystore 信封加密的秘密存储。
 *
 * 层级：
 *  - Android Keystore 中的 KEK（AES-256-GCM，不可导出）包裹随机 DEK；
 *  - DEK（AES-256-GCM）逐条加密秘密，密文写入应用私有目录 `files/vault/`。
 *
 * 单独的数据库密钥见 [DatabaseKeyProvider]；两者使用不同的 Keystore 别名。
 */
class KeystoreSecretStore(context: Context) : SecretStore {
    private val appContext = context.applicationContext
    private val vaultDir = File(appContext.filesDir, "vault")
    private val dekFile = File(vaultDir, "vault.dek")
    private val mutex = Mutex()

    @Volatile
    private var dek: ByteArray? = null

    private fun acquireDek(): ByteArray {
        dek?.let { return it }
        synchronized(this) {
            dek?.let { return it }
            vaultDir.mkdirs()
            val key = if (dekFile.exists()) {
                KeystoreAes.decrypt(ALIAS_VAULT, dekFile.readBytes())
            } else {
                ByteArray(32).also { SecureRandom().nextBytes(it) }.also { fresh ->
                    dekFile.writeBytes(KeystoreAes.encrypt(ALIAS_VAULT, fresh))
                }
            }
            dek = key
            return key
        }
    }

    private fun fileFor(ref: SecretRef): File {
        val namespace = sanitize(ref.namespace)
        val name = sanitize(ref.key)
        return File(File(vaultDir, namespace), "$name.bin")
    }

    private fun sanitize(value: String): String =
        value.replace(Regex("[^A-Za-z0-9._-]"), "_").take(128).ifEmpty { "_" }

    private fun encrypt(plaintext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(acquireDek(), "AES"))
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(plaintext)
        val out = ByteArray(2 + iv.size + ciphertext.size)
        out[0] = 1 // format version
        out[1] = iv.size.toByte()
        iv.copyInto(out, 2)
        ciphertext.copyInto(out, 2 + iv.size)
        return out
    }

    private fun decrypt(blob: ByteArray): ByteArray {
        require(blob.size > 3 && blob[0].toInt() == 1) { "Unsupported secret format" }
        val ivSize = blob[1].toInt() and 0xFF
        require(ivSize in 12..16 && blob.size > 2 + ivSize) { "Invalid secret blob" }
        val iv = blob.copyOfRange(2, 2 + ivSize)
        val ciphertext = blob.copyOfRange(2 + ivSize, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(acquireDek(), "AES"), GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    override suspend fun put(ref: SecretRef, plaintext: ByteArray) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val file = fileFor(ref)
            file.parentFile?.mkdirs()
            file.writeBytes(encrypt(plaintext))
            Unit
        }
    }

    override suspend fun reveal(ref: SecretRef, reason: RevealReason): ByteArray = withContext(Dispatchers.IO) {
        mutex.withLock {
            val file = fileFor(ref)
            if (!file.exists()) return@withLock ByteArray(0)
            decrypt(file.readBytes())
        }
    }

    override suspend fun delete(ref: SecretRef) = withContext(Dispatchers.IO) {
        mutex.withLock {
            fileFor(ref).delete()
            Unit
        }
    }

    override suspend fun exists(ref: SecretRef): Boolean = withContext(Dispatchers.IO) {
        mutex.withLock { fileFor(ref).exists() }
    }

    private companion object {
        const val ALIAS_VAULT = "iris_vault_kek"
    }
}

