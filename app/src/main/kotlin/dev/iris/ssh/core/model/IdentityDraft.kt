package dev.iris.ssh.core.model

/** 新建/编辑身份时提交给上层的草稿；secretText / passphraseText 为 null 表示“保持原值不变”。 */
data class IdentityDraft(
    val id: IdentityId?,
    val name: String,
    val username: String,
    val authType: AuthType,
    val secretText: String?,
    val passphraseText: String?,
)
