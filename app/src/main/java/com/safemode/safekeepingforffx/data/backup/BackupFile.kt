package com.safemode.safekeepingforffx.data.backup

import com.safemode.safekeepingforffx.data.SFFX_EXTENSION
import com.safemode.safekeepingforffx.data.reference.SphereGridBuildCodec
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Identifies the file as one of ours. A restore checks this before anything else, so pointing the
 * picker at an unrelated .json fails with a clear message instead of a half-applied import.
 */
const val BACKUP_FORMAT = "safekeeping-for-ffx-backup"

/**
 * The format version written today. Bump it only when the shape changes in a way an older app
 * could not read; adding an optional section does not need a bump, because a missing section
 * decodes as empty.
 */
const val BACKUP_VERSION = 1

/** Versions [BackupCodec.decode] will read. */
private val SUPPORTED_BACKUP_VERSIONS = setOf(1)

/**
 * A line for whoever opens the file as text. A backup and a Sphere Grid plan share the `.sffx`
 * extension, so this says which one this is and where it goes back in. Never read by a restore.
 */
const val BACKUP_ABOUT = "A full Safekeeping for FFX backup: every list, favorite, capture count and " +
    "setting, and the whole Sphere Grid Planner. It isn't a single Sphere Grid plan. Restore it from " +
    "Settings, under Your data, or open the file with Safekeeping."

/**
 * Everything the player has done, as one plain-JSON document: their settings, every checklist tick,
 * every Monster Arena count, and the whole Sphere Grid Planner - node edits, per-character paths,
 * the saved routes library and the point-to-point routes library.
 *
 * Rows are carried close to how the database stores them (ids, counts, `seq` ordering) rather than
 * as a prettied-up view, because a restore has to reproduce the state exactly - including the
 * timeline order a saved route replays in. Reference data is never included: the item, fiend and
 * grid definitions ship with the app, so a backup only holds what the player themselves produced.
 * That also keeps the file small and readable enough to inspect or hand-edit.
 */
@JsonClass(generateAdapter = true)
data class BackupFile(
    /** Always [BACKUP_FORMAT] on a file we wrote. */
    val format: String = BACKUP_FORMAT,
    /** Always [BACKUP_ABOUT] on a file we write. Informational, like the app version below. */
    val about: String? = BACKUP_ABOUT,
    val version: Int = BACKUP_VERSION,
    /** Which app build produced the file. Informational - a restore never refuses on these. */
    val appVersion: String? = null,
    val appVersionCode: Int? = null,
    /** ISO-8601 UTC, e.g. `2026-07-24T14:32:10Z`. Informational, same as the app version. */
    val createdAt: String? = null,
    val settings: BackupSettings? = null,
    val checklists: List<BackupChecklistEntry> = emptyList(),
    val favorites: List<BackupFavorite> = emptyList(),
    val monsterCaptures: List<BackupMonsterCapture> = emptyList(),
    val sphereGridEdits: List<BackupSphereGridEdit> = emptyList(),
    val sphereGridActivations: List<BackupSphereGridActivation> = emptyList(),
    val sphereGridRoutes: List<BackupSphereGridRoute> = emptyList(),
    /** Missing from files written before 1.1.0, which decodes as an empty library. */
    val pointRoutes: List<BackupPointRoute> = emptyList()
) {
    /** How many rows of each kind, for the "restored X, Y, Z" confirmation. */
    val counts: BackupCounts
        get() = BackupCounts(
            checkedItems = checklists.count { it.isChecked },
            favorites = favorites.size,
            capturedFiends = monsterCaptures.count { it.count > 0 },
            gridEdits = sphereGridEdits.size,
            gridActivations = sphereGridActivations.size,
            savedRoutes = sphereGridRoutes.size,
            pointRoutes = pointRoutes.size
        )
}

/**
 * The Settings screen's own choices. Stored by enum *name* rather than ordinal, exactly as
 * DataStore holds them, so reordering an enum in a later release cannot silently change what a
 * restore applies. Every field is nullable: a file missing one leaves that setting alone.
 */
