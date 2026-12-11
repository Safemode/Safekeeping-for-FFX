package com.safemode.safekeepingforffx.data.repository

import androidx.room.withTransaction
import com.safemode.safekeepingforffx.data.backup.BackupChecklistEntry
import com.safemode.safekeepingforffx.data.backup.BackupCodec
import com.safemode.safekeepingforffx.data.backup.BackupCounts
import com.safemode.safekeepingforffx.data.backup.BackupFavorite
import com.safemode.safekeepingforffx.data.backup.BackupFile
import com.safemode.safekeepingforffx.data.backup.BackupMonsterCapture
import com.safemode.safekeepingforffx.data.backup.BackupSettings
import com.safemode.safekeepingforffx.data.backup.BackupSphereGridActivation
import com.safemode.safekeepingforffx.data.backup.BackupSphereGridEdit
import com.safemode.safekeepingforffx.data.backup.BackupPointRoute
import com.safemode.safekeepingforffx.data.backup.BackupSphereGridRoute
import com.safemode.safekeepingforffx.data.backup.backupTimestamp
import com.safemode.safekeepingforffx.data.local.ChecklistProgressDao
import com.safemode.safekeepingforffx.data.local.ChecklistProgressEntity
import com.safemode.safekeepingforffx.data.local.FavoriteDao
import com.safemode.safekeepingforffx.data.local.FavoriteEntity
import com.safemode.safekeepingforffx.data.local.FfxDatabase
import com.safemode.safekeepingforffx.data.local.MonsterCaptureDao
import com.safemode.safekeepingforffx.data.local.MonsterCaptureEntity
import com.safemode.safekeepingforffx.data.local.SphereGridActivationDao
import com.safemode.safekeepingforffx.data.local.SphereGridActivationEntity
import com.safemode.safekeepingforffx.data.local.SphereGridNodeDao
import com.safemode.safekeepingforffx.data.local.SphereGridNodeEntity
import com.safemode.safekeepingforffx.data.local.PointRouteDao
import com.safemode.safekeepingforffx.data.local.PointRouteEntity
import com.safemode.safekeepingforffx.data.local.SphereGridRouteDao
import com.safemode.safekeepingforffx.data.local.SphereGridRouteEntity
import com.safemode.safekeepingforffx.data.reference.GridCharacter
import com.safemode.safekeepingforffx.data.reference.GridType
import com.safemode.safekeepingforffx.data.reference.MAX_CAPTURES
import com.safemode.safekeepingforffx.data.reference.NodeContent
import kotlin.coroutines.cancellation.CancellationException

/**
 * Writes and reads the whole-app backup file, and wipes the player's progress for "Reset all
 * progress" - the other operation that has to touch every store at once.
 *
 * Everything the player produced lives in one of two places - the Room database (checklists, capture
 * counts, the Sphere Grid Planner) and the DataStore settings - so this is the one class that spans
 * both. It deliberately reads the DAOs directly rather than going through the feature repositories:
 * a backup wants the stored rows verbatim, including the `seq` ordering a saved route replays in,
 * not the joined-with-reference-data view those repositories expose.
 *
 * Nothing here touches files or content URIs. It speaks JSON strings in and out, which keeps it
 * testable and leaves the actual picking and writing to the UI layer.
 */
