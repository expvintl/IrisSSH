package dev.iris.ssh.feature.identities

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.Card
import androidx.compose.material.Icon
import androidx.compose.material.IconButton
import androidx.compose.material.MaterialTheme
import androidx.compose.material.Text
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.iris.ssh.app.AppStrings
import dev.iris.ssh.app.R
import dev.iris.ssh.core.model.AuthType
import dev.iris.ssh.core.model.Identity
import dev.iris.ssh.core.ui.IrisEmptyState

/** 身份列表。 */
@Composable
fun IdentitiesScreen(
    identities: List<Identity>,
    usage: Map<String, Int>,
    onAdd: () -> Unit,
    onEdit: (Identity) -> Unit,
    onDelete: (Identity) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (identities.isEmpty()) {
        IrisEmptyState(
            icon = Icons.Default.Person,
            title = stringResource(R.string.empty_identities_title),
            description = stringResource(R.string.empty_identities_desc),
            actionLabel = stringResource(R.string.action_new_identity),
            onAction = onAdd,
            modifier = modifier,
        )
        return
    }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(identities, key = { it.id.value }) { identity ->
            val count = usage[identity.id.value] ?: 0
            IdentityRow(
                identity = identity,
                usageCount = count,
                onClick = { onEdit(identity) },
                onDelete = { onDelete(identity) },
            )
        }
    }
}

@Composable
private fun IdentityRow(
    identity: Identity,
    usageCount: Int,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
        shape = RoundedCornerShape(4.dp),
        elevation = 1.dp,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = identity.name,
                    style = MaterialTheme.typography.subtitle1,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${identity.username} · ${authLabel(identity.authType)}" +
                        (identity.keyFingerprintSha256?.let { " · $it" } ?: ""),
                    style = MaterialTheme.typography.body2,
                    color = MaterialTheme.colors.onSurface.copy(alpha = 0.6f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (usageCount > 0) {
                    Text(
                        text = stringResource(R.string.identity_used_by, usageCount),
                        style = MaterialTheme.typography.caption,
                        color = MaterialTheme.colors.onSurface.copy(alpha = 0.5f),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            if (usageCount == 0) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.action_delete_identity), modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

internal fun authLabel(type: AuthType): String = when (type) {
    AuthType.PASSWORD -> AppStrings.get(R.string.auth_password)
    AuthType.PRIVATE_KEY -> AppStrings.get(R.string.auth_private_key)
    AuthType.KEYBOARD_INTERACTIVE -> AppStrings.get(R.string.auth_keyboard_interactive)
}