@JsonClass(generateAdapter = true)
data class BackupSettings(
    val gameVersion: String? = null,
    val theme: String? = null,
    val showHelp: Boolean? = null,
    val sphereGridTapActivates: Boolean? = null,
    val sphereGridFullNodeEditor: Boolean? = null,
    /**
     * Which order each checklist was last read in, keyed by category id. A map rather than a field
     * per list, because the set of categories is reference data that changes between releases - a
     * category this build doesn't have simply isn't applied.
     */
    val checklistSorts: Map<String, String> = emptyMap(),
    /**
     * The order of the Home progress cards, as route ids, and which of them are hidden. Both are
     * null in a file written before the feature existed, which reads as "leave Home alone"; present
     * (empty list included) they are applied verbatim. Unknown route ids are ignored on restore.
     */
    val homeOrder: List<String>? = null,
    val homeHidden: List<String>? = null,
    /**
     * Which lists hide what has been found, keyed by list id. A map for the same reason as
     * [checklistSorts]; a file from before the option existed has none, which leaves every list as
     * it is.
     */
    val hideFound: Map<String, Boolean> = emptyMap()
)

/**
 * A starred item, as the pair that identifies it. Nothing about the item itself is carried: a
 * restore looks it back up in whichever list owns it, so a favorite always shows current text, and
 * one naming an item this build doesn't have is simply not applied.
 */
@JsonClass(generateAdapter = true)
data class BackupFavorite(
    val categoryId: String,
    val itemId: String,
    /** When it was starred. Orders favorites within a list. */
    val createdAt: Long = 0
)

@JsonClass(generateAdapter = true)
data class BackupChecklistEntry(
    val categoryId: String,
    val itemId: String,
    val isChecked: Boolean,
    val updatedAt: Long = 0
)

@JsonClass(generateAdapter = true)
data class BackupMonsterCapture(
    val monsterId: String,
    val count: Int,
    val updatedAt: Long = 0
)

@JsonClass(generateAdapter = true)
data class BackupSphereGridEdit(
    val nodeId: String,
    val content: String,
    val seq: Long = 0
)

@JsonClass(generateAdapter = true)
data class BackupSphereGridActivation(
    val character: String,
    val nodeId: String,
    val seq: Long = 0
)

/**
 * A saved route. The database row's `id` is deliberately not carried: a restore inserts routes as
 * new rows, so merging a file into a library that already has rows can never collide on a key.
 *
 * [updatedAt] defaults to 0 so a file written before routes tracked an edit time still decodes; the
 * restore reads that 0 as "same as createdAt".
 */
@JsonClass(generateAdapter = true)
data class BackupSphereGridRoute(
    val name: String,
    val gridType: String,
    val createdAt: Long,
    val updatedAt: Long = 0,
    val payload: String
)

/**
 * A saved point-to-point route. Like [BackupSphereGridRoute], the row id is left out so a restore
 * inserts fresh rows. The path is carried as lists rather than the database's comma-joined strings,
 * so the file reads plainly.
 */
@JsonClass(generateAdapter = true)
data class BackupPointRoute(
    val name: String,
    val gridType: String,
    val character: String,
    val mode: String,
    /** The path in walking order, start first. */
    val nodeIds: List<String>,
    /** The locks on it that were unopened when it was planned. */
    val lockIds: List<String> = emptyList(),
    /** Movement cost when it was planned, in quarter Sphere Levels. */
    val moveQuarters: Int = 0,
    val createdAt: Long,
    val updatedAt: Long = 0
)

/** Row counts for a summary message. */
data class BackupCounts(
    val checkedItems: Int,
    val favorites: Int,
    val capturedFiends: Int,
    val gridEdits: Int,
    val gridActivations: Int,
    val savedRoutes: Int,
    val pointRoutes: Int = 0,
    /**
     * False when a restore put the progress back but couldn't write the backup's settings, which
     * then stay as they were. Always true for a backup being written.
     */
    val settingsRestored: Boolean = true
) {
    val isEmpty: Boolean
        get() = checkedItems == 0 && favorites == 0 && capturedFiends == 0 && gridEdits == 0 &&
            gridActivations == 0 && savedRoutes == 0 && pointRoutes == 0
}

