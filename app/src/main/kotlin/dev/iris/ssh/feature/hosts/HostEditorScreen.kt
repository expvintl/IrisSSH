package dev.iris.ssh.feature.hosts

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.Checkbox
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.RadioButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Scaffold
import androidx.compose.material.Switch
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.iris.ssh.app.AppStrings
import dev.iris.ssh.app.R
import dev.iris.ssh.core.model.AuthType
import dev.iris.ssh.core.model.HostId
import dev.iris.ssh.core.model.HostProfile
import dev.iris.ssh.core.model.HostType
import dev.iris.ssh.core.model.Identity
import dev.iris.ssh.core.model.IdentityDraft
import dev.iris.ssh.core.model.IdentityId
import dev.iris.ssh.core.model.JumpHopRef
import dev.iris.ssh.core.model.ReconnectPolicy
import dev.iris.ssh.core.ui.IrisExposedDropdownField
import dev.iris.ssh.core.ui.IrisTopAppBar
import java.util.UUID

/**
 * 新建 / 编辑主机：基础信息、身份、跳板链、终端外观与高级项。
 */
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun HostEditorScreen(
    original: HostProfile?,
    hosts: List<HostProfile>,
    identities: List<Identity>,
    onSave: (HostProfile) -> Unit,
    onDelete: (HostProfile) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    preselectedIdentityId: String? = null,
    onCreateIdentity: (IdentityDraft) -> Unit = {},
) {
    val key = original?.id?.value ?: "new"
    var hostType by remember(key) { mutableStateOf(original?.type ?: HostType.SSH) }
    var name by remember(key) { mutableStateOf(original?.name ?: "") }
    var host by remember(key) { mutableStateOf(original?.host ?: "") }
    var port by remember(key) { mutableStateOf((original?.port ?: 22).toString()) }
    var username by remember(key) { mutableStateOf(original?.username ?: "") }
    var identityId by remember(key) {
        mutableStateOf(original?.identityId?.value ?: preselectedIdentityId ?: identities.firstOrNull()?.id?.value)
    }
    var group by remember(key) { mutableStateOf(original?.groupId ?: "") }
    var jumpIds by remember(key) { mutableStateOf(original?.jumpChain?.sortedBy { it.order }?.map { it.hostId.value } ?: emptyList()) }
    var initialCommand by remember(key) { mutableStateOf(original?.initialCommand ?: "") }
    var resumeCommand by remember(key) { mutableStateOf(original?.resumeCommand ?: "") }
    var reconnectEnabled by remember(key) { mutableStateOf(original?.reconnectPolicy?.enabled ?: true) }
    var error by remember { mutableStateOf<String?>(null) }
    var identityMenuOpen by remember { mutableStateOf(false) }
    var jumpDialogOpen by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var quickIdentityOpen by remember { mutableStateOf(false) }
    var quickCreatedId by remember { mutableStateOf<String?>(null) }
    var createdIdentityLabel by remember { mutableStateOf<String?>(null) }

    val selectedIdentity = identities.firstOrNull { it.id.value == identityId }
    val jumpHosts = jumpIds.mapNotNull { id -> hosts.firstOrNull { it.id.value == id } }
    val candidateJumps = hosts.filter { it.id.value != original?.id?.value }
    val isLocal = hostType == HostType.LOCAL

    if (quickIdentityOpen) {
        QuickIdentityDialog(
            onDismiss = { quickIdentityOpen = false },
            onConfirm = { draft ->
                onCreateIdentity(draft)
                val newId = draft.id?.value
                if (newId != null) {
                    identityId = newId
                    quickCreatedId = newId
                    createdIdentityLabel = "${draft.name} · ${draft.username} · ${authLabel(draft.authType)}"
                }
                if (username.isBlank()) username = draft.username
                quickIdentityOpen = false
            },
        )
    }

    if (showDeleteDialog && original != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.action_delete_host)) },
            text = { Text(stringResource(R.string.confirm_delete_host_name, original.name.ifBlank { original.host })) },
            confirmButton = {
                TextButton(onClick = { showDeleteDialog = false; onDelete(original) }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = { TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.action_cancel)) } },
        )
    }

    if (jumpDialogOpen) {
        JumpHostDialog(
            candidates = candidateJumps,
            initialSelected = jumpIds.toSet(),
            onDismiss = { jumpDialogOpen = false },
            onConfirm = { selected ->
                jumpIds = candidateJumps.filter { it.id.value in selected }.map { it.id.value }
                jumpDialogOpen = false
            },
        )
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            IrisTopAppBar(
                title = { Text(stringResource(if (original == null) R.string.action_new_connection else R.string.title_edit_connection)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (original != null) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete_host))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionLabel(stringResource(R.string.section_basic))
            Row(verticalAlignment = Alignment.CenterVertically) {
                RadioButton(
                    selected = hostType == HostType.SSH,
                    onClick = { hostType = HostType.SSH },
                )
                Text(stringResource(R.string.host_type_ssh), style = MaterialTheme.typography.body1)
                Spacer(Modifier.width(16.dp))
                RadioButton(
                    selected = hostType == HostType.LOCAL,
                    onClick = { hostType = HostType.LOCAL },
                )
                Text(stringResource(R.string.local_terminal), style = MaterialTheme.typography.body1)
            }
            if (isLocal) {
                Text(
                    stringResource(R.string.local_terminal_desc),
                    style = MaterialTheme.typography.caption,
                    color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                )
            }
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(if (isLocal) R.string.name_optional_local else R.string.name_optional)) },
                singleLine = true,
            )
            if (!isLocal) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = host,
                        onValueChange = { host = it },
                        modifier = Modifier.weight(2f),
                        label = { Text(stringResource(R.string.host_address)) },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = port,
                        onValueChange = { port = it.filter { ch -> ch.isDigit() }.take(5) },
                        modifier = Modifier.weight(1f),
                        label = { Text(stringResource(R.string.port)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                }
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.username)) },
                    singleLine = true,
                )

                IrisExposedDropdownField(
                    label = stringResource(R.string.tab_identities),
                    value = selectedIdentity?.let { "${it.name} · ${it.username} · ${authLabel(it.authType)}" }
                        ?: createdIdentityLabel
                        ?: if (identities.isEmpty()) stringResource(R.string.select_or_create_identity) else stringResource(R.string.select_identity),
                    expanded = identityMenuOpen,
                    onExpandedChange = { identityMenuOpen = it },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    identities.forEach { identity ->
                        DropdownMenuItem(onClick = {
                            identityId = identity.id.value
                            quickCreatedId = null
                            createdIdentityLabel = null
                            if (username.isBlank()) username = identity.username
                            identityMenuOpen = false
                        }) {
                            Text("${identity.name} · ${identity.username} · ${authLabel(identity.authType)}")
                        }
                    }
                    DropdownMenuItem(onClick = {
                        identityMenuOpen = false
                        quickIdentityOpen = true
                    }) {
                        Text(stringResource(R.string.action_new_identity_menu))
                    }
                }
            }

            SectionLabel(stringResource(R.string.section_group))
            OutlinedTextField(
                value = group,
                onValueChange = { group = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.group_name_optional)) },
                singleLine = true,
            )

            if (!isLocal) {
                SectionLabel(stringResource(R.string.section_jump))
                Text(
                    text = if (jumpHosts.isEmpty()) stringResource(R.string.direct_no_jump)
                    else stringResource(R.string.jump_path, jumpHosts.joinToString(" → ") { it.name.ifBlank { it.host } }),
                    style = MaterialTheme.typography.body2,
                    color = MaterialTheme.colors.onSurface.copy(alpha = 0.7f),
                )
                OutlinedButton(
                    onClick = { jumpDialogOpen = true },
                    enabled = candidateJumps.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (jumpIds.isEmpty()) stringResource(R.string.action_select_jump) else stringResource(R.string.action_modify_jump, jumpIds.size))
                }
                if (jumpIds.isNotEmpty()) {
                    TextButton(onClick = { jumpIds = emptyList() }) { Text(stringResource(R.string.action_clear_jump)) }
                }
            }

            SectionLabel(stringResource(R.string.section_terminal))
            OutlinedTextField(
                value = initialCommand,
                onValueChange = { initialCommand = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(if (isLocal) R.string.initial_command_local else R.string.initial_command_remote)) },
                singleLine = true,
            )
            if (!isLocal) {
                OutlinedTextField(
                    value = resumeCommand,
                    onValueChange = { resumeCommand = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.resume_command_label)) },
                    singleLine = true,
                )

                SectionLabel(stringResource(R.string.section_advanced))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.auto_reconnect), style = MaterialTheme.typography.body1)
                        Text(
                            stringResource(R.string.auto_reconnect_desc, original?.reconnectPolicy?.maxAttempts ?: 8),
                            style = MaterialTheme.typography.caption,
                            color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                        )
                    }
                    Switch(checked = reconnectEnabled, onCheckedChange = { reconnectEnabled = it })
                }
            }

            error?.let { message ->
                Text(
                    text = message,
                    color = MaterialTheme.colors.error,
                    style = MaterialTheme.typography.body2,
                )
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    val portNumber = port.toIntOrNull()
                    val problem = if (isLocal) {
                        null
                    } else {
                        when {
                            host.isBlank() -> AppStrings.get(R.string.validation_host_required)
                            portNumber == null || portNumber !in 1..65535 -> AppStrings.get(R.string.validation_port_range)
                            username.isBlank() -> AppStrings.get(R.string.validation_username_required)
                            identityId == null ||
                                (identities.none { it.id.value == identityId } && identityId != quickCreatedId) ->
                                AppStrings.get(R.string.validation_identity_required)
                            jumpIds.any { it == (original?.id?.value ?: "") } -> AppStrings.get(R.string.validation_jump_self)
                            else -> null
                        }
                    }
                    if (problem != null) {
                        error = problem
                        return@Button
                    }
                    error = null
                    val profile = HostProfile(
                        id = original?.id ?: HostId(UUID.randomUUID().toString()),
                        type = hostType,
                        groupId = group.trim().ifEmpty { null },
                        name = name.trim().ifEmpty { if (isLocal) AppStrings.get(R.string.local_terminal) else host.trim() },
                        host = if (isLocal) "" else host.trim(),
                        port = if (isLocal) HostProfile.DEFAULT_PORT else portNumber!!,
                        username = if (isLocal) "" else username.trim(),
                        identityId = if (isLocal) null else IdentityId(identityId!!),
                        jumpChain = if (isLocal) emptyList() else jumpIds.mapIndexed { index, id ->
                            JumpHopRef(hostId = HostId(id), order = index)
                        },
                        terminalSchemeId = original?.terminalSchemeId ?: HostProfile.DEFAULT_TERMINAL_SCHEME,
                        fontScale = original?.fontScale ?: 1.0f,
                        initialCommand = initialCommand.trim().ifEmpty { null },
                        resumeCommand = if (isLocal) null else resumeCommand.trim().ifEmpty { null },
                        reconnectPolicy = ReconnectPolicy(
                            enabled = !isLocal && reconnectEnabled,
                            maxAttempts = original?.reconnectPolicy?.maxAttempts ?: 8,
                        ),
                        compression = original?.compression ?: true,
                        lastUsedAt = original?.lastUsedAt,
                        useCount = original?.useCount ?: 0,
                    )
                    onSave(profile)
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.action_save))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

