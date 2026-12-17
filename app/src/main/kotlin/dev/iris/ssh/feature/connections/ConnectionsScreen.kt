package dev.iris.ssh.feature.connections

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.AlertDialog
import androidx.compose.material.Card
import androidx.compose.material.DropdownMenu
import androidx.compose.material.DropdownMenuItem
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.OutlinedTextField
import androidx.compose.material.Text
import androidx.compose.material.TextButton
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.iris.ssh.app.AppStrings
import dev.iris.ssh.app.R
import dev.iris.ssh.core.model.HostProfile
import dev.iris.ssh.core.ui.IrisEmptyState

/**
 * 连接列表（P1）：分组、搜索、主机行操作（列表按最近使用时间倒序）。
 * 连接/编辑/删除均通过回调交由上层处理。
 */
@Composable
fun ConnectionsScreen(
    hosts: List<HostProfile>,
    onConnect: (HostProfile) -> Unit,
    onEdit: (HostProfile?) -> Unit,
    onDelete: (HostProfile) -> Unit,
    modifier: Modifier = Modifier,
    activeSessionCount: Int = 0,
    onOpenTerminal: () -> Unit = {},
    privacyMode: Boolean = false,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var pendingDelete by remember { mutableStateOf<HostProfile?>(null) }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text(stringResource(R.string.action_delete_host)) },
            text = { Text(stringResource(R.string.confirm_delete_host, hostDisplayName(target, privacyMode))) },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    onDelete(target)
                }) { Text(stringResource(R.string.action_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }

    if (hosts.isEmpty()) {
        IrisEmptyState(
            icon = Icons.Default.Search,
            title = stringResource(R.string.empty_connections_title),
            description = stringResource(R.string.empty_connections_desc),
            actionLabel = stringResource(R.string.action_new_connection),
            onAction = { onEdit(null) },
            modifier = modifier,
        )
        return
    }

    val filtered = remember(hosts, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) hosts else hosts.filter { host ->
            host.name.lowercase().contains(q) ||
                host.host.lowercase().contains(q) ||
                host.username.lowercase().contains(q) ||
                (host.groupId?.lowercase()?.contains(q) == true)
        }
    }
    val groups = remember(filtered) {
        filtered
            .groupBy { it.groupId?.takeIf { g -> g.isNotBlank() } ?: UNGROUPED_GROUP }
            .toList()
            .sortedWith(compareBy({ if (it.first == UNGROUPED_GROUP) 1 else 0 }, { it.first.lowercase() }))
    }

    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.search_placeholder)) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
        )
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (activeSessionCount > 0) {
                item(key = "active-sessions") {
                    Card(
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpenTerminal),
                        shape = RoundedCornerShape(4.dp),
                        elevation = 2.dp,
                        backgroundColor = MaterialTheme.colors.primary,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.active_sessions_count, activeSessionCount),
                                color = MaterialTheme.colors.onPrimary,
                                style = MaterialTheme.typography.subtitle2,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                text = stringResource(R.string.action_back_to_terminal),
                                color = MaterialTheme.colors.onPrimary,
                                style = MaterialTheme.typography.button,
                            )
                        }
                    }
                }
            }
            if (filtered.isEmpty()) {
                item(key = "no-result") {
                    Text(
                        text = stringResource(R.string.no_matching_hosts, query),
                        style = MaterialTheme.typography.body2,
                        color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.padding(vertical = 24.dp),
                    )
                }
            }
            groups.forEach { (group, list) ->
                item(key = "group-$group") {
                    SectionTitle("${if (group == UNGROUPED_GROUP) stringResource(R.string.group_ungrouped) else group} · ${list.size}")
                }
                items(list, key = { it.id.value }) { host ->
                    HostRow(
                        host = host,
                        privacyMode = privacyMode,
                        onConnect = { onConnect(host) },
                        onEdit = { onEdit(host) },
                        onDelete = { pendingDelete = host },
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.subtitle2,
        color = MaterialTheme.colors.primary,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
    )
}

@Composable
private fun HostRow(
    host: HostProfile,
    privacyMode: Boolean,
    onConnect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onConnect),
        shape = RoundedCornerShape(4.dp),
        elevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 12.dp, top = 10.dp, bottom = 10.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(host, privacyMode)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = hostDisplayName(host, privacyMode),
                    style = MaterialTheme.typography.subtitle1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = when {
                        host.isLocal -> stringResource(R.string.local_terminal_android_shell)
                        privacyMode -> "••••@••••:••"
                        else -> "${host.username}@${host.host}:${host.port}"
                    },
                    style = MaterialTheme.typography.body2,
                    color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!privacyMode && !host.isLocal && !host.resumeCommand.isNullOrBlank()) {
                    Text(
                        text = stringResource(R.string.resume_command_prefix, host.resumeCommand.orEmpty()),
                        style = MaterialTheme.typography.caption,
                        color = MaterialTheme.colors.onSurface.copy(alpha = 0.5f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = stringResource(R.string.action_more))
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(onClick = { menuOpen = false; onEdit() }) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_edit))
                    }
                    DropdownMenuItem(onClick = { menuOpen = false; onDelete() }) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_delete))
                    }
                }
            }
        }
    }
}

private const val UNGROUPED_GROUP = "\u0000ungrouped"

private fun hostDisplayName(host: HostProfile, privacyMode: Boolean): String =
    host.name.ifBlank {
        when {
            host.isLocal -> AppStrings.get(R.string.local_terminal)
            privacyMode -> "••••••"
            else -> host.host
        }
    }

@Composable
private fun Avatar(host: HostProfile, privacyMode: Boolean) {
    val palette = listOf(
        Color(0xFF00695C), Color(0xFF1565C0), Color(0xFF283593), Color(0xFF6A1B9A),
        Color(0xFFEF6C00), Color(0xFF6D4C41), Color(0xFF455A64), Color(0xFF2E7D32),
    )
    val color = palette[((host.id.value.hashCode() % palette.size) + palette.size) % palette.size]
    val letter = (
        host.name.trim().firstOrNull()
            ?: when {
                host.isLocal -> 'L'
                privacyMode -> '?'
                else -> host.host.firstOrNull() ?: '?'
            }
        ).uppercaseChar().toString()
    Box(
        modifier = Modifier.size(40.dp).clip(CircleShape).background(color),
        contentAlignment = Alignment.Center,
    ) {
        Text(text = letter, color = Color.White, style = MaterialTheme.typography.subtitle2)
    }
}
