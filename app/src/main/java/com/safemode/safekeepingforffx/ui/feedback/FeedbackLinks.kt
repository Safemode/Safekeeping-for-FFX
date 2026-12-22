package com.safemode.safekeepingforffx.ui.feedback

import java.net.URLEncoder

/** The address on the Play Store listing. Feedback email goes here. */
const val FEEDBACK_EMAIL = "safemode.apps.gp@gmail.com"

const val GITHUB_REPO_URL = "https://github.com/Safemode/Safekeeping-for-FFX"

/** The Play Store app, which reports itself as the installer of anything installed from Play. */
const val PLAY_STORE_PACKAGE = "com.android.vending"

/**
 * What a feedback message says about the app and the phone, so a report doesn't need a round of
 * "which version are you on?" first. Read once by the dialog and turned into text here, away from
 * Android, so the wording and links can be tested.
 */
data class FeedbackInfo(
    val versionName: String,
    val versionCode: Int,
    val debug: Boolean,
    /** The package that installed the app, as Android reports it. Null when it doesn't know. */
    val installer: String?,
    /** Android's own version name, e.g. "15". */
    val androidRelease: String,
    val sdkInt: Int,
    val manufacturer: String,
    val model: String
)

val FeedbackInfo.installedFromPlay: Boolean get() = installer == PLAY_STORE_PACKAGE

/** e.g. "1.2.8 (build 55)", with " debug" on a debug build. */
val FeedbackInfo.appVersion: String
    get() = "$versionName (build $versionCode)" + if (debug) " debug" else ""

/**
 * Where the app came from, as far as the phone knows. A GitHub APK is installed by whatever opened
 * it - a file manager, a browser, the system installer - so anything but Play is named by package.
 */
val FeedbackInfo.installSource: String
    get() = when (installer) {
        PLAY_STORE_PACKAGE -> "Google Play"
        null, "" -> "Unknown"
        else -> "Outside Google Play ($installer)"
    }

val FeedbackInfo.androidVersion: String get() = "Android $androidRelease (API $sdkInt)"

/**
 * The maker is left off when the model already starts with it, so a Pixel reads "Google Pixel 8"
 * and not "Google Google Pixel 8".
 */
val FeedbackInfo.device: String
    get() = if (model.startsWith(manufacturer, ignoreCase = true)) {
        model
    } else {
        "${manufacturer.replaceFirstChar { it.uppercase() }} $model"
    }

/** The app and phone details at the top of a feedback email. */
fun FeedbackInfo.details(): String = listOf(
    "App: $appVersion",
    "Installed from: $installSource",
    "Android: $androidVersion",
    "Device: $device"
).joinToString("\n")

fun FeedbackInfo.emailSubject(): String = "Safekeeping for FFX feedback ($versionName)"

/**
 * The details first, set off so they read as added by the app, then room to write. No intent can
 * place the cursor: the mail app decides, and the common ones put it at the end of the body, which
 * this leaves on a blank line under the details rather than under the player's own text.
 */
fun FeedbackInfo.emailBody(): String = "----\n${details()}\n----\n\n"

/**
 * A mailto: link with the subject and body in it. The email intent also carries them as extras,
 * but some mail apps read only one or the other.
 */
fun FeedbackInfo.mailtoUri(): String =
    "mailto:$FEEDBACK_EMAIL?subject=${encode(emailSubject())}&body=${encode(emailBody())}"

/** The two GitHub issue forms in .github/ISSUE_TEMPLATE. Their field ids must match these. */
enum class IssueKind(val template: String) {
    Bug("bug_report.yml"),
    Suggestion("suggestion.yml")
}

/**
 * The new-issue page for [kind], with the version and device fields already filled in. GitHub
 * fills a form field from the query parameter named after its id.
 */
fun FeedbackInfo.githubIssueUrl(kind: IssueKind): String {
    val fields = buildList {
        add("template" to kind.template)
        add("version" to appVersion)
        add("source" to installSource)
        if (kind == IssueKind.Bug) {
            add("android" to androidVersion)
            add("device" to device)
        }
    }
    return "$GITHUB_REPO_URL/issues/new?" +
        fields.joinToString("&") { (key, value) -> "$key=${encode(value)}" }
}

/** Opens the listing in the Play Store app. */
fun playStoreAppUri(packageName: String): String = "market://details?id=$packageName"

/** The same listing in a browser, for a phone without the Play Store app. */
fun playStoreWebUrl(packageName: String): String =
    "https://play.google.com/store/apps/details?id=$packageName"

/**
 * Percent-encodes for a query value. URLEncoder is written for HTML forms and turns spaces into "+",
 * which mail apps leave as a literal plus, so spaces are put back as %20.
 */
private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")
