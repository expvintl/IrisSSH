package dev.iris.ssh.core.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * 使用 SQLCipher 打开加密数据库。
 *
 * [key] 必须是 32 字节随机密钥（由 Keystore 包裹后落盘，见 core:crypto 的 DatabaseKeyProvider），
 * 不允许由用户口令直接派生。
 */
object DatabaseFactory {
    /** v2 移除“片段”功能：删除 snippets 表。 */
    val MIGRATION_1_2: Migration = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("DROP TABLE IF EXISTS `snippets`")
        }
    }

    /** v3 新增主机类型（SSH / 本地终端），旧记录默认 SSH。 */
    val MIGRATION_2_3: Migration = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE `hosts` ADD COLUMN `hostType` TEXT NOT NULL DEFAULT 'SSH'")
        }
    }

    fun create(context: Context, key: ByteArray): IrisDatabase {
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(key, null, false)
        return Room.databaseBuilder(
            context.applicationContext,
            IrisDatabase::class.java,
            IrisDatabase.NAME,
        )
            .openHelperFactory(factory)
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
            .build()
    }
}
