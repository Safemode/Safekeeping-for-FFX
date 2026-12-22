package com.safemode.safekeepingforffx

import com.safemode.safekeepingforffx.ui.feedback.FeedbackInfo
import com.safemode.safekeepingforffx.ui.feedback.IssueKind
import com.safemode.safekeepingforffx.ui.feedback.details
import com.safemode.safekeepingforffx.ui.feedback.device
import com.safemode.safekeepingforffx.ui.feedback.emailBody
import com.safemode.safekeepingforffx.ui.feedback.githubIssueUrl
import com.safemode.safekeepingforffx.ui.feedback.installSource
import com.safemode.safekeepingforffx.ui.feedback.installedFromPlay
import com.safemode.safekeepingforffx.ui.feedback.mailtoUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** What a feedback email or issue says about the app and phone, and the links that carry it. */
class FeedbackLinksTest {

    private val info = FeedbackInfo(
        versionName = "1.2.8",
        versionCode = 55,
        debug = false,
        installer = "com.android.vending",
        androidRelease = "15",
        sdkInt = 35,
        manufacturer = "Google",
        model = "Pixel 8"
    )

    @Test
    fun detailsListTheAppAndPhone() {
        assertEquals(
            "App: 1.2.8 (build 55)\n" +
                "Installed from: Google Play\n" +
                "Android: Android 15 (API 35)\n" +
                "Device: Google Pixel 8",
            info.details()
        )
    }

    @Test
    fun aDebugBuildSaysSo() {
        assertTrue(info.copy(debug = true).details().startsWith("App: 1.2.8 (build 55) debug\n"))
    }

    @Test
    fun theMakerIsNotRepeated() {
        assertEquals("Google Pixel 8", info.device)
        assertEquals("samsung SM-S921U", info.copy(manufacturer = "samsung", model = "samsung SM-S921U").device)
        assertEquals("Samsung SM-S921U", info.copy(manufacturer = "samsung", model = "SM-S921U").device)
    }

    @Test
    fun onlyAPlayInstallCountsAsPlay() {
        assertTrue(info.installedFromPlay)
        val sideloaded = info.copy(installer = "com.google.android.packageinstaller")
        assertFalse(sideloaded.installedFromPlay)
        assertEquals("Outside Google Play (com.google.android.packageinstaller)", sideloaded.installSource)
        assertEquals("Unknown", info.copy(installer = null).installSource)
        assertFalse(info.copy(installer = null).installedFromPlay)
    }

    /** Mail apps put the cursor at the end of the body, so the space to write comes last. */
    @Test
    fun theEmailBodyEndsWithRoomToWrite() {
        assertEquals("----\n${info.details()}\n----\n\n", info.emailBody())
    }

    @Test
    fun theEmailLinkCarriesSubjectAndBodyWithSpacesAsPercent20() {
        val uri = info.mailtoUri()
        assertTrue(uri.startsWith("mailto:safemode.apps.gp@gmail.com?subject=Safekeeping%20for%20FFX%20feedback%20%281.2.8%29&body="))
        assertFalse(uri.contains('+'))
        assertFalse(uri.contains(' '))
        assertTrue(uri.contains("Installed%20from%3A%20Google%20Play"))
    }

    @Test
    fun aBugReportFillsInTheVersionAndDevice() {
        assertEquals(
            "https://github.com/Safemode/Safekeeping-for-FFX/issues/new?template=bug_report.yml" +
                "&version=1.2.8%20%28build%2055%29&source=Google%20Play" +
                "&android=Android%2015%20%28API%2035%29&device=Google%20Pixel%208",
            info.githubIssueUrl(IssueKind.Bug)
        )
    }

    @Test
    fun aSuggestionFillsInOnlyTheVersion() {
        assertEquals(
            "https://github.com/Safemode/Safekeeping-for-FFX/issues/new?template=suggestion.yml" +
                "&version=1.2.8%20%28build%2055%29&source=Google%20Play",
            info.githubIssueUrl(IssueKind.Suggestion)
        )
    }

    /**
     * GitHub fills a form field from the query parameter named after its id, and silently ignores
     * one that matches nothing, so every field the app fills must exist in its template.
     */
    @Test
    fun everyFilledFieldExistsInItsIssueForm() {
        val templates = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, ".github/ISSUE_TEMPLATE") }
            .first { it.isDirectory }
        IssueKind.entries.forEach { kind ->
            val form = File(templates, kind.template).readText()
            val ids = Regex("""^\s+id:\s*(\S+)""", RegexOption.MULTILINE)
                .findAll(form).map { it.groupValues[1] }.toSet()
            val filled = info.githubIssueUrl(kind).substringAfter('?').split('&')
                .map { it.substringBefore('=') }
                .filter { it != "template" }
            filled.forEach { field ->
                assertTrue("${kind.template} has no field '$field'", field in ids)
            }
        }
    }
}
