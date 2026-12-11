package com.safemode.safekeepingforffx

import com.safemode.safekeepingforffx.data.backup.BACKUP_ABOUT
import com.safemode.safekeepingforffx.data.backup.BACKUP_FORMAT
import com.safemode.safekeepingforffx.data.backup.BACKUP_VERSION
import com.safemode.safekeepingforffx.data.backup.BackupChecklistEntry
import com.safemode.safekeepingforffx.data.backup.BackupCodec
import com.safemode.safekeepingforffx.data.backup.BackupFavorite
import com.safemode.safekeepingforffx.data.backup.BackupFile
import com.safemode.safekeepingforffx.data.backup.BackupMonsterCapture
import com.safemode.safekeepingforffx.data.backup.BackupPointRoute
import com.safemode.safekeepingforffx.data.backup.BackupSettings
import com.safemode.safekeepingforffx.data.backup.BackupSphereGridActivation
import com.safemode.safekeepingforffx.data.backup.BackupSphereGridEdit
import com.safemode.safekeepingforffx.data.backup.BackupSphereGridRoute
import com.safemode.safekeepingforffx.data.backup.backupFileName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * A backup file is the player's only copy of a playthrough they may have spent months on, so the
 * format has to round-trip every section exactly and refuse anything it cannot safely apply. The
 * envelope is strict - a file that isn't ours, or is from a newer format, fails outright rather
 * than restoring half of itself over live progress.
 */
class BackupCodecTest {

    private companion object {
        const val PLAN = """{"v":2,"grid":"STANDARD","name":"Opener","events":[["A","TIDUS","n1"]]}"""
    }

    private fun sample() = BackupFile(
        appVersion = "0.8.1",
        appVersionCode = 18,
        createdAt = "2026-07-24T14:32:10Z",
        settings = BackupSettings(
            gameVersion = "ORIGINAL_PS2",
            theme = "MIDNIGHT",
            showHelp = false,
            sphereGridTapActivates = true,
            sphereGridFullNodeEditor = null,
            checklistSorts = mapOf("celestial_weapons" to "CHRONOLOGICAL"),
            homeOrder = listOf("monsterArena", "celestial_weapons", "al_bhed_primers"),
            homeHidden = listOf("al_bhed_primers"),
            hideFound = mapOf("al_bhed_primers" to true, "monsterArena" to false)
        ),
        checklists = listOf(
            BackupChecklistEntry("al_bhed_primers", "primer_01", true, 1_700_000_000_000),
            BackupChecklistEntry("al_bhed_primers", "primer_02", false, 1_700_000_000_001)
        ),
        favorites = listOf(
            BackupFavorite("celestial_weapons", "celestial_tidus_crest", 1_700_000_000_004),
            BackupFavorite("monsterArena", "dingo", 1_700_000_000_005)
        ),
        monsterCaptures = listOf(BackupMonsterCapture("dingo", 7, 1_700_000_000_002)),
        sphereGridEdits = listOf(BackupSphereGridEdit("s_n12", "A:STRENGTH:4", 3)),
        sphereGridActivations = listOf(
            BackupSphereGridActivation("TIDUS", "s_n12", 4),
            BackupSphereGridActivation("YUNA", "s_n40", 5)
        ),
        sphereGridRoutes = listOf(
            BackupSphereGridRoute("Tidus opener", "STANDARD", 1_700_000_000_003, 1_700_000_000_009, "{\"v\":2}")
        ),
        pointRoutes = listOf(
            BackupPointRoute(
                name = "Tidus to MP +20",
                gridType = "STANDARD",
                character = "TIDUS",
                mode = "SHORTEST",
                nodeIds = listOf("n479", "n480", "n481"),
                lockIds = listOf("n480"),
                moveQuarters = 8,
                createdAt = 1_700_000_000_010,
                updatedAt = 1_700_000_000_011
            )
        )
    )

    @Test
    fun everySectionRoundTrips() {
        val backup = sample()
        assertEquals(backup, BackupCodec.decode(BackupCodec.encode(backup)).getOrThrow())
    }

