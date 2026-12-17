package dev.iris.ssh.core.crypto

import android.content.Context
import java.io.File
import java.security.SecureRandom

/**
 * SQLCipher 数据库密钥：32 字节随机数，由 Keystore 中独立别名包裹后存储于应用私有目录。
 * 不使用用户口令派生，避免弱口令与换机迁移问题。
 */
class DatabaseKeyProvider(context: Context) {
    private val file = File(context.applicationContext.filesDir, "db.key")

    @Synchronized
    fun getOrCreate(): ByteArray {
        if (file.exists()) {
            return KeystoreAes.decrypt(ALIAS_DB, file.readBytes())
        }
        val fresh = ByteArray(32).also { SecureRandom().nextBytes(it) }
        file.parentFile?.mkdirs()
        file.writeBytes(KeystoreAes.encrypt(ALIAS_DB, fresh))
        return fresh
    }

    private companion object {
        const val ALIAS_DB = "iris_db_kek"
    }
}

