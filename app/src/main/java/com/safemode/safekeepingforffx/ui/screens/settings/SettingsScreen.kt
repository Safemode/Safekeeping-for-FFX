package com.safemode.safekeepingforffx.ui.screens.settings

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforffx.BuildConfig
import com.safemode.safekeepingforffx.R
import com.safemode.safekeepingforffx.data.SFFX_MIME
import com.safemode.safekeepingforffx.data.backup.BackupCounts
import com.safemode.safekeepingforffx.data.backup.backupFileName
import com.safemode.safekeepingforffx.data.reference.GameVersion
import com.safemode.safekeepingforffx.data.reference.SPHERE_GRID_LABEL
import com.safemode.safekeepingforffx.data.reference.ThemePreference
import com.safemode.safekeepingforffx.ui.feedback.FeedbackDialog
import com.safemode.safekeepingforffx.ui.feedback.GITHUB_REPO_URL
import com.safemode.safekeepingforffx.ui.screens.spheregrid.FULL_EDITOR_LABEL


@Composable
fun SettingsScreen(
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val selected by viewModel.gameVersion.collectAsStateWithLifecycle()
    val theme by viewModel.theme.collectAsStateWithLifecycle()
    val resetConfirmed by viewModel.resetConfirmed.collectAsStateWithLifecycle()
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    val showHelp by viewModel.showHelp.collectAsStateWithLifecycle()
    val tapActivates by viewModel.sphereGridTapActivates.collectAsStateWithLifecycle()
    val fullNodeEditor by viewModel.sphereGridFullNodeEditor.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val busy by viewModel.busy.collectAsStateWithLifecycle()
    val backupResult by viewModel.backupResult.collectAsStateWithLifecycle()
    val incomingBackup by viewModel.incomingBackup.collectAsStateWithLifecycle()

    /**
     * The file the player picked to restore from, held while they confirm the overwrite. Saveable so
     * rotating the phone doesn't quietly close the confirmation and drop the pick.
     */
    var pendingRestore by rememberSaveable { mutableStateOf<Uri?>(null) }

    // The system file picker owns where the file goes and what it's called, so the app needs no
    // storage permission and the backup lands somewhere the player can actually find it - their
    // own Downloads folder, Drive, wherever they choose.
    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(SFFX_MIME)
    ) { uri ->
        if (uri != null) viewModel.backUp(contentSink(context.contentResolver, uri))
    }
    // Picking comes first and the overwrite warning comes after, so the warning can name the file
    // that is about to replace everything - and backing out of the picker costs nothing.
    //
    // Deliberately not filtered by type: Android doesn't know .sffx, older backups are .json, and
    // providers label even a .json file inconsistently - some report octet-stream, some nothing at
    // all. A filter that hides the player's own backup is worse than one that shows too much. The
    // file's contents are validated on read.
    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        pendingRestore = uri
    }

    // A save is confirmed with a toast and acknowledged straight away. Restores and failures land in
    // a dialog below instead and stay until dismissed: one replaced everything the player had, and
    // the other needs to be read, not glanced at.
    LaunchedEffect(backupResult) {
        if (backupResult is BackupEvent.Saved) {
            Toast.makeText(context, "Backup saved", Toast.LENGTH_SHORT).show()
            viewModel.acknowledgeBackupResult()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        // Grouped by what each setting is about. The release comes first: it decides what every
        // list flags and counts, where the rest only change how the app looks or behaves.
        SettingsSectionHeader("Game version")
        Text(
            text = "Dark Aeons were added in the International release. On the original NA PS2 " +
                "release they don't exist, so the guarded-area warnings are hidden.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Column(
            modifier = Modifier
                .padding(top = 4.dp)
                .selectableGroup()
        ) {
            GameVersion.entries.forEach { version ->
                ChoiceRow(
                    label = version.label,
                    description = version.description,
                    selected = version == selected,
                    onSelect = { viewModel.setGameVersion(version) }
                )
            }
        }
        Text(
            text = "Items that are permanently missable - the Home primers and the Bevelle " +
                "primer - stay flagged in both versions.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)
        )

        HorizontalDivider()
        SettingsSectionHeader("Appearance")
        ThemeDropdownRow(
            selected = theme,
            onSelect = { viewModel.setTheme(it) }
        )
        SwitchRow(
            label = "Show help button",
            description = "A help button at the top right of screens that have tips, such as when " +
                "an item becomes missable or how a list works.",
            checked = showHelp,
            onCheckedChange = viewModel::setShowHelp
        )

        HorizontalDivider()
        SettingsSectionHeader(SPHERE_GRID_LABEL)
        SwitchRow(
            label = "Tap to activate",
            description = "A tap activates a node for the selected character and a long-press " +
                "opens its details and editor. When off, a tap opens the details instead.",
            checked = tapActivates,
            onCheckedChange = viewModel::setSphereGridTapActivates
        )
        SwitchRow(
            label = FULL_EDITOR_LABEL,
            description = "What you can rewrite a node into. Off offers only the spheres a max-stats " +
                "plan places - HP +300, MP +40 and the +4 attributes - and leaves ability nodes " +
                "activate-only, so Skill, Special, White Magic and Black Magic keep the abilities " +
                "the game put there. On adds every other attribute value, all 85 abilities, and " +
                "lets ability nodes be overwritten.",
            checked = fullNodeEditor,
            onCheckedChange = viewModel::setSphereGridFullNodeEditor
        )

        HorizontalDivider()
        SettingsSectionHeader("Your data")
        BackupSection(
            busy = busy,
            onBackUp = {
                // The picker opens with the name pre-filled; the player can rename it, and the
                // date is already in the suggestion so most won't need to.
                backupLauncher.launch(backupFileName())
            },
            // "*/*" for the reason given where the launcher is declared.
            onRestore = { restoreLauncher.launch(arrayOf("*/*")) }
        )
        Text(
            text = "Reset progress",
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
        )
        Text(
            text = "Unchecks every item in every list - useful when starting a new playthrough. " +
                "Your game version choice is kept.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
        Button(
            onClick = { showResetDialog = true },
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError
            ),
            modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 24.dp)
        ) {
            Text("Reset all progress")
        }

        HorizontalDivider()
        SettingsSectionHeader("About")
        AboutSection()
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset all progress?") },
            text = {
                Text(
                    "Every checklist, favorite, capture count and Sphere Grid edit and path " +
                        "will be cleared. Party plans, paths and settings are kept. This can't be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetProgress()
                        showResetDialog = false
                    }
                ) {
                    Text("Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (resetConfirmed) {
        AlertDialog(
            onDismissRequest = { viewModel.acknowledgeReset() },
            title = { Text("Progress reset") },
            text = { Text("Every list is back to zero.") },
            confirmButton = {
                TextButton(onClick = { viewModel.acknowledgeReset() }) { Text("OK") }
            }
        )
    }

    pendingRestore?.let { uri ->
        // Looked up once per picked file rather than on every recomposition, and only for the
        // name - nothing is read from the file itself until the player confirms.
        val fileName = remember(uri) { displayName(context.contentResolver, uri) }
        RestoreConfirmDialog(
            fileName = fileName,
            onRestore = {
                pendingRestore = null
                viewModel.restore(contentSource(context.contentResolver, uri))
            },
            onDismiss = { pendingRestore = null }
        )
    }

    // A backup file opened with the app from outside it gets the same question as one picked here.
    // A file picked here meanwhile is asked about first.
    if (pendingRestore == null) {
        incomingBackup?.let { backup ->
            RestoreConfirmDialog(
                fileName = backup.fileName,
                onRestore = viewModel::restoreIncoming,
                onDismiss = viewModel::dismissIncoming
            )
        }
    }

    when (val result = backupResult) {
        is BackupEvent.Restored -> AlertDialog(
            onDismissRequest = { viewModel.acknowledgeBackupResult() },
            title = { Text("Backup restored") },
            text = { Text(result.counts.summary()) },
            confirmButton = {
                TextButton(onClick = { viewModel.acknowledgeBackupResult() }) { Text("OK") }
            }
        )
        is BackupEvent.Failed -> AlertDialog(
            onDismissRequest = { viewModel.acknowledgeBackupResult() },
            title = { Text("That didn't work") },
            text = { Text(result.reason) },
            confirmButton = {
                TextButton(onClick = { viewModel.acknowledgeBackupResult() }) { Text("OK") }
            }
        )
        else -> Unit
    }
}

/** Asks before a restore replaces everything, naming the file when its name is known. */
@Composable
private fun RestoreConfirmDialog(fileName: String?, onRestore: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restore from this backup?") },
        text = {
            Text(
                buildString {
                    if (fileName != null) append("$fileName\n\n")
                    append(
                        "Everything you have now - checklists, favorites, capture counts, " +
                            "the Sphere Grid, your party plans and paths, and these settings - is " +
                            "replaced by what's in this file. This can't be undone, so back " +
                            "up first if you might want your current progress."
                    )
                }
            )
        },
        confirmButton = {
            TextButton(onClick = onRestore) {
                Text("Restore", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * What a restore brought in, one line per section that had anything. An empty backup is called out
 * rather than reported as five zeroes - it's the one result the player is likely to have not meant.
 */
private fun BackupCounts.summary(): String {
    val progress = progressSummary()
    if (settingsRestored) return progress
    return "$progress\n\nThe backup's settings couldn't be saved, so your current settings were kept."
}

private fun BackupCounts.progressSummary(): String {
    if (isEmpty) return "That backup was empty, so everything is now cleared."
    return buildList {
        if (checkedItems > 0) add("$checkedItems checked ${"item".plural(checkedItems)}")
        if (favorites > 0) add("$favorites ${"favorite".plural(favorites)}")
        if (capturedFiends > 0) add("$capturedFiends captured ${"fiend".plural(capturedFiends)}")
        if (gridEdits > 0) add("$gridEdits grid ${"edit".plural(gridEdits)}")
        if (gridActivations > 0) add("$gridActivations activated ${"node".plural(gridActivations)}")
        if (savedRoutes > 0) add("$savedRoutes party ${"plan".plural(savedRoutes)}")
        if (pointRoutes > 0) add("$pointRoutes ${"path".plural(pointRoutes)}")
    }.joinToString(separator = "\n", prefix = "Restored:\n") { "- $it" }
}

private fun String.plural(count: Int): String = if (count == 1) this else "${this}s"

/**
 * Backup and restore. Both directions go through the system file picker, so the player chooses the
 * location and no storage permission is needed.
 *
 * Deliberately just the two buttons: what a backup holds is obvious from the label, and the one
 * thing that genuinely needs saying - that restoring replaces rather than merges - is said in the
 * confirmation dialog, where it can name the file and where the player is actually about to act
 * on it.
 */
@Composable
private fun BackupSection(
    busy: Boolean,
    onBackUp: () -> Unit,
    onRestore: () -> Unit
) {
    Text(
        text = "Backup and restore",
        style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
    )

    Row(
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(onClick = onBackUp, enabled = !busy) { Text("Back up now") }
        OutlinedButton(onClick = onRestore, enabled = !busy) { Text("Restore") }
        if (busy) {
            CircularProgressIndicator(
                strokeWidth = 2.dp,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Everything here is read from BuildConfig rather than typed in, so bumping versionName in
 * app/build.gradle.kts is the only edit needed to change what the app reports.
 */
@Composable
private fun AboutSection() {
    val uriHandler = LocalUriHandler.current
    val version = buildString {
        append(BuildConfig.VERSION_NAME)
        append(" (build ")
        append(BuildConfig.VERSION_CODE)
        append(")")
        if (BuildConfig.DEBUG) append(" debug")
    }

    InfoRow(label = "App", value = stringResource(R.string.app_name))
    InfoRow(label = "Version", value = version)
    InfoRow(label = "Developer", value = "Safemode")

    LinkRow(
        label = "Source code",
        value = "github.com/Safemode/Safekeeping-for-FFX",
        onClick = { uriHandler.openUri(GITHUB_REPO_URL) }
    )
    // The same options as Feedback in the drawer.
    var feedbackOpen by rememberSaveable { mutableStateOf(false) }
    LinkRow(
        label = "Send feedback",
        value = "Email, GitHub or Google Play",
        external = false,
        onClick = { feedbackOpen = true }
    )
    if (feedbackOpen) FeedbackDialog(onDismiss = { feedbackOpen = false })
    LinkRow(
        label = "Standard grid data",
        value = "theroymind/ffx-helper",
        onClick = { uriHandler.openUri("https://github.com/theroymind/ffx-helper") }
    )
    LinkRow(
        label = "Expert grid data",
        value = "Grayfox96/FFX-Sphere-Grid-viewer",
        onClick = { uriHandler.openUri("https://github.com/Grayfox96/FFX-Sphere-Grid-viewer") }
    )

    Text(
        text = "Checklist and reference data is compiled from the official guide and from " +
            "community references. The Standard Sphere Grid layout is adapted from the " +
            "theroymind/ffx-helper project; the Expert Sphere Grid is from the game-extracted data " +
            "in Grayfox96/FFX-Sphere-Grid-viewer (MIT). Corrections are welcome through Send " +
            "feedback above.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp)
    )
    Text(
        text = "Final Fantasy X is a trademark of Square Enix Holdings Co., Ltd. This is an " +
            "unofficial fan-made tracker and is not affiliated with or endorsed by Square Enix.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)
    )
}

/**
 * Names a group of settings. Smaller than a row's own label and in the accent colour, so it reads as
 * a heading over the rows below rather than as one more setting, and marked as a heading so a screen
 * reader can jump between the groups.
 */
@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 4.dp)
            .semantics { heading() }
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LinkRow(
    label: String,
    value: String,
    /** Whether the row leaves the app, which the trailing icon says. Off for one that opens a dialog. */
    external: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = value,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (external) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * One row instead of four. The selected option's description stays visible underneath, so the
 * useful part (what "Midnight" actually does) isn't hidden behind the menu.
 */
@Composable
private fun ThemeDropdownRow(
    selected: ThemePreference,
    onSelect: (ThemePreference) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { expanded = true }
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 12.dp)
            ) {
                Text(text = "Theme", style = MaterialTheme.typography.titleMedium)
                Text(
                    text = selected.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = selected.label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            ThemePreference.entries.forEach { option ->
                DropdownMenuItem(
                    text = {
                        Column(modifier = Modifier.padding(vertical = 4.dp)) {
                            Text(option.label, style = MaterialTheme.typography.bodyLarge)
                            Text(
                                text = option.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    trailingIcon = {
                        if (option == selected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun ChoiceRow(
    label: String,
    description: String,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                role = Role.RadioButton,
                onClick = onSelect
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Column(modifier = Modifier.padding(start = 16.dp)) {
            Text(text = label, style = MaterialTheme.typography.titleSmall)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** The whole row toggles, not just the switch - the same tap-target rule the lists follow. */
@Composable
private fun SwitchRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.titleMedium)
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp)
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            modifier = Modifier.padding(start = 16.dp)
        )
    }
}
