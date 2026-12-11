package com.safemode.safekeepingforffx.ui.screens.spheregrid

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.core.content.FileProvider
import com.safemode.safekeepingforffx.data.repository.SphereGridRepository.SharedBuild
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Asks how to send a plan: as a short code to paste, or as a file that opens in the app. */
@Composable
internal fun SendPlanDialog(
    share: SharedBuild,
    onDismiss: () -> Unit,
    onSendCode: () -> Unit,
    onSendFile: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(share.name?.let { "Send \"$it\"" } ?: "Send progress") },
        text = {
            Text(
                "A code is a line of text to paste into Import code. A file opens straight " +
                    "into Safekeeping when tapped.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            TextButton(onClick = onSendCode) { Text("Send code") }
            TextButton(onClick = onSendFile) { Text("Send file") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Copies the short code and opens the share sheet with it as text. */
internal suspend fun sendPlanCode(context: Context, clipboard: Clipboard, share: SharedBuild) {
    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Sphere Grid code", share.code)))
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, share.code)
    }
    context.startActivity(Intent.createChooser(send, "Send code"))
    Toast.makeText(context, "Code copied to clipboard", Toast.LENGTH_SHORT).show()
}

/**
 * Writes the plan as a JSON file and opens the share sheet with it. The receiving app gets read
 * access to that one file through the app's [FileProvider], and the file opens back into the app's
 * Import code dialog when tapped.
 */
internal suspend fun sendPlanFile(context: Context, share: SharedBuild) {
    val uri = runCatching { withContext(Dispatchers.IO) { writePlanFile(context, share) } }.getOrNull()
    if (uri == null) {
        Toast.makeText(context, "The file couldn't be written.", Toast.LENGTH_LONG).show()
        return
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = PLAN_FILE_TYPE
        putExtra(Intent.EXTRA_STREAM, uri)
        share.name?.let { putExtra(Intent.EXTRA_SUBJECT, it) }
        // The clip carries the read grant through the chooser to whichever app is picked.
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, "Send file"))
}

/** Only the latest shared file is kept; each share replaces the one before. */
private fun writePlanFile(context: Context, share: SharedBuild): Uri {
    val dir = File(context.cacheDir, SHARED_DIR)
    dir.listFiles()?.forEach { it.delete() }
    dir.mkdirs()
    val file = File(dir, planFileName(share.name))
    file.writeText(share.json)
    return FileProvider.getUriForFile(context, "${context.packageName}.files", file)
}

/** "Tidus opener" becomes `tidus-opener-ffx-plan.json`, so the file says what it is wherever it lands. */
internal fun planFileName(name: String?): String {
    val slug = name.orEmpty()
        .lowercase()
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
        .take(40)
        .trimEnd('-')
    return if (slug.isEmpty()) "ffx-plan.json" else "$slug-ffx-plan.json"
}

/** Matches the cache path in `res/xml/shared_files.xml`. */
private const val SHARED_DIR = "shared"

private const val PLAN_FILE_TYPE = "application/json"
