package com.safemode.safekeepingforffx.data.repository

import android.content.res.AssetManager
import androidx.room.withTransaction
import com.safemode.safekeepingforffx.data.local.FfxDatabase
import com.safemode.safekeepingforffx.data.local.PointRouteDao
import com.safemode.safekeepingforffx.data.local.PointRouteEntity
import com.safemode.safekeepingforffx.data.local.SphereGridActivationDao
import com.safemode.safekeepingforffx.data.local.SphereGridActivationEntity
import com.safemode.safekeepingforffx.data.local.SphereGridNodeDao
import com.safemode.safekeepingforffx.data.local.SphereGridNodeEntity
import com.safemode.safekeepingforffx.data.local.SphereGridRouteDao
import com.safemode.safekeepingforffx.data.local.SphereGridRouteEntity
import com.safemode.safekeepingforffx.data.reference.BASE_STATS_ASSET
import com.safemode.safekeepingforffx.data.reference.BaseStats
import com.safemode.safekeepingforffx.data.reference.BaseStatsCsvParser
import com.safemode.safekeepingforffx.data.reference.BuildScope
import com.safemode.safekeepingforffx.data.reference.GridCharacter
import com.safemode.safekeepingforffx.data.reference.GridData
import com.safemode.safekeepingforffx.data.reference.GridPath
import com.safemode.safekeepingforffx.data.reference.GridType
import com.safemode.safekeepingforffx.data.reference.LockOnPath
import com.safemode.safekeepingforffx.data.reference.NodeContent
import com.safemode.safekeepingforffx.data.reference.PathMode
import com.safemode.safekeepingforffx.data.reference.RouteEvent
import com.safemode.safekeepingforffx.data.reference.SphereGridBuild
import com.safemode.safekeepingforffx.data.reference.SphereGridBuildCodec
import com.safemode.safekeepingforffx.data.reference.SphereGridParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap

/**
 * The grid's shape and vanilla content are reference data parsed from bundled assets; the player's
 * per-grid content edits and per-character activations live in the database. Reference and progress
 * never mix, and each grid is parsed once and reused.
 */
