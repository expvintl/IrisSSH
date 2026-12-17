package dev.iris.ssh.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface KnownHostDao {
    @Query("SELECT * FROM known_hosts ORDER BY host, port, keyType")
    fun observeAll(): Flow<List<KnownHostEntity>>

    @Query(
        "SELECT * FROM known_hosts WHERE host = :host AND port = :port AND keyType = :keyType LIMIT 1",
    )
    suspend fun get(host: String, port: Int, keyType: String): KnownHostEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entry: KnownHostEntity)

    @Query("DELETE FROM known_hosts WHERE host = :host AND port = :port")
    suspend fun delete(host: String, port: Int)

    @Query("DELETE FROM known_hosts WHERE host = :host AND port = :port AND keyType = :keyType")
    suspend fun deleteOne(host: String, port: Int, keyType: String)
}

