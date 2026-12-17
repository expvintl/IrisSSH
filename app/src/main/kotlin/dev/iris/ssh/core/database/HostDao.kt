package dev.iris.ssh.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HostDao {
    @Query("SELECT * FROM hosts ORDER BY lastUsedAt DESC, name COLLATE NOCASE")
    fun observeAll(): Flow<List<HostEntity>>

    @Query("SELECT * FROM hosts WHERE id = :id LIMIT 1")
    suspend fun get(id: String): HostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(host: HostEntity)

    @Query("DELETE FROM hosts WHERE id = :id")
    suspend fun delete(id: String)

    @Query("UPDATE hosts SET lastUsedAt = :at, useCount = useCount + 1 WHERE id = :id")
    suspend fun markUsed(id: String, at: Long)

    @Query("SELECT COUNT(*) FROM hosts WHERE identityId = :identityId")
    suspend fun countByIdentity(identityId: String): Int
}