    @Test
    fun emptyBackupRoundTrips() {
        // A brand new install has nothing to back up. That must still produce a readable file
        // rather than something the restore later chokes on.
        val backup = BackupFile(createdAt = "2026-07-24T14:32:10Z")
        val decoded = BackupCodec.decode(BackupCodec.encode(backup)).getOrThrow()
        assertEquals(backup, decoded)
        assertTrue(decoded.counts.isEmpty)
    }

    @Test
    fun writesFormatAndVersion() {
        val json = BackupCodec.encode(sample())
        assertTrue(json.contains("\"format\": \"$BACKUP_FORMAT\""))
        assertTrue(json.contains("\"version\": $BACKUP_VERSION"))
    }

    @Test
    fun saysItIsAWholeAppBackupNearTheTop() {
        // Plans and backups share the .sffx extension, so the file says which it is up front.
        val lines = BackupCodec.encode(sample()).lines()
        assertTrue(lines[1].contains("\"format\": \"$BACKUP_FORMAT\""))
        assertTrue(lines[2].contains("\"about\": \"$BACKUP_ABOUT\""))
    }

    @Test
    fun tellsABackupFromAPlan() {
        assertTrue(BackupCodec.isBackup(BackupCodec.encode(sample())))
        // A backup this app can't restore is still a backup, so the restore can say why.
        assertTrue(BackupCodec.isBackup("""{"format":"$BACKUP_FORMAT","version":99}"""))
        assertFalse(BackupCodec.isBackup(PLAN))
        assertFalse(BackupCodec.isBackup("not json"))
    }

    @Test
    fun restoringAPlanSaysItIsAPlan() {
        val reason = BackupCodec.decode(PLAN).exceptionOrNull()?.message.orEmpty()
        assertTrue(reason.contains("Sphere Grid plan, not a backup"))
    }

    @Test
    fun jsonIsIndentedForReading() {
        // A backup is a file the player keeps and may want to open. Being readable is part of it.
        assertTrue(BackupCodec.encode(sample()).contains("\n  \""))
    }

    @Test
    fun countsOnlyReportWhatWasKept() {
        // Unchecked rows are carried in the file but are not "progress" to report back.
        val counts = sample().counts
        assertEquals(1, counts.checkedItems)
        assertEquals(2, counts.favorites)
        assertEquals(1, counts.capturedFiends)
        assertEquals(1, counts.gridEdits)
        assertEquals(2, counts.gridActivations)
        assertEquals(1, counts.savedRoutes)
        assertEquals(1, counts.pointRoutes)
        assertFalse(counts.isEmpty)
    }

    @Test
    fun aFileFromBeforePointRoutesDecodesWithNone() {
        val decoded = BackupCodec.decode(
            """{"format":"$BACKUP_FORMAT","version":$BACKUP_VERSION,"sphereGridRoutes":[]}"""
        ).getOrThrow()
        assertTrue(decoded.pointRoutes.isEmpty())
        assertEquals(0, decoded.counts.pointRoutes)
    }

    @Test
    fun aPointRouteWithOnlyItsRequiredFieldsDecodes() {
        val decoded = BackupCodec.decode(
            """{"format":"$BACKUP_FORMAT","version":$BACKUP_VERSION,"pointRoutes":[
                {"name":"A","gridType":"EXPERT","character":"LULU","mode":"NO_LOCKS",
                 "nodeIds":["x1","x2"],"createdAt":5}]}"""
        ).getOrThrow()
        val route = decoded.pointRoutes.single()
        assertEquals(listOf("x1", "x2"), route.nodeIds)
        assertTrue(route.lockIds.isEmpty())
        assertEquals(0, route.moveQuarters)
        assertEquals(0L, route.updatedAt)
    }

    @Test
    fun rejectsAnotherAppsJson() {
        val result = BackupCodec.decode("""{"format":"something-else","version":1}""")
        assertTrue(result.isFailure)
    }

    @Test
    fun rejectsJsonWithoutTheFormatHeader() {
        // These used to decode as an empty backup, since the format field has a default, and a
        // restore would then have cleared everything.
        assertTrue(BackupCodec.decode("{}").isFailure)
        assertTrue(BackupCodec.decode("""{"version":1,"checklists":[]}""").isFailure)
        assertTrue(BackupCodec.decode(PLAN).isFailure)
    }

    @Test
    fun aDamagedBackupSaysSo() {
        val reason = BackupCodec.decode("""{"format":"$BACKUP_FORMAT","checklists":"oops"}""")
            .exceptionOrNull()?.message.orEmpty()
        assertTrue(reason.contains("damaged"))
    }

