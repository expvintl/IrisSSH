package dev.iris.ssh.core.data

import dev.iris.ssh.core.database.HostDao
import dev.iris.ssh.core.database.IdentityDao
import dev.iris.ssh.core.database.KnownHostDao
import dev.iris.ssh.core.model.HostId
import dev.iris.ssh.core.model.HostProfile
import dev.iris.ssh.core.model.Identity
import dev.iris.ssh.core.model.IdentityId
import dev.iris.ssh.core.model.KnownHostEntry
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HostRepositoryImpl(private val dao: HostDao) : HostRepository {
    override fun observeAll(): Flow<List<HostProfile>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun get(id: HostId): HostProfile? = dao.get(id.value)?.toModel()

    override suspend fun upsert(host: HostProfile) {
        val existing = dao.get(host.id.value)
        dao.upsert(host.toEntity(createdAt = existing?.createdAt ?: System.currentTimeMillis()))
    }

    override suspend fun delete(id: HostId) = dao.delete(id.value)

    override suspend fun markUsed(id: HostId, at: Long) = dao.markUsed(id.value, at)

    override suspend fun usageCount(identityId: IdentityId): Int = dao.countByIdentity(identityId.value)
}

class IdentityRepositoryImpl(private val dao: IdentityDao) : IdentityRepository {
    override fun observeAll(): Flow<List<Identity>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun get(id: IdentityId): Identity? = dao.get(id.value)?.toModel()

    override suspend fun upsert(identity: Identity) = dao.upsert(identity.toEntity())

    override suspend fun delete(id: IdentityId) = dao.delete(id.value)

    override suspend fun usageCount(id: IdentityId): Int = dao.usageCount(id.value)
}

class KnownHostRepositoryImpl(private val dao: KnownHostDao) : KnownHostRepository {
    override fun observeAll(): Flow<List<KnownHostEntry>> = dao.observeAll().map { list -> list.map { it.toModel() } }

    override suspend fun find(host: String, port: Int, keyType: String): KnownHostEntry? =
        dao.get(host, port, keyType)?.toModel()

    override suspend fun save(entry: KnownHostEntry) {
        val existing = dao.get(entry.host, entry.port, entry.keyType)
        dao.upsert(entry.toEntity().copy(firstSeen = existing?.firstSeen ?: entry.firstSeen))
    }

    override suspend fun delete(host: String, port: Int, keyType: String) = dao.deleteOne(host, port, keyType)
}
