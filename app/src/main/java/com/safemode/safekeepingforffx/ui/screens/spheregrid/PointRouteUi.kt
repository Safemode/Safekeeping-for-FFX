package com.safemode.safekeepingforffx.ui.screens.spheregrid

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.safemode.safekeepingforffx.data.reference.GridPath
import com.safemode.safekeepingforffx.data.reference.NodeContent
import com.safemode.safekeepingforffx.data.reference.SphereGridNode
import com.safemode.safekeepingforffx.data.repository.SphereGridRepository

/**
 * The name the save dialog suggests for a path, e.g. "Tidus to MP +20". The destination is what
 * tells two saved paths apart; the start is usually just wherever the character was.
 */
internal fun pointRouteName(
    characterName: String,
    path: GridPath,
    nodesById: Map<String, SphereGridNode>,
    state: SphereGridUiState
): String {
    val end = nodesById[path.nodeIds.last()] ?: return characterName
    val content = state.current(end)
    val label = if (content is NodeContent.Empty) {
        "blank node"
    } else {
        content.label()
    }
    return "$characterName to $label"
}

/** Header shown while stepping through a saved path: its name, a way out, and Save. */
@Composable
internal fun PointRouteBar(
    view: PointRouteViewState,
    onExit: () -> Unit,
    onSave: () -> Unit
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    Column(modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onExit) {
                Icon(Icons.Filled.Close, contentDescription = "Stop stepping through", tint = onSurface)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (view.isSaved) "Saved path" else "Planned path (not saved)",
                    style = MaterialTheme.typography.labelSmall,
                    color = muted
                )
                Text(
                    view.name ?: "${view.character.displayName}'s path",
                    style = MaterialTheme.typography.titleMedium,
                    color = onSurface,
                    maxLines = 1
                )
            }
            if (!view.isSaved) {
                OutlinedButton(onClick = onSave) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save", maxLines = 1)
                }
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 12.dp)
        ) {
            ColorDot(view.character.activationColor())
            Spacer(Modifier.width(8.dp))
            Text(
                "${view.character.displayName} · ${view.mode.label} · ${view.path.costSummary()}",
                style = MaterialTheme.typography.bodySmall,
                color = muted
            )
        }
    }
}

/** One row in the saved paths library: tap to step through, overflow to rename or delete. */
@Composable
internal fun PointRouteRow(
    route: SphereGridRepository.PointRoute,
    onView: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onView)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(route.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(
                "${route.gridType.label} grid · ${route.character.displayName} · ${route.mode.label}",
                style = MaterialTheme.typography.labelMedium,
                color = muted
            )
            Text(route.path.costSummary(), style = MaterialTheme.typography.labelMedium, color = muted)
            Text(
                "Updated ${formatRouteTimestamp(route.updatedAt)}",
                style = MaterialTheme.typography.labelMedium,
                color = muted
            )
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Route actions")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(text = { Text("Step through") }, onClick = { menu = false; onView() })
                DropdownMenuItem(text = { Text("Rename") }, onClick = { menu = false; onRename() })
                DropdownMenuItem(text = { Text("Delete") }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

/** Names a path and saves it to the saved paths library. */
@Composable
internal fun SavePointRouteDialog(
    suggestedName: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var name by rememberSaveable(suggestedName) { mutableStateOf(suggestedName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save path") },
        text = {
            ScrollingDialogBody {
                Text(
                    "Keeps this path as it is now, so it can be stepped through later from " +
                        "Saved paths in the Library.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Path name") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onSave(name.trim()) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