    @Test
    fun rejectsNonJson() {
        assertTrue(BackupCodec.decode("this is not a backup").isFailure)
    }

    @Test
    fun rejectsNewerFormatVersion() {
        val result = BackupCodec.decode("""{"format":"$BACKUP_FORMAT","version":99}""")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message.orEmpty().contains("newer version"))
    }

    @Test
    fun missingSectionsDecodeAsEmpty() {
        // Only the envelope is required, so a hand-written or partial file still restores.
        val decoded = BackupCodec.decode(
            """{"format":"$BACKUP_FORMAT","version":$BACKUP_VERSION}"""
        ).getOrThrow()
        assertTrue(decoded.checklists.isEmpty())
        // A file written before Favorites existed has no section for them, which has to read as
        // "nothing was ever starred" rather than failing the restore.
        assertTrue(decoded.favorites.isEmpty())
        assertTrue(decoded.monsterCaptures.isEmpty())
        assertTrue(decoded.sphereGridEdits.isEmpty())
        assertTrue(decoded.sphereGridActivations.isEmpty())
        assertTrue(decoded.sphereGridRoutes.isEmpty())
    }

    @Test
    fun routeFromAnOlderBuildDecodesWithoutUpdatedAt() {
        // A route written before routes tracked an edit time has no `updatedAt` field. It must
        // default to 0 (the restore reads that as "same as createdAt") rather than failing.
        val decoded = BackupCodec.decode(
            """
            {"format":"$BACKUP_FORMAT","version":$BACKUP_VERSION,
             "sphereGridRoutes":[{"name":"Old route","gridType":"STANDARD",
             "createdAt":1700000000003,"payload":"{}"}]}
            """.trimIndent()
        ).getOrThrow()
        assertEquals(1, decoded.sphereGridRoutes.size)
        assertEquals(0L, decoded.sphereGridRoutes.first().updatedAt)
    }

    @Test
    fun settingsFromAnOlderBuildStillDecode() {
        // Files written before list orders were remembered have no `checklistSorts` at all. That
        // has to read as "no list was ever reordered" rather than failing the whole restore.
        val decoded = BackupCodec.decode(
            """
            {"format":"$BACKUP_FORMAT","version":$BACKUP_VERSION,
             "settings":{"gameVersion":"ORIGINAL_PS2","showHelp":false}}
            """.trimIndent()
        ).getOrThrow()
        assertEquals("ORIGINAL_PS2", decoded.settings?.gameVersion)
        assertEquals(emptyMap<String, String>(), decoded.settings?.checklistSorts)
        // Nor does a file from before lists could hide what is found: every list shows everything.
        assertEquals(emptyMap<String, Boolean>(), decoded.settings?.hideFound)
    }

    @Test
    fun homeLayoutFromAnOlderBuildDecodesAsNull() {
        // A file written before Home could be reordered has no home fields. They must read as null -
        // "leave Home as it is" - rather than as an empty order that would wipe a saved arrangement.
        val decoded = BackupCodec.decode(
            """{"format":"$BACKUP_FORMAT","version":$BACKUP_VERSION,"settings":{"showHelp":false}}"""
        ).getOrThrow()
        assertNull(decoded.settings?.homeOrder)
        assertNull(decoded.settings?.homeHidden)
    }

    @Test
    fun homeLayoutRoundTrips() {
        val decoded = BackupCodec.decode(BackupCodec.encode(sample())).getOrThrow()
        assertEquals(
            listOf("monsterArena", "celestial_weapons", "al_bhed_primers"),
            decoded.settings?.homeOrder
        )
        assertEquals(listOf("al_bhed_primers"), decoded.settings?.homeHidden)
    }

    @Test
    fun fileNameCarriesAppNameAndDate() {
        val name = backupFileName()
        assertTrue(name.startsWith("safekeeping-for-ffx-backup-"))
        assertTrue(name.endsWith(".sffx"))
        val stamp = name.removePrefix("safekeeping-for-ffx-backup-").removeSuffix(".sffx")
        // Parses as a real date and time, so two backups on one day never collide.
        assertNotNull(SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).apply { isLenient = false }.parse(stamp))
    }
}
