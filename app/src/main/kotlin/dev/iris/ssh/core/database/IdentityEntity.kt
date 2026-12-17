package dev.iris.ssh.core.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "identities")
data class IdentityEntity(
    @PrimaryKey val id: String,
    val name: String,
    val username: String,
    val authType: String,
    val keyType: String?,
    val keyFingerprintSha256: String?,
    val publicKeyOpenSsh: String?,
    /** SecretStore 引用：namespace / key。 */
    val secretNamespace: String,
    val secretKey: String,
    val passphraseNamespace: String?,
    val passphraseKey: String?,
    val createdAt: Long,
    val lastUsedAt: Long?,
)

