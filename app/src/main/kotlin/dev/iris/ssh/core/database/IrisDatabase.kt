package dev.iris.ssh.core.database

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * 本地数据库（SQLCipher 整库加密）。
 *
 * 只允许通过 [DatabaseFactory] 创建；禁止直接使用 Room.databaseBuilder 打开明文库。
 */
@Database(
    entities = [
        HostEntity::class,
        IdentityEntity::class,
        KnownHostEntity::class,
    ],
    version = 3,
    exportSchema = true,
)
abstract class IrisDatabase : RoomDatabase() {
    abstract fun hostDao(): HostDao
    abstract fun identityDao(): IdentityDao
    abstract fun knownHostDao(): KnownHostDao

    companion object {
        const val NAME = "iris.db"
    }
}
