package dev.iris.ssh.core.data

import dev.iris.ssh.core.database.HostEntity
import dev.iris.ssh.core.database.IdentityEntity
import dev.iris.ssh.core.database.KnownHostEntity
import dev.iris.ssh.core.model.AuthType
import dev.iris.ssh.core.model.HostId
import dev.iris.ssh.core.model.HostProfile
import dev.iris.ssh.core.model.HostType
import dev.iris.ssh.core.model.Identity
import dev.iris.ssh.core.model.IdentityId
import dev.iris.ssh.core.model.JumpHopRef
import dev.iris.ssh.core.model.KeyType
import dev.iris.ssh.core.model.KnownHostEntry
import dev.iris.ssh.core.model.ReconnectPolicy
import dev.iris.ssh.core.model.SecretRef

internal fun HostEntity.toModel(): HostProfile = HostProfile(
    id = HostId(id),
    type = runCatching { HostType.valueOf(hostType) }.getOrDefault(HostType.SSH),
    groupId = groupName,
    name = name,
    host = host,
    port = port,
    username = username,
    identityId = identityId?.let { IdentityId(it) },
    jumpChain = jumpChain.split(',').filter { it.isNotBlank() }.mapIndexed { index, hostId ->
        JumpHopRef(hostId = HostId(hostId), order = index)
    },
    terminalSchemeId = terminalSchemeId,
    fontScale = fontScale,
    initialCommand = initialCommand,
    resumeCommand = resumeCommand,
    reconnectPolicy = ReconnectPolicy(
        enabled = reconnectEnabled,
        maxAttempts = reconnectMaxAttempts,
    ),
    lastUsedAt = lastUsedAt,
    useCount = useCount,
)

internal fun HostProfile.toEntity(createdAt: Long): HostEntity = HostEntity(
    id = id.value,
    hostType = type.name,
    name = name,
    host = host,
    port = port,
    username = username,
    identityId = identityId?.value,
    jumpChain = jumpChain.sortedBy { it.order }.joinToString(",") { it.hostId.value },
    groupName = groupId,
    terminalSchemeId = terminalSchemeId,
    fontScale = fontScale,
    initialCommand = initialCommand,
    resumeCommand = resumeCommand,
    reconnectEnabled = reconnectPolicy.enabled,
    reconnectMaxAttempts = reconnectPolicy.maxAttempts,
    createdAt = createdAt,
    lastUsedAt = lastUsedAt,
    useCount = useCount,
)

internal fun IdentityEntity.toModel(): Identity = Identity(
    id = IdentityId(id),
    name = name,
    username = username,
    authType = runCatching { AuthType.valueOf(authType) }.getOrDefault(AuthType.PASSWORD),
    keyType = keyType?.let { runCatching { KeyType.valueOf(it) }.getOrNull() },
    keyFingerprintSha256 = keyFingerprintSha256,
    publicKeyOpenSsh = publicKeyOpenSsh,
    secretRef = SecretRef(secretNamespace, secretKey),
    passphraseRef = run {
        val ns = passphraseNamespace
        val key = passphraseKey
        if (ns != null && key != null) SecretRef(ns, key) else null
    },
    createdAt = createdAt,
    lastUsedAt = lastUsedAt,
)

internal fun Identity.toEntity(): IdentityEntity = IdentityEntity(
    id = id.value,
    name = name,
    username = username,
    authType = authType.name,
    keyType = keyType?.name,
    keyFingerprintSha256 = keyFingerprintSha256,
    publicKeyOpenSsh = publicKeyOpenSsh,
    secretNamespace = secretRef.namespace,
    secretKey = secretRef.key,
    passphraseNamespace = passphraseRef?.namespace,
    passphraseKey = passphraseRef?.key,
    createdAt = createdAt,
    lastUsedAt = lastUsedAt,
)

internal fun KnownHostEntity.toModel(): KnownHostEntry = KnownHostEntry(
    host = host,
    port = port,
    keyType = keyType,
    fingerprint = fingerprintSha256,
    keyBlob = keyBlob,
    firstSeen = firstSeen,
    lastSeen = lastSeen,
)

internal fun KnownHostEntry.toEntity(): KnownHostEntity = KnownHostEntity(
    host = host,
    port = port,
    keyType = keyType,
    keyBlob = keyBlob,
    fingerprintSha256 = fingerprint,
    firstSeen = firstSeen,
    lastSeen = lastSeen,
)
