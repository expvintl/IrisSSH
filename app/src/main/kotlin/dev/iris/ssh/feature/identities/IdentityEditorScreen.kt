package dev.iris.ssh.feature.identities

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.AlertDialog
import androidx.compose.material.Button
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedButton
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.RadioButton
import androidx.compose.material.Scaffold
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import dev.iris.ssh.app.AppStrings
import dev.iris.ssh.app.R
import dev.iris.ssh.core.model.AuthType
import dev.iris.ssh.core.model.Identity
import dev.iris.ssh.core.model.IdentityDraft
import dev.iris.ssh.core.model.IdentityId
import dev.iris.ssh.core.ui.IrisTopAppBar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 新建 / 编辑身份。
 *
 * - 密码 / 私钥都只在保存时提交给上层，由 SecretStore 加密；
 * - 编辑已有身份时输入框留空 = 保持原凭据；可点击“查看已保存…”经锁屏验证后查看。
 */
@OptIn(ExperimentalMaterialApi::class)
@Composable
fun IdentityEditorScreen(
    original: Identity?,
    usageCount: Int,
    requireRevealAuth: Boolean,
    onReveal: suspend (Identity) -> String?,
    onSave: (IdentityDraft) -> Unit,
    onDelete: (Identity) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val key = original?.id?.value ?: "new"
    var name by remember(key) { mutableStateOf(original?.name ?: "") }
    var username by remember(key) { mutableStateOf(original?.username ?: "") }
    var authType by remember(key) { mutableStateOf(original?.authType ?: AuthType.PASSWORD) }
    var secretText by remember(key) { mutableStateOf("") }
    var passphraseText by remember(key) { mutableStateOf("") }
    var showSecret by remember(key) { mutableStateOf(false) }
    var revealed by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (text.isNullOrBlank()) {
                    error = AppStrings.get(R.string.err_read_key_file)
                } else {
                    secretText = text
                    error = null
                }
            }
        }
    }

    val gate = rememberDeviceAuthGate()

    fun revealStored() {
        val identity = original ?: return
        val load: () -> Unit = {
            scope.launch {
                val text = runCatching { onReveal(identity) }.getOrNull()
                if (text.isNullOrEmpty()) error = AppStrings.get(R.string.no_stored_credential) else revealed = text
            }
            Unit
        }
        if (requireRevealAuth) gate(load) else load()
    }

    if (revealed != null) {
        AlertDialog(
            onDismissRequest = { revealed = null },
            title = { Text(stringResource(R.string.saved_credentials_title)) },
            text = {
                SelectionContainer {
                    Text(
                        text = revealed ?: "",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.body2,
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { revealed = null }) { Text(stringResource(R.string.action_close)) }
            },
        )
    }

    if (showDeleteDialog && original != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.action_delete_identity)) },
            text = { Text(stringResource(R.string.confirm_delete_identity, original.name)) },
            confirmButton = {
                TextButton(onClick = { showDeleteDialog = false; onDelete(original) }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            IrisTopAppBar(
                title = { Text(stringResource(if (original == null) R.string.action_new_identity else R.string.title_edit_identity)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
                actions = {
                    if (original != null && usageCount == 0) {
                        IconButton(onClick = { showDeleteDialog = true }) {
                            Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete_identity))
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
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.field_name)) },
                singleLine = true,
            )
            OutlinedTextField(
                value = username,
                onValueChange = { username = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text(stringResource(R.string.username)) },
                singleLine = true,
            )

            Text(stringResource(R.string.auth_method), style = MaterialTheme.typography.subtitle2, color = MaterialTheme.colors.primary)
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

            if (original != null && original.authType == authType) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.saved_auth_type, authLabel(authType)),
                        style = MaterialTheme.typography.body2,
                        color = MaterialTheme.colors.onSurface.copy(alpha = 0.7f),
                    )
                    OutlinedButton(onClick = { revealStored() }) {
                        Text(stringResource(R.string.action_view_saved_auth, authLabel(authType)))
                    }
                }
            }

            val keepHint = if (original != null && original.authType == authType) stringResource(R.string.hint_keep_blank) else ""

            if (authType == AuthType.PASSWORD) {
                OutlinedTextField(
                    value = secretText,
                    onValueChange = { secretText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.password_keep_hint, keepHint)) },
                    singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showSecret = !showSecret }) {
                            Text(stringResource(if (showSecret) R.string.action_hide else R.string.action_show))
                        }
                    },
                )
            } else {
                OutlinedTextField(
                    value = secretText,
                    onValueChange = { secretText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.private_key_keep_hint, keepHint)) },
                    minLines = 4,
                    maxLines = 10,
                )
                OutlinedButton(
                    onClick = { importLauncher.launch(arrayOf("*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.action_import_key_file))
                }
                OutlinedTextField(
                    value = passphraseText,
                    onValueChange = { passphraseText = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.passphrase_keep_hint)) },
                    singleLine = true,
                    visualTransformation = if (showSecret) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        TextButton(onClick = { showSecret = !showSecret }) {
                            Text(stringResource(if (showSecret) R.string.action_hide else R.string.action_show))
                        }
                    },
                )
            }

            if (original != null && usageCount > 0) {
                Text(
                    text = stringResource(R.string.identity_in_use_cannot_delete, usageCount),
                    style = MaterialTheme.typography.caption,
                    color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                )
            }

            error?.let { message ->
                Text(message, color = MaterialTheme.colors.error, style = MaterialTheme.typography.body2)
            }

            Button(
                onClick = {
                    val problem = when {
                        name.isBlank() -> AppStrings.get(R.string.validation_name_required)
                        username.isBlank() -> AppStrings.get(R.string.validation_username_required)
                        original == null && secretText.isBlank() -> AppStrings.get(R.string.validation_auth_required, authLabel(authType))
                        original != null && original.authType != authType && secretText.isBlank() ->
                            AppStrings.get(R.string.validation_auth_switch, authLabel(authType))
                        else -> null
                    }
                    if (problem != null) {
                        error = problem
                        return@Button
                    }
                    error = null
                    onSave(
                        IdentityDraft(
                            id = original?.id,
                            name = name.trim(),
                            username = username.trim(),
                            authType = authType,
                            secretText = secretText.takeIf { it.isNotBlank() },
                            passphraseText = passphraseText.takeIf { it.isNotBlank() },
                        ),
                    )
                },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(stringResource(R.string.action_save))
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

/**
 * 锁屏/设备凭据二次验证：在查看已保存密码/私钥前调用。
 * 设备未设置锁屏时直接放行（无凭据可验证）。
 */
@Composable
private fun rememberDeviceAuthGate(): (onSuccess: () -> Unit) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<(() -> Unit)?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val action = pending
        pending = null
        if (result.resultCode == Activity.RESULT_OK) action?.invoke()
    }
    return remember(context, launcher) {
        { onSuccess ->
            val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
            val intent = if (keyguard?.isDeviceSecure == true) {
                @Suppress("DEPRECATION")
                keyguard.createConfirmDeviceCredentialIntent(AppStrings.get(R.string.biometric_title), AppStrings.get(R.string.biometric_subtitle))
            } else {
                null
            }
            if (intent != null) {
                pending = onSuccess
                try {
                    launcher.launch(intent)
                } catch (_: Exception) {
                    pending = null
                    onSuccess()
                }
            } else {
                onSuccess()
            }
        }
    }
}
