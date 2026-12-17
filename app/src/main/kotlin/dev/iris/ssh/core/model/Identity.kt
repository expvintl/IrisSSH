package dev.iris.ssh.core.model

enum class AuthType { PASSWORD, PRIVATE_KEY, KEYBOARD_INTERACTIVE }

enum class KeyType { ED25519, ECDSA_P256, ECDSA_P384, ECDSA_P521, RSA, UNKNOWN }

/** 指向加密存储中某条秘密的逻辑句柄，本身不含密文。 */
data class SecretRef(val namespace: String, val key: String)

/**
 * 身份的可持久化部分。密码、私钥、口令只存在于 [secretRef] / [passphraseRef]
 * 指向的加密存储中，只有建连或用户显式“查看”时才临时解封。
 */
data class Identity(
    val id: IdentityId,
    val name: String,
    val username: String,
    val authType: AuthType,
    val keyType: KeyType? = null,
    val keyFingerprintSha256: String? = null,
    val publicKeyOpenSsh: String? = null,
    val secretRef: SecretRef,
    val passphraseRef: SecretRef? = null,
    val createdAt: Long,
    val lastUsedAt: Long? = null,
)