class BackupRepository(
    private val database: FfxDatabase,
    private val checklistDao: ChecklistProgressDao,
    private val monsterCaptureDao: MonsterCaptureDao,
    private val nodeDao: SphereGridNodeDao,
    private val activationDao: SphereGridActivationDao,
    private val routeDao: SphereGridRouteDao,
    private val pointRouteDao: PointRouteDao,
    private val favoriteDao: FavoriteDao,
    private val settingsRepository: SettingsRepository,
    private val appVersion: String,
    private val appVersionCode: Int
) {

    /**
     * "Reset all progress": every checklist tick, star, capture count, grid edit and path, cleared in
     * one transaction so a failure partway can't leave some lists reset and others not. Saved routes
     * (both libraries) and settings are kept - they are a library and preferences, not progress. The live grid no
     * longer descends from a saved route afterwards, so the loaded-route link is cleared too, or a
     * later save would offer to overwrite that route with the emptied grid.
     */
    suspend fun clearAllProgress() {
        database.withTransaction {
            checklistDao.clearAll()
            favoriteDao.clearAll()
            monsterCaptureDao.clearAll()
            nodeDao.clearAll()
            activationDao.clearAll()
        }
        settingsRepository.setActiveSphereGridRouteId(null)
    }

    /** The player's whole state as a JSON document, ready to write to a file. */
    suspend fun exportJson(): String = BackupCodec.encode(snapshot())

    /** The player's whole state as a [BackupFile]. Split out from [exportJson] so it can be tested. */
    suspend fun snapshot(): BackupFile {
        val settings = settingsRepository.snapshot()
        return BackupFile(
            appVersion = appVersion,
            appVersionCode = appVersionCode,
            createdAt = backupTimestamp(),
            settings = BackupSettings(
                gameVersion = settings.gameVersion,
                theme = settings.theme,
                showHelp = settings.showHelp,
                sphereGridTapActivates = settings.sphereGridTapActivates,
                sphereGridFullNodeEditor = settings.sphereGridFullNodeEditor,
                checklistSorts = settings.checklistSorts,
                homeOrder = settings.homeOrder,
                homeHidden = settings.homeHidden,
                hideFound = settings.hideFound
            ),
            checklists = checklistDao.snapshot().map {
                BackupChecklistEntry(it.categoryId, it.itemId, it.isChecked, it.updatedAt)
            },
            favorites = favoriteDao.snapshot().map {
                BackupFavorite(it.categoryId, it.itemId, it.createdAt)
            },
            monsterCaptures = monsterCaptureDao.getAll().map {
                BackupMonsterCapture(it.monsterId, it.count, it.updatedAt)
            },
            sphereGridEdits = nodeDao.snapshot().map {
                BackupSphereGridEdit(it.nodeId, it.content, it.seq)
            },
            sphereGridActivations = activationDao.snapshot().map {
                BackupSphereGridActivation(it.character, it.nodeId, it.seq)
            },
            sphereGridRoutes = routeDao.snapshot().map {
                BackupSphereGridRoute(it.name, it.gridType, it.createdAt, it.updatedAt, it.payload)
            },
            pointRoutes = pointRouteDao.snapshot().map {
                BackupPointRoute(
                    name = it.name,
                    gridType = it.gridType,
                    character = it.character,
                    mode = it.mode,
                    nodeIds = SphereGridRepository.decodeNodeIds(it.nodeIds),
                    lockIds = SphereGridRepository.decodeNodeIds(it.lockIds),
                    moveQuarters = it.moveQuarters,
                    createdAt = it.createdAt,
                    updatedAt = it.updatedAt
                )
            }
        )
    }

    /**
     * Replaces everything with the contents of [json]. This is a restore, not a merge: every
     * checklist tick, capture count, grid edit, path and saved route (of either kind) currently in the
     * app is dropped
     * first, so what the player ends up with is exactly what the file holds.
     *
     * The database half runs in a single transaction, so a file that fails partway through leaves
     * the existing progress untouched rather than half-overwritten. Settings live in DataStore and
     * can't join that transaction, so they are applied only after the rows land - the ordering that
     * matters, since a failed restore should not have moved the player's game version either.
     *
     * Returns what was restored, for the confirmation message.
     */
    suspend fun restoreJson(json: String): Result<BackupCounts> {
        val backup = BackupCodec.decode(json).getOrElse { return Result.failure(it) }
        return restore(backup)
    }

    /** See [restoreJson]. Split out so a decoded backup can be applied (and tested) directly. */
    suspend fun restore(backup: BackupFile): Result<BackupCounts> {
        // Rows the app could never have written itself are dropped rather than stored: a count the
        // game can't reach, or a character name this build doesn't know, would otherwise sit in the
        // database as data no screen can show or correct.
        val checklists = backup.checklists
            .filter { it.categoryId.isNotBlank() && it.itemId.isNotBlank() }
            .map { ChecklistProgressEntity(it.categoryId, it.itemId, it.isChecked, it.updatedAt) }
        val favorites = backup.favorites
            .filter { it.categoryId.isNotBlank() && it.itemId.isNotBlank() }
            // Two stars on the same item would collide on the primary key and fail the whole
            // restore, so a file that somehow carries both keeps the first.
            .distinctBy { it.categoryId to it.itemId }
            .map { FavoriteEntity(it.categoryId, it.itemId, it.createdAt) }
        val captures = backup.monsterCaptures
            .filter { it.monsterId.isNotBlank() && it.count > 0 }
            .map {
                MonsterCaptureEntity(it.monsterId, it.count.coerceIn(1, MAX_CAPTURES), it.updatedAt)
            }
        val edits = backup.sphereGridEdits
            // A lock is never written by an edit (see SphereGridBuildCodec), so one in a file is
            // dropped rather than restored as a gate the planner doesn't know is there.
            .filter { it.nodeId.isNotBlank() && NodeContent.decode(it.content) !is NodeContent.Lock }
            .map { SphereGridNodeEntity(it.nodeId, it.content, it.seq) }
        val knownCharacters = GridCharacter.entries.mapTo(HashSet()) { it.name }
        val activations = backup.sphereGridActivations
            .filter { it.nodeId.isNotBlank() && it.character in knownCharacters }
            .map { SphereGridActivationEntity(it.character, it.nodeId, it.seq) }
        val routes = backup.sphereGridRoutes
            .filter { it.payload.isNotBlank() }
            .map {
                // A file from before routes tracked an edit time carries updatedAt = 0; show those
                // as last updated when they were saved.
                val updatedAt = if (it.updatedAt > 0) it.updatedAt else it.createdAt
                SphereGridRouteEntity(0, it.name, it.gridType, it.createdAt, updatedAt, it.payload)
            }

        // A point-to-point route needs a grid and character this build knows and at least one node to
        // stand on; the loader would hide anything else, so it isn't stored. Commas would split a
        // node id when the path is joined for the database, so an id carrying one is refused too.
        val knownGrids = GridType.entries.mapTo(HashSet()) { it.name }
        val pointRoutes = backup.pointRoutes
            .filter { route ->
                route.gridType in knownGrids && route.character in knownCharacters &&
                    route.nodeIds.isNotEmpty() &&
                    (route.nodeIds + route.lockIds).none { it.isBlank() || ',' in it }
            }
            .map {
                PointRouteEntity(
                    name = it.name,
                    gridType = it.gridType,
                    character = it.character,
                    mode = it.mode,
                    nodeIds = SphereGridRepository.encodeNodeIds(it.nodeIds),
                    lockIds = SphereGridRepository.encodeNodeIds(it.lockIds),
                    moveQuarters = it.moveQuarters.coerceAtLeast(0),
                    createdAt = it.createdAt,
                    updatedAt = if (it.updatedAt > 0) it.updatedAt else it.createdAt
                )
            }

        runCatching {
            database.withTransaction {
                checklistDao.clearAll()
                favoriteDao.clearAll()
                monsterCaptureDao.clearAll()
                nodeDao.clearAll()
                activationDao.clearAll()
                routeDao.clearAll()
                pointRouteDao.clearAll()

                if (checklists.isNotEmpty()) checklistDao.upsertAll(checklists)
                if (favorites.isNotEmpty()) favoriteDao.upsertAll(favorites)
                if (captures.isNotEmpty()) monsterCaptureDao.upsertAll(captures)
                if (edits.isNotEmpty()) nodeDao.upsertAll(edits)
                if (activations.isNotEmpty()) activationDao.upsertAll(activations)
                if (routes.isNotEmpty()) routeDao.insertAll(routes)
                if (pointRoutes.isNotEmpty()) pointRouteDao.insertAll(pointRoutes)
            }
        }.onFailure { return Result.failure(it) }

        // The settings are a separate DataStore write, which can't join the Room transaction above,
        // so the progress is already committed by now. If this write fails it's reported alongside
        // the restored progress rather than thrown: an exception escaping here would crash the app
        // and hide that the progress did go in. A failed DataStore edit writes nothing, so the
        // current settings stay as they were.
        val settingsRestored = backup.settings?.let { stored ->
            runCatching {
                settingsRepository.restore(
                    SettingsRepository.Snapshot(
                        gameVersion = stored.gameVersion,
                        theme = stored.theme,
                        showHelp = stored.showHelp,
                        sphereGridTapActivates = stored.sphereGridTapActivates,
                        sphereGridFullNodeEditor = stored.sphereGridFullNodeEditor,
                        checklistSorts = stored.checklistSorts,
                        homeOrder = stored.homeOrder,
                        homeHidden = stored.homeHidden,
                        hideFound = stored.hideFound
                    )
                )
            }.onFailure { if (it is CancellationException) throw it }.isSuccess
        } ?: true

        return Result.success(
            BackupCounts(
                checkedItems = checklists.count { it.isChecked },
                favorites = favorites.size,
                capturedFiends = captures.size,
                gridEdits = edits.size,
                gridActivations = activations.size,
                savedRoutes = routes.size,
                pointRoutes = pointRoutes.size,
                settingsRestored = settingsRestored
            )
        )
    }
}