private fun authLabel(type: AuthType): String = when (type) {
    AuthType.PASSWORD -> AppStrings.get(R.string.auth_password)
    AuthType.PRIVATE_KEY -> AppStrings.get(R.string.auth_private_key)
    AuthType.KEYBOARD_INTERACTIVE -> AppStrings.get(R.string.auth_keyboard_interactive)
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.subtitle2,
        color = MaterialTheme.colors.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun JumpHostDialog(
    candidates: List<HostProfile>,
    initialSelected: Set<String>,
    onDismiss: () -> Unit,
    onConfirm: (Set<String>) -> Unit,
) {
    var selected by remember { mutableStateOf(initialSelected) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_select_jump)) },
        text = {
            if (candidates.isEmpty()) {
                Text(stringResource(R.string.jump_no_candidates))
            } else {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    candidates.forEach { candidate ->
                        val id = candidate.id.value
                        val checked = id in selected
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selected = if (checked) selected - id else selected + id }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { next ->
                                    selected = if (next) selected + id else selected - id
                                },
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(candidate.name.ifBlank { candidate.host }, style = MaterialTheme.typography.body1)
                                Text(
                                    "${candidate.username}@${candidate.host}:${candidate.port}",
                                    style = MaterialTheme.typography.caption,
                                    color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(selected) }) { Text(stringResource(R.string.action_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}


@Composable
private fun QuickIdentityDialog(
    onDismiss: () -> Unit,
    onConfirm: (IdentityDraft) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var authType by remember { mutableStateOf(AuthType.PASSWORD) }
    var secret by remember { mutableStateOf("") }
    var passphrase by remember { mutableStateOf("") }
    var showSecret by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_new_identity)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.identity_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it },
                    label = { Text(stringResource(R.string.username)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(
                        selected = authType == AuthType.PASSWORD,
                        onClick = { authType = AuthType.PASSWORD },
                    )
                    Text(stringResource(R.string.auth_password), modifier = Modifier.padding(end = 16.dp))
                    RadioButton(
                        selected = authType == AuthType.PRIVATE_KEY,
                        onClick = { authType = AuthType.PRIVATE_KEY },
                    )
                    Text(stringResource(R.string.auth_private_key))
                }
                if (authType == AuthType.PASSWORD) {
                    OutlinedTextField(
                        value = secret,
                        onValueChange = { secret = it },
                        label = { Text(stringResource(R.string.auth_password)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            TextButton(onClick = { showSecret = !showSecret }) {
                                Text(stringResource(if (showSecret) R.string.action_hide else R.string.action_show))
                            }
                        },
                    )
                } else {
                    OutlinedTextField(
                        value = secret,
                        onValueChange = { secret = it },
                        label = { Text(stringResource(R.string.private_key_label)) },
                        minLines = 3,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it },
                        label = { Text(stringResource(R.string.passphrase_optional)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colors.error, style = MaterialTheme.typography.caption) }
            }
        },
        confirmButton = {
            val missingFieldsError = stringResource(R.string.validation_quick_identity, authLabel(authType))
            TextButton(onClick = {
                if (name.isBlank() || username.isBlank() || secret.isBlank()) {
                    error = missingFieldsError
                } else {
                    onConfirm(
                        IdentityDraft(
                            id = IdentityId(UUID.randomUUID().toString()),
                            name = name.trim(),
                            username = username.trim(),
                            authType = authType,
                            secretText = secret,
                            passphraseText = passphrase.takeIf { it.isNotBlank() },
                        ),
                    )
                }
            }) { Text(stringResource(R.string.action_save_and_use)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