/**
 * Reads and writes [BackupFile] as indented JSON. Indented on purpose: a backup is a file the
 * player keeps, and being able to open it in any text editor is worth the extra bytes.
 *
 * This is plain Kotlin with no Android dependency, so the format is unit-testable without a device.
 */
object BackupCodec {

    private val adapter = Moshi.Builder().build()
        .adapter(BackupFile::class.java)
        .indent("  ")

    fun encode(backup: BackupFile): String = adapter.toJson(backup)

    /**
     * Strict about the envelope, same rule the build-code codec follows: a file that isn't ours, or
     * is from a format version this app doesn't know, is refused outright rather than partly applied.
     * The failure message is written to be shown to the player as-is.
     */
    fun decode(text: String): Result<BackupFile> {
        // Checked on the raw text, not on the decoded file: [BackupFile.format] defaults to
        // [BACKUP_FORMAT] so a backup being written always carries it, which would let any JSON
        // without the field - another app's file, or a Sphere Grid plan - decode as an empty backup
        // and wipe everything on restore.
        if (!isBackup(text)) {
            // Plans and backups share an extension, so picking the wrong one is an easy slip.
            val reason = if (SphereGridBuildCodec.decode(text).isSuccess) {
                "That file is a Sphere Grid plan, not a backup. Open it with Safekeeping, or use " +
                    "Import code in the Sphere Grid Planner."
            } else {
                "That file isn't a Safekeeping backup."
            }
            return Result.failure(IllegalArgumentException(reason))
        }
        val backup = runCatching { adapter.fromJson(text.trim()) }.getOrNull()
            ?: return Result.failure(IllegalArgumentException("That backup is damaged and can't be read."))
        if (backup.version !in SUPPORTED_BACKUP_VERSIONS) {
            return Result.failure(
                IllegalArgumentException(
                    "That backup was made by a newer version of the app and can't be read."
                )
            )
        }
        return Result.success(backup)
    }

    /**
     * Whether [text] is a backup at all, judged by its [BACKUP_FORMAT] header alone, for telling a
     * backup apart from a plan when a `.sffx` file is opened. A backup that can't be restored still
     * counts, so the restore can say why.
     */
    fun isBackup(text: String): Boolean =
        runCatching { headerAdapter.fromJson(text.trim())?.format == BACKUP_FORMAT }.getOrDefault(false)

    private val headerAdapter = Moshi.Builder().build().adapter(BackupHeader::class.java)
}

/** Just the part of a [BackupFile] that says what it is. */
@JsonClass(generateAdapter = true)
internal data class BackupHeader(val format: String? = null)

/**
 * A backup file opened with the app from outside it, waiting in Settings for the player to confirm
 * the restore. Held as text, already read: the app's access to the file may not outlast the visit.
 */
data class IncomingBackup(val fileName: String?, val text: String)

/**
 * The suggested filename for a backup: app name, then the date, then the time - e.g.
 * `safekeeping-for-ffx-backup-2026-07-24-1432.sffx`. The date is what the player will scan the
 * folder by; the time is there so two backups on one day don't collide or need a "(1)" suffix.
 *
 * Local time on purpose, since the name is read by a person, not parsed.
 */
fun backupFileName(now: Date = Date()): String {
    val stamp = SimpleDateFormat("yyyy-MM-dd-HHmm", Locale.US).format(now)
    return "safekeeping-for-ffx-backup-$stamp.$SFFX_EXTENSION"
}

/** The `createdAt` stamp inside the file: ISO-8601 UTC, so it sorts and parses anywhere. */
fun backupTimestamp(now: Date = Date()): String =
    SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        .apply { timeZone = TimeZone.getTimeZone("UTC") }
        .format(now)
