package dev.iris.ssh.core.database

import androidx.room.Entity

/** TOFU 主机密钥记录；仅保存公钥与指纹，不含任何秘密。 */
@Entity(
    tableName = "known_hosts",
    primaryKeys = ["host", "port", "keyType"],
)
data class KnownHostEntity(
    val host: String,
    val port: Int,
    val keyType: String,
    val keyBlob: ByteArray,
    val fingerprintSha256: String,
    val firstSeen: Long,
    val lastSeen: Long,
)