class SphereGridRepository(
    private val assets: AssetManager,
    private val database: FfxDatabase,
    private val nodeDao: SphereGridNodeDao,
    private val activationDao: SphereGridActivationDao,
    private val routeDao: SphereGridRouteDao,
    private val pointRouteDao: PointRouteDao,
    private val settingsRepository: SettingsRepository
) {
    private val cache = ConcurrentHashMap<GridType, GridData>()

    @Volatile
    private var baseStatsCache: Map<GridCharacter, BaseStats>? = null

    /**
     * Serializes the read-then-write of a new [seq]. Each node tap launches its own coroutine, so two
     * quick taps can both read the same max before either writes and land on the same seq - which
     * sorts arbitrarily and scrambles a saved route's order. Holding this across compute-and-write
     * keeps every activation and edit on a strictly increasing timeline.
     */
    private val seqMutex = Mutex()

    /**
     * The next value on the shared edit/activation timeline: one past the highest [seq] in either
     * table, so a new edit or activation always sorts after everything already done. Call only while
     * holding [seqMutex], and write the row before releasing it.
     */
    private suspend fun nextSeq(): Long =
        maxOf(nodeDao.maxSeq() ?: 0L, activationDao.maxSeq() ?: 0L) + 1

    /** Parses the requested grid off the main thread and reuses it. Grids with no asset are empty. */
    suspend fun grid(type: GridType): GridData {
        val asset = type.asset ?: return GridData.EMPTY
        cache[type]?.let { return it }
        return withContext(Dispatchers.IO) {
            cache.getOrPut(type) { SphereGridParser.parse(readAsset(asset), type.idPrefix) }
        }
    }

    /**
     * Every character's starting stats, parsed off the main thread once and reused. Reference data
     * like the grid itself - the player never edits it, so there is nothing to observe.
     */
    suspend fun baseStats(): Map<GridCharacter, BaseStats> =
        baseStatsCache ?: withContext(Dispatchers.IO) {
            BaseStatsCsvParser.parse(readAsset(BASE_STATS_ASSET)).also { baseStatsCache = it }
        }

    // --- Node content edits (shared across characters, keyed by grid-namespaced node id) ---

    /**
     * Every node edit, keyed by node id. A lock written as an edit by an older build's import is left
     * out: edits never place locks, so the node reads as it does without that edit.
     */
    fun observeOverrides(): Flow<Map<String, NodeContent>> =
        nodeDao.observeAll().map { rows ->
            rows.mapNotNull { row ->
                NodeContent.decode(row.content)?.takeIf { it !is NodeContent.Lock }?.let { row.nodeId to it }
            }.toMap()
        }

    suspend fun setContent(nodeId: String, content: NodeContent?, original: NodeContent) {
        if (content == null || content == original) {
            nodeDao.delete(nodeId)
            // Reverting a lock re-gates the node for everyone. A gate can't be activated, so drop any
            // path that took it while it was open - otherwise it stays drawn as an activated node and
            // keeps its connected route highlighted.
            if (original is NodeContent.Lock) activationDao.deleteNode(nodeId)
        } else {
            seqMutex.withLock {
                nodeDao.upsert(
                    SphereGridNodeEntity(nodeId = nodeId, content = content.encode(), seq = nextSeq())
                )
            }
        }
    }

    /**
     * Reverts every edited node on every grid back to vanilla. Paths are left alone, except where
     * they ran through a lock: reverting re-gates every opened lock, and a gate can't be activated -
     * the same rule [setContent] applies when one lock is reverted on its own.
     */
    suspend fun clearOverrides() {
        val locks = GridType.entries.flatMap { lockIds(it) }
        database.withTransaction {
            nodeDao.clearAll()
            if (locks.isNotEmpty()) activationDao.deleteNodes(locks)
        }
    }

    /** Every node on [gridType] that is a lock in the vanilla grid, opened or not. */
    private suspend fun lockIds(gridType: GridType): List<String> =
        grid(gridType).nodes.filter { it.original is NodeContent.Lock }.map { it.id }

    // --- Per-character activation (each character's path) ---

    /**
     * The character's path across both grids, most recently activated node first. The order carries
     * the "where did they leave off" answer the planner opens on; callers that only need membership
     * turn it into a set.
     */
    fun observeActivations(character: GridCharacter): Flow<List<String>> =
        activationDao.observeForCharacter(character.name)

    /** The characters that currently have any path on [gridType], for the save dialog's scope default. */
    fun observeCharactersOnGrid(gridType: GridType): Flow<Set<GridCharacter>> =
        activationDao.observeCharactersOnGrid(gridType.idPrefix).map { names ->
            names.mapNotNullTo(mutableSetOf()) { name ->
                GridCharacter.entries.firstOrNull { it.name == name }
            }
        }

    suspend fun setActivation(character: GridCharacter, nodeId: String, activated: Boolean) {
        if (activated) {
            seqMutex.withLock {
                activationDao.upsert(
                    SphereGridActivationEntity(character.name, nodeId, seq = nextSeq())
                )
            }
        } else {
            activationDao.delete(character.name, nodeId)
        }
    }

    /**
     * Clears the character's path on [gridType]'s grid, or on both grids when it is null. Edits and
     * other characters' paths are left alone.
     */
    suspend fun clearCharacterActivations(character: GridCharacter, gridType: GridType?) {
        if (gridType == null) {
            activationDao.clearCharacter(character.name)
        } else {
            activationDao.clearCharacterOnGrid(character.name, gridType.idPrefix)
        }
    }

    /** Whether any character has a path on either grid, for enabling the "Clear all paths" action. */
    fun observeAnyPath(): Flow<Boolean> = activationDao.observeAnyPath()

    /** Clears every character's path on both grids. Edits and saved routes are left alone. */
    suspend fun clearAllActivations() = activationDao.clearAll()

    /**
     * Activates every node on [gridType] that holds a stat or an ability for [character], so the
     * planner can show what their totals look like with the whole grid taken. Locks and blank nodes
     * are skipped - neither gives anything, and a lock is a gate rather than a gain.
     *
     * Content is read the same way the canvas reads it: a player edit if there is one, else the
     * node's vanilla content, so a node edited into a stat counts and one blanked out does not.
     * Written as a single upsert rather than a tap at a time, since this is several hundred rows.
     * Returns how many nodes were activated, for the confirmation message.
     */
    suspend fun activateContentNodes(character: GridCharacter, gridType: GridType): Int {
        val grid = grid(gridType)
        val overrides = nodeDao.snapshot().mapNotNull { row ->
            NodeContent.decode(row.content)?.let { row.nodeId to it }
        }.toMap()

        val targets = grid.nodes.filter { node ->
            when (overrides[node.id] ?: node.original) {
                is NodeContent.Attribute, is NodeContent.Ability -> true
                else -> false
            }
        }.map { it.id }
        if (targets.isEmpty()) return 0

        seqMutex.withLock {
            var seq = nextSeq()
            activationDao.upsertAll(
                targets.map { SphereGridActivationEntity(character.name, it, seq++) }
            )
        }
        return targets.size
    }

    // --- Sharing: export/import a build as a copy/paste code ---

    /**
     * Builds a shareable code for the player's current work, carrying only the pieces [scope] asks
     * for: the shared content edits, and either the current [character]'s path or everyone's. The
     * grid shape itself is never exported - the recipient reconstructs it from the same bundled asset.
     */
    suspend fun exportBuild(scope: BuildScope, character: GridCharacter, gridType: GridType): SharedBuild? =
        currentBuild(scope, character, gridType)
            // An empty build has no code anyone could import, so there is nothing to hand out.
            .takeIf { it.events.isNotEmpty() }
            ?.let(::SharedBuild)

    /**
     * A build ready to hand to someone: [code] is the short form for pasting into a message, [json]
     * the full form written to a shared file, which stays readable if someone opens it.
     */
    data class SharedBuild(val name: String?, val code: String, val json: String) {
        constructor(build: SphereGridBuild) : this(
            name = build.name,
            code = SphereGridBuildCodec.encodeForSharing(build),
            json = SphereGridBuildCodec.encode(build)
        )
    }

    /**
     * Snapshots the player's current work as a [SphereGridBuild], carrying only the pieces [scope]
     * asks for. The route is the path in activation order (each character's activations come off the
     * `ORDER BY seq` snapshot), with each node's edit placed right before that node is first taken -
     * so an unlocked-then-filled node reads as "set to X, then activate X".
     *
     * The interleaving is derived from node identity, not from comparing edit seqs against activation
     * seqs. The two tables keep independent seq ranges, so comparing across them can't be trusted (and
     * once produced routes where every edit clustered ahead of the whole path); anchoring each edit to
     * its node's activation avoids that entirely.
     */
    private suspend fun currentBuild(
        scope: BuildScope,
        character: GridCharacter,
        gridType: GridType
    ): SphereGridBuild {
        // Edits and activations are keyed by grid-namespaced node id but not otherwise scoped to a
        // grid, so a character carries a path on each grid at once. Keep only nodes that belong to
        // this grid, or an Expert route would sweep in the same character's Standard path (and vice
        // versa) and replay it as phantom "blank" nodes.
        val gridNodeIds = grid(gridType).nodes.mapTo(HashSet()) { it.id }

        // Edits are grid-wide, so a node has at most one; keep them in seq order for a stable lead.
        val editByNode = LinkedHashMap<String, RouteEvent.Edit>()
        if (scope.includesEdits) {
            nodeDao.snapshot().forEach { row ->
                if (row.nodeId in gridNodeIds) {
                    NodeContent.decode(row.content)?.let { editByNode[row.nodeId] = RouteEvent.Edit(row.nodeId, it) }
                }
            }
        }

        val activationRows = when {
            !scope.includesAnyPath -> emptyList()
            scope.includesAllPaths -> activationDao.snapshot()
            else -> activationDao.snapshot().filter { it.character == character.name }
        }.filter { it.nodeId in gridNodeIds }
        val activatedNodeIds = activationRows.mapTo(HashSet()) { it.nodeId }

        val events = ArrayList<RouteEvent>()
        val emitted = HashSet<String>()
        // Edits on nodes nobody takes in this scope lead the route as grid setup.
        editByNode.values.forEach { edit ->
            if (edit.nodeId !in activatedNodeIds) {
                events.add(edit)
                emitted.add(edit.nodeId)
            }
        }
        // Then the path, each activation preceded by its node's edit the first time the node is taken.
        activationRows.forEach { row ->
            val activationCharacter = GridCharacter.entries.firstOrNull { it.name == row.character }
                ?: return@forEach
            editByNode[row.nodeId]?.let { edit ->
                if (emitted.add(edit.nodeId)) events.add(edit)
            }
            events.add(RouteEvent.Activate(activationCharacter, row.nodeId))
        }
        return SphereGridBuild(gridType, events)
    }

    /**
     * Replaces the player's live progress with [build]: edits are replaced when it carries any edit,
     * and a character's path is replaced when it carries any activation for them. This is what "make
     * this route my live progress" does. Node ids not on [gridType]'s grid are dropped, and the whole
     * apply runs in one transaction so a partial state can never be observed.
     *
     * Only [gridType]'s grid is replaced. Edits and paths share their tables across both grids, so
     * the clears are narrowed by the grid's id prefix - otherwise applying a Standard route would
     * also wipe every Expert edit and the character's Expert path.
     */
    suspend fun applyBuild(build: SphereGridBuild, gridType: GridType): Result<ImportSummary> {
        val validIds = grid(gridType).nodes.mapTo(HashSet()) { it.id }
        val events = build.events.filter { it.nodeId in validIds }

        if (events.isEmpty()) {
            return Result.failure(IllegalArgumentException("This plan has nothing on this grid to apply."))
        }

        val hasEdits = events.any { it is RouteEvent.Edit }
        val characters = events.filterIsInstance<RouteEvent.Activate>().mapTo(HashSet()) { it.character }

        seqMutex.withLock {
            database.withTransaction {
                if (hasEdits) {
                    nodeDao.clearGrid(gridType.idPrefix)
                    // Clearing the grid's edits re-gates every lock the build doesn't open again, so
                    // paths it leaves in place (other characters') can't keep running through them.
                    // Done before the events are written, so the build's own path is kept as it is.
                    val opened = events.filterIsInstance<RouteEvent.Edit>().mapTo(HashSet()) { it.nodeId }
                    val closed = lockIds(gridType).filterNot { it in opened }
                    if (closed.isNotEmpty()) activationDao.deleteNodes(closed)
                }
                characters.forEach { activationDao.clearCharacterOnGrid(it.name, gridType.idPrefix) }
                // One increasing counter across the whole apply keeps the replayed timeline in order.
                // It continues from the rows the apply leaves in place (the other grid, untouched
                // characters) so the applied events sort after them, like any new work would.
                var seq = nextSeq() - 1
                events.forEach { event ->
                    seq += 1
                    when (event) {
                        is RouteEvent.Edit ->
                            nodeDao.upsert(SphereGridNodeEntity(event.nodeId, event.content.encode(), seq))
                        is RouteEvent.Activate ->
                            activationDao.upsert(
                                SphereGridActivationEntity(event.character.name, event.nodeId, seq)
                            )
                    }
                }
            }
        }

        val pathCounts = events.filterIsInstance<RouteEvent.Activate>()
            .groupingBy { it.character }.eachCount()
        return Result.success(
            ImportSummary(
                editCount = events.count { it is RouteEvent.Edit }.takeIf { hasEdits },
                pathCounts = pathCounts.takeIf { it.isNotEmpty() }
            )
        )
    }

    // --- Saved routes library: name, keep, share and replay ordered routes ---

    /** The saved routes library, newest first, decoded to lightweight summaries for the list UI. */
    fun observeRoutes(): Flow<List<SavedRoute>> =
        routeDao.observeAll().map { rows -> rows.mapNotNull { it.toSummary() } }

    /**
     * The route the live grid was loaded from or last saved to, or null. Persisted, so it survives an
     * app restart; the caller resolves it against [observeRoutes] and ignores an id no longer present.
     */
    fun observeActiveRouteId(): Flow<Long?> = settingsRepository.activeSphereGridRouteId

    /** Points the loaded-route link at [id], or clears it with null. */
    suspend fun setActiveRouteId(id: Long?) = settingsRepository.setActiveSphereGridRouteId(id)

    /**
     * Saves the player's current work (per [scope]) as a named route and makes it the loaded route,
     * so a following save offers to update this same one. Returns the new row id, or null when
     * [scope] picks out nothing on this grid: an empty route can't be decoded, so it would sit in the
     * library unseen rather than as a route the player could open or delete.
     */
    suspend fun saveCurrentAsRoute(
        name: String,
        scope: BuildScope,
        character: GridCharacter,
        gridType: GridType
    ): Long? {
        val build = currentBuild(scope, character, gridType).copy(name = name)
        if (build.events.isEmpty()) return null
        val now = System.currentTimeMillis()
        val id = routeDao.insert(
            SphereGridRouteEntity(
                name = name,
                gridType = gridType.name,
                createdAt = now,
                updatedAt = now,
                payload = SphereGridBuildCodec.encode(build)
            )
        )
        settingsRepository.setActiveSphereGridRouteId(id)
        return id
    }

    /**
     * Overwrites route [id] with the player's current work (per [scope]), keeping the route's name and
     * original save time but bumping its updated time, and keeps it the loaded route. No-op if the
     * route is gone. This is "Update <name>" - writing edits back to the route they were loaded from.
     *
     * Returns false, leaving the route untouched, when [scope] picks out nothing on this grid. Writing
     * that empty build would make the route unreadable, so it would drop out of the library.
     */
    suspend fun updateRoute(
        id: Long,
        scope: BuildScope,
        character: GridCharacter,
        gridType: GridType
    ): Boolean {
        val existing = routeDao.get(id) ?: return false
        val build = currentBuild(scope, character, gridType).copy(name = existing.name)
        if (build.events.isEmpty()) return false
        routeDao.updateContent(
            id = id,
            gridType = gridType.name,
            payload = SphereGridBuildCodec.encode(build),
            updatedAt = System.currentTimeMillis()
        )
        settingsRepository.setActiveSphereGridRouteId(id)
        return true
    }

    /**
     * Saves a pasted code into the library, using its own name unless [name] overrides it, and returns
     * the new route's id so it can be opened straight away. This is the only way a pasted code comes
     * in: it lands in the library, never directly over the player's progress.
     */
    suspend fun saveImportedRoute(name: String, code: String): Result<Long> {
        val build = SphereGridBuildCodec.decode(code).getOrElse { return Result.failure(it) }
        val label = name.ifBlank { build.name ?: "Imported plan" }
        val now = System.currentTimeMillis()
        val id = routeDao.insert(
            SphereGridRouteEntity(
                name = label,
                gridType = build.gridType.name,
                createdAt = now,
                updatedAt = now,
                // Stored as JSON whichever form it came in, like every other saved plan.
                payload = SphereGridBuildCodec.encode(build)
            )
        )
        return Result.success(id)
    }

    suspend fun renameRoute(id: Long, name: String) =
        routeDao.rename(id, name, System.currentTimeMillis())

    suspend fun deleteRoute(id: Long) {
        routeDao.delete(id)
        // Nothing to load back from, so drop the link if it pointed here.
        if (settingsRepository.activeSphereGridRouteId.first() == id) {
            settingsRepository.setActiveSphereGridRouteId(null)
        }
    }

    suspend fun clearRoutes() {
        routeDao.clearAll()
        settingsRepository.setActiveSphereGridRouteId(null)
    }

    /** The plan ready to share, under the name it has in the library, for the library's Share action. */
    suspend fun routeShare(id: Long): SharedBuild? {
        val entity = routeDao.get(id) ?: return null
        val build = SphereGridBuildCodec.decode(entity.payload).getOrNull() ?: return null
        return SharedBuild(build.copy(name = entity.name))
    }

    /**
     * The decoded route for replay, or null if the row is missing or its payload is unreadable. Events
     * are pruned to nodes that exist on the route's grid, so a route saved before the grid-scoping fix
     * - which may carry the same character's path from the other grid - replays clean without editing.
     */
    suspend fun routeBuild(id: Long): SphereGridBuild? {
        val entity = routeDao.get(id) ?: return null
        // Named as the library row is, not as the code was when it came in: a rename or an import
        // under a name of the player's own changes only the row, and the replay header should match
        // the list it was opened from.
        val build = SphereGridBuildCodec.decode(entity.payload).getOrNull()?.copy(name = entity.name)
            ?: return null
        val gridNodeIds = grid(build.gridType).nodes.mapTo(HashSet()) { it.id }
        return build.copy(events = build.events.filter { it.nodeId in gridNodeIds })
    }

    private fun SphereGridRouteEntity.toSummary(): SavedRoute? {
        val build = SphereGridBuildCodec.decode(payload).getOrNull() ?: return null
        val gridType = GridType.entries.firstOrNull { it.name == this.gridType } ?: return null
        return SavedRoute(
            id = id,
            name = name,
            gridType = gridType,
            createdAt = createdAt,
            updatedAt = updatedAt,
            editCount = build.events.count { it is RouteEvent.Edit },
            pathCounts = build.events.filterIsInstance<RouteEvent.Activate>()
                .groupingBy { it.character }.eachCount()
        )
    }

    // --- Point-to-point routes: planned paths between two nodes, saved to step through ---

    /** The point-to-point library, newest first. Rows that no longer make sense are left out. */
    fun observePointRoutes(): Flow<List<PointRoute>> =
        pointRouteDao.observeAll().map { rows -> rows.mapNotNull { it.toPointRoute() } }

    /** One saved point-to-point route, or null if it is gone or no longer readable. */
    suspend fun pointRoute(id: Long): PointRoute? = pointRouteDao.get(id)?.toPointRoute()

    /** Saves [path] as a named point-to-point route for [character] on [gridType]. Returns its id. */
    suspend fun savePointRoute(
        name: String,
        gridType: GridType,
        character: GridCharacter,
        mode: PathMode,
        path: GridPath
    ): Long {
        val now = System.currentTimeMillis()
        return pointRouteDao.insert(
            PointRouteEntity(
                name = name,
                gridType = gridType.name,
                character = character.name,
                mode = mode.name,
                nodeIds = encodeNodeIds(path.nodeIds),
                lockIds = encodeNodeIds(path.locks.map { it.nodeId }),
                moveQuarters = path.moveQuarters,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun renamePointRoute(id: Long, name: String) =
        pointRouteDao.rename(id, name, System.currentTimeMillis())

    suspend fun deletePointRoute(id: Long) = pointRouteDao.delete(id)

    /**
     * Reads a stored row back against its grid. Null when it names a grid or character this build
     * doesn't have, or a node that isn't on its grid: there is no path to show for those. An unknown
     * mode only labels the route, so it falls back to the default rather than hiding the route.
     */
    private suspend fun PointRouteEntity.toPointRoute(): PointRoute? {
        val type = GridType.entries.firstOrNull { it.name == gridType } ?: return null
        val who = GridCharacter.entries.firstOrNull { it.name == character } ?: return null
        val nodes = grid(type).nodesById
        val path = decodeNodeIds(nodeIds)
        if (path.isEmpty() || path.any { it !in nodes }) return null
        val unopened = decodeNodeIds(lockIds).toSet()
        val locks = path.mapNotNull { id ->
            val level = (nodes[id]?.original as? NodeContent.Lock)?.level
            if (level != null && id in unopened) LockOnPath(id, level) else null
        }
        return PointRoute(
            id = id,
            name = name,
            gridType = type,
            character = who,
            mode = PathMode.entries.firstOrNull { it.name == mode } ?: PathMode.DEFAULT,
            path = GridPath(path, moveQuarters.coerceAtLeast(0), locks),
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private fun readAsset(name: String): String =
        assets.open(name).bufferedReader().use { it.readText() }

    /** What an import changed, for a confirmation message. Null sections were not part of the build. */
    data class ImportSummary(
        val editCount: Int?,
        val pathCounts: Map<GridCharacter, Int>?
    )

    /** A row in the saved routes library, decoded enough to list and label without opening it. */
    data class SavedRoute(
        val id: Long,
        val name: String,
        val gridType: GridType,
        val createdAt: Long,
        val updatedAt: Long,
        val editCount: Int,
        val pathCounts: Map<GridCharacter, Int>
    )
    /** A saved point-to-point route, read back against its grid and ready to step through. */
    data class PointRoute(
        val id: Long,
        val name: String,
        val gridType: GridType,
        val character: GridCharacter,
        val mode: PathMode,
        val path: GridPath,
        val createdAt: Long,
        val updatedAt: Long
    )

    companion object {
        /** Node ids never contain a comma, so a path stores as one comma-separated string. */
        fun encodeNodeIds(ids: List<String>): String = ids.joinToString(",")

        fun decodeNodeIds(raw: String): List<String> = raw.split(',').filter { it.isNotBlank() }
    }
}
