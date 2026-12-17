package dev.iris.ssh.core.database

import androidx.room.Entity
import androidx.room.ColumnInfo
import androidx.room.PrimaryKey

@Entity(tableName = "hosts")
data class HostEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(defaultValue = "'SSH'") val hostType: String = "SSH",
    val name: String,
    val host: String,
    val port: Int,
    val username: String,
    val identityId: String?,
    /** 跳板机主机 id，按顺序以英文逗号分隔；每跳使用该主机自身的身份。 */
    val jumpChain: String,
    val groupName: String?,
    val terminalSchemeId: String,
    val fontScale: Float,
    val initialCommand: String?,
    val resumeCommand: String?,
    val reconnectEnabled: Boolean,
    val reconnectMaxAttempts: Int,
    val createdAt: Long,
    val lastUsedAt: Long?,
    val useCount: Int,
)
