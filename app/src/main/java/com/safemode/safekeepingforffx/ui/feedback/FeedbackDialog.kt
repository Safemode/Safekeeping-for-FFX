package com.safemode.safekeepingforffx.ui.feedback

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.RateReview
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.safemode.safekeepingforffx.BuildConfig

/**
 * Ways to send feedback, opened from the drawer and from Settings. The app has no internet access
 * and sends nothing itself: each option hands a filled-in draft to the mail app, the browser or the
 * Play Store, and the player decides whether to send it. Rating is offered only to a Play install,
 * since a review can only be left for an app installed from Play.
 */
@Composable
fun FeedbackDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val info = remember(context) { readFeedbackInfo(context) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Send feedback") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(
                    text = "Found a bug, some wrong info, or have an idea for the app?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                FeedbackOption(
                    icon = Icons.Filled.Email,
                    label = "Email",
                    detail = FEEDBACK_EMAIL,
                    onClick = {
                        sendEmail(context, info)
                        onDismiss()
                    }
                )
                FeedbackOption(
                    icon = Icons.Filled.BugReport,
                    label = "Report a bug",
                    detail = "On GitHub, needs an account",
                    onClick = {
                        openLink(context, info.githubIssueUrl(IssueKind.Bug))
                        onDismiss()
                    }
                )
                FeedbackOption(
                    icon = Icons.Filled.Lightbulb,
                    label = "Suggest something",
                    detail = "On GitHub, needs an account",
                    onClick = {
                        openLink(context, info.githubIssueUrl(IssueKind.Suggestion))
                        onDismiss()
                    }
                )
                if (info.installedFromPlay) {
                    FeedbackOption(
                        icon = Icons.Filled.RateReview,
                        label = "Rate on Google Play",
                        detail = "Leave a review on the store listing",
                        onClick = {
                            openPlayListing(context)
                            onDismiss()
                        }
                    )
                }
                Text(
                    text = "Your app version, Android version and device are filled in for you. " +
                        "Nothing is sent until you send it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun FeedbackOption(icon: ImageVector, label: String, detail: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary
        )
        Column(modifier = Modifier.padding(start = 16.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun readFeedbackInfo(context: Context) = FeedbackInfo(
    versionName = BuildConfig.VERSION_NAME,
    versionCode = BuildConfig.VERSION_CODE,
    debug = BuildConfig.DEBUG,
    installer = installerOf(context),
    androidRelease = Build.VERSION.RELEASE,
    sdkInt = Build.VERSION.SDK_INT,
    manufacturer = Build.MANUFACTURER,
    model = Build.MODEL
)

/**
 * The package that installed this app. A hint, not proof: a sideload can name any installer, which
 * only matters here for whether the rating option shows.
 */
private fun installerOf(context: Context): String? = try {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        context.packageManager.getInstallSourceInfo(context.packageName).installingPackageName
    } else {
        @Suppress("DEPRECATION")
        context.packageManager.getInstallerPackageName(context.packageName)
    }
} catch (_: Exception) {
    null
}

/**
 * A draft to [FEEDBACK_EMAIL]. ACTION_SENDTO with a mailto: link is offered only to mail apps. On a
 * phone with none, the address is copied instead so it can be used from webmail.
 */
private fun sendEmail(context: Context, info: FeedbackInfo) {
    val intent = Intent(Intent.ACTION_SENDTO, info.mailtoUri().toUri()).apply {
        putExtra(Intent.EXTRA_EMAIL, arrayOf(FEEDBACK_EMAIL))
        putExtra(Intent.EXTRA_SUBJECT, info.emailSubject())
        putExtra(Intent.EXTRA_TEXT, info.emailBody())
    }
    try {
        context.startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Feedback email", FEEDBACK_EMAIL))
        Toast.makeText(
            context,
            "No email app found. The address has been copied.",
            Toast.LENGTH_LONG
        ).show()
    }
}

private fun openLink(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "No browser found to open the link.", Toast.LENGTH_LONG).show()
    }
}

/** The Play Store app when it's there, otherwise the listing in a browser. */
private fun openPlayListing(context: Context) {
    val store = Intent(Intent.ACTION_VIEW, playStoreAppUri(context.packageName).toUri())
        .setPackage(PLAY_STORE_PACKAGE)
    try {
        context.startActivity(store)
    } catch (_: ActivityNotFoundException) {
        openLink(context, playStoreWebUrl(context.packageName))
    }
}
