package dev.iris.ssh.core.data

import dev.iris.ssh.core.model.HostId
import dev.iris.ssh.core.model.HostProfile
import dev.iris.ssh.core.model.Identity
import dev.iris.ssh.core.model.IdentityId
import dev.iris.ssh.core.model.KnownHostEntry
import kotlinx.coroutines.flow.Flow

interface HostRepository {
    fun observeAll(): Flow<List<HostProfile>>
    suspend fun get(id: HostId): HostProfile?
    suspend fun upsert(host: HostProfile)
    suspend fun delete(id: HostId)
    suspend fun markUsed(id: HostId, at: Long)
    suspend fun usageCount(identityId: IdentityId): Int
}

interface IdentityRepository {
    fun observeAll(): Flow<List<Identity>>
    suspend fun get(id: IdentityId): Identity?
    suspend fun upsert(identity: Identity)
    suspend fun delete(id: IdentityId)
    suspend fun usageCount(id: IdentityId): Int
}

interface KnownHostRepository {
    fun observeAll(): Flow<List<KnownHostEntry>>
    suspend fun find(host: String, port: Int, keyType: String): KnownHostEntry?
    suspend fun save(entry: KnownHostEntry)
    suspend fun delete(host: String, port: Int, keyType: String)
}
