package com.safemode.safekeepingforffx.ui.screens.spheregrid

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforffx.FfxApplication
import com.safemode.safekeepingforffx.data.reference.BuildScope
import com.safemode.safekeepingforffx.data.reference.CharacterStatus
import com.safemode.safekeepingforffx.data.reference.CharacterStatusCalculator
import com.safemode.safekeepingforffx.data.reference.GridCharacter
import com.safemode.safekeepingforffx.data.reference.GridData
import com.safemode.safekeepingforffx.data.reference.GridPath
import com.safemode.safekeepingforffx.data.reference.GridStartNodes
import com.safemode.safekeepingforffx.data.reference.GridType
import com.safemode.safekeepingforffx.data.reference.NewerPlanException
import com.safemode.safekeepingforffx.data.reference.NodeContent
import com.safemode.safekeepingforffx.data.reference.NodeType
import com.safemode.safekeepingforffx.data.reference.PathMode
import com.safemode.safekeepingforffx.data.reference.RouteEvent
import com.safemode.safekeepingforffx.data.reference.SphereGridBuild
import com.safemode.safekeepingforffx.data.reference.SphereGridBuildCodec
import com.safemode.safekeepingforffx.data.reference.SphereGridNode
import com.safemode.safekeepingforffx.data.reference.SphereGridPathfinder
import com.safemode.safekeepingforffx.data.repository.SettingsRepository
import com.safemode.safekeepingforffx.data.repository.SphereGridRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SphereGridUiState(
    val isLoading: Boolean = true,
    val gridType: GridType = GridType.DEFAULT,
    val grid: GridData = GridData.EMPTY,
    val character: GridCharacter = GridCharacter.DEFAULT,
    /** Player content edits by node id, shared across characters. Absent = vanilla. */
    val overrides: Map<String, NodeContent> = emptyMap(),
    /** Node ids the selected character has activated. */
    val activated: Set<String> = emptySet(),
    /**
     * The node on *this* grid the selected character activated most recently, or null if they have
     * no path here yet. Where the planner reopens them.
     */
    val lastActivatedNodeId: String? = null,
    /** When true a tap activates a node and a long-press opens its details; otherwise tap opens. */
    val tapActivates: Boolean = true,
    /** When true the node editor offers every attribute and ability; otherwise the short list. */
    val fullNodeEditor: Boolean = false
) {
    fun current(node: SphereGridNode): NodeContent = overrides[node.id] ?: node.original
    fun isEdited(node: SphereGridNode): Boolean = overrides.containsKey(node.id)
    fun isActivated(nodeId: String): Boolean = activated.contains(nodeId)

    /**
     * A lock the grid still gates: nobody has opened it yet, so it shows as a lock and can't be
     * edited. Opening it is a shared, grid-wide change (a blank override) that turns it into an
     * ordinary editable node for every character - so the check is override presence, not the
     * per-character path.
     */
    fun isLockedGate(node: SphereGridNode): Boolean =
        node.original is NodeContent.Lock && !isEdited(node)

    /**
     * Whether the player may rewrite what sits on this node.
     *
     * A lock is never editable until it has been opened. An ability node - Skill, Special, White
     * Magic or Black Magic - is editable only with the full node editor turned on; by default it can
     * be activated and deactivated but not overwritten, which keeps the grid's abilities where the
     * game put them unless the player has deliberately asked to move them.
     */
    fun canEditContent(content: NodeContent): Boolean = when {
        !content.isEditable -> false
        content is NodeContent.Ability -> fullNodeEditor
        else -> true
    }

    /** [canEditContent] for the node as it currently stands. */
    fun canEdit(node: SphereGridNode): Boolean = canEditContent(current(node))

    /**
     * The node the canvas should open on for this character: where they left off, or - with no path
     * on this grid yet - where the game starts them. Null when neither is known, which leaves the
     * opening view fitted to the whole grid.
     */
    val homeNodeId: String?
        get() = lastActivatedNodeId ?: GridStartNodes.forCharacter(gridType, character)
            ?.takeIf { it in grid.nodeIds }

    val gridAvailable: Boolean get() = grid.totalNodes > 0
    val hasEdits: Boolean get() = overrides.isNotEmpty()
    val characterHasPath: Boolean get() = activated.isNotEmpty()

    /**
     * True when there is work on the grid in view to share or save as a route. Edits and paths span
     * both grids, but a build carries only this one, so work that is all on the other grid doesn't
     * count - it would save an empty route.
     */
    val hasAnythingToShare: Boolean
        get() = overrides.keys.any { it in grid.nodeIds } || activated.any { it in grid.nodeIds }

    /**
     * Resolves [request] against the grid in view: a null start means wherever the selected character
     * is now ([homeNodeId]), and the path is costed against their own path and the grid's lock state.
     * Null when the request is for the other grid.
     */
    fun planPath(request: PathRequest): PathPlan? {
        if (request.gridType != gridType) return null
        val from = request.fromId ?: homeNodeId
        val path = if (from != null && request.toId != null) {
            SphereGridPathfinder.find(grid, from, request.toId, request.mode, overrides, activated)
        } else {
            null
        }
        return PathPlan(request = request, fromId = from, path = path)
    }
}

/**
 * The path the player asked for: between two nodes on [gridType], or from wherever the selected
 * character is now when [fromId] is null. [toId] is null until a destination has been picked.
 */
data class PathRequest(
    val gridType: GridType,
    val fromId: String?,
    val toId: String?,
    val mode: PathMode
)

/** A [PathRequest] resolved against the live grid, ready for the path bar and the canvas. */
data class PathPlan(
    val request: PathRequest,
    /** The node the path starts on, or null when the character has nowhere to start from. */
    val fromId: String?,
    /** The cheapest path under the request's mode, or null when there is none or no destination. */
    val path: GridPath?
) {
    val startsAtCharacter: Boolean get() = request.fromId == null

    /** Unopened locks on the path, each needing a key. */
    val lockIds: Set<String> get() = path?.locks?.mapTo(LinkedHashSet()) { it.nodeId }.orEmpty()

    /** True when there is a path with at least one move in it, so stepping through or saving it means something. */
    val hasSteps: Boolean get() = (path?.steps ?: 0) > 0

    /**
     * True when a tap on the grid picks the destination instead of activating a node: while one is
     * still to be picked, or whenever the start was picked with "Path from here". A path from the
     * character with its destination set leaves taps activating, so its plan follows their progress.
     */
    val tapPicksDestination: Boolean get() = request.toId == null || request.fromId != null
}

/** One step of a route replay for the viewed character: a grid edit, or an activation. */
sealed interface RouteStep {
    val nodeId: String

    data class Edit(override val nodeId: String, val content: NodeContent) : RouteStep

    data class Activate(override val nodeId: String) : RouteStep
}

/**
 * Read-only replay of a saved route: one ordered timeline of the route's edits and the viewed
 * character's activations, revealed [stepIndex] steps deep. Edits and activations are interleaved in
 * the order they happened, so stepping shows a blank node becoming, say, Magic +4 at the point it was
 * edited and then lighting up when it was taken. Nothing here is written to the database - it overlays
 * the live grid without touching the player's own progress.
 */
data class RouteViewState(
    val name: String,
    val gridType: GridType,
    val character: GridCharacter,
    val availableCharacters: List<GridCharacter>,
    val steps: List<RouteStep>,
    val stepIndex: Int
) {
    val stepCount: Int get() = steps.size
    private val shown: List<RouteStep> get() = steps.take(stepIndex)

    /** Grid edits in force at the current step; a later edit to a node wins over an earlier one. */
    val overrides: Map<String, NodeContent> get() = buildMap {
        shown.forEach { if (it is RouteStep.Edit) put(it.nodeId, it.content) }
    }

    /** Nodes activated by the current step. */
    val activated: Set<String> get() = buildSet {
        shown.forEach { if (it is RouteStep.Activate) add(it.nodeId) }
    }

    /** 1-based activation order for the activated nodes shown so far; edits are not numbered. */
    val orderLabels: Map<String, Int> get() = buildMap {
        var order = 0
        shown.forEach { if (it is RouteStep.Activate) { order++; put(it.nodeId, order) } }
    }

    /** The step just applied at the current position, for the "what happened here" caption. */
    val currentStep: RouteStep? get() = steps.getOrNull(stepIndex - 1)

    /**
     * The node's content at the current step: the latest route edit in force; else its original -
     * except a lock the path has already reached, which is by definition unlocked and shows as blank.
     */
    fun contentAt(nodeId: String, original: NodeContent): NodeContent =
        overrides[nodeId]
            ?: if (original is NodeContent.Lock && nodeId in activated) NodeContent.Empty else original

    /** This node's 1-based activation position in the whole route, or null if it isn't activated. */
    fun activationStepOf(nodeId: String): Int? {
        var order = 0
        steps.forEach {
            if (it is RouteStep.Activate) {
                order++
                if (it.nodeId == nodeId) return order
            }
        }
        return null
    }
}

/**
 * How much of a replayed route to adopt when making it live progress. Only meaningful for a route
 * carrying more than one character's path; with a single path the two are the same thing.
 */
enum class RouteApplyScope {
    /** Replace only the character currently on screen, leaving everyone else's live path alone. */
    VIEWED_CHARACTER,

    /** Replace the path of every character the route carries. */
    ALL_CHARACTERS
}

/** One-off outcomes of a share/import action, delivered to the screen as events (not UI state). */
sealed interface SphereGridEvent {
    data class ImportFailed(val reason: String) : SphereGridEvent
    data class Notice(val message: String) : SphereGridEvent
}

@OptIn(ExperimentalCoroutinesApi::class)
class SphereGridViewModel(
    private val repository: SphereGridRepository,
    private val settingsRepository: SettingsRepository,
    /**
     * Where the player was in the planner. Owned by the app rather than this ViewModel, which is
     * cleared whenever the player backs out of the screen - see [SphereGridSession].
     */
    private val session: SphereGridSession = SphereGridSession()
) : ViewModel() {

    private val gridType = session.gridType
    private val character = session.character

    /** Each view's pan and zoom, kept with the session so they survive leaving the screen too. */
    internal val savedGridViews: MutableMap<String, GridView> get() = session.gridViews

    /** One-shot results of a share/import action, consumed by the screen to show as toasts. */
    private val eventChannel = Channel<SphereGridEvent>(Channel.BUFFERED)
    val events = eventChannel.receiveAsFlow()

    /** The saved routes library, for the routes sheet. */
    val routes: StateFlow<List<SphereGridRepository.SavedRoute>> = repository.observeRoutes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /**
     * The route the live grid was loaded from or last saved to, resolved against the current library
     * so a deleted route (or reassigned ids after a restore) reads as "nothing loaded". Drives the
     * "Update <name>" option in the save dialog. Null when the live grid isn't tied to a saved route.
     */
    val loadedRoute: StateFlow<SphereGridRepository.SavedRoute?> =
        combine(repository.observeActiveRouteId(), routes) { id, library ->
            id?.let { active -> library.firstOrNull { it.id == active } }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * The characters with a path on the grid in view, for the save dialog's scope default: work that
     * spans more than one character defaults to saving all paths, single-character work to just that
     * one. Re-subscribed when the grid type changes.
     */
    val charactersOnGrid: StateFlow<Set<GridCharacter>> =
        gridType.flatMapLatest { repository.observeCharactersOnGrid(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    /** Whether any character has a path on either grid, so the menu can enable "Clear all paths". */
    val hasAnyPath: StateFlow<Boolean> = repository.observeAnyPath()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    /** Non-null while replaying a route read-only; the screen renders this instead of live progress. */
    private val _routeView = session.routeView
    val routeView: StateFlow<RouteViewState?> = _routeView

    /** Non-null while stepping through a point-to-point route; drawn over the live grid. */
    val pointView: StateFlow<PointRouteViewState?> = session.pointView

    /** The saved paths library, for its tab in the Library sheet. */
    val pointRoutes: StateFlow<List<SphereGridRepository.PointRoute>> = repository.observePointRoutes()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** The parsed grid for the chosen type, reloaded whenever the type changes. */
    private val gridLoad = gridType
        .mapLatest { type ->
            GridLoad(type, runCatching { repository.grid(type) }.getOrDefault(GridData.EMPTY))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = GridLoad(GridType.DEFAULT, GridData.EMPTY, isLoading = true)
        )

    /** The selected character's activations, re-subscribed whenever the character changes. */
    private val activations = character.flatMapLatest { repository.observeActivations(it) }

    private val settings = combine(
        settingsRepository.sphereGridTapActivates,
        settingsRepository.sphereGridFullNodeEditor
    ) { tapActivates, fullNodeEditor ->
        GridSettings(tapActivates, fullNodeEditor)
    }

    val uiState = combine(
        gridLoad,
        character,
        repository.observeOverrides(),
        activations,
        settings
    ) { load, character, overrides, path, settings ->
        SphereGridUiState(
            isLoading = load.isLoading,
            gridType = load.type,
            grid = load.grid,
            character = character,
            overrides = overrides,
            activated = path.toSet(),
            // The path spans both grids, so the most recent node that belongs to the one on screen.
            lastActivatedNodeId = path.firstOrNull { it in load.grid.nodeIds },
            tapActivates = settings.tapActivates,
            fullNodeEditor = settings.fullNodeEditor
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SphereGridUiState()
    )

    /** Starting stats for every character, read once from the bundled asset. */
    private val baseStats = flow { emit(runCatching { repository.baseStats() }.getOrDefault(emptyMap())) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    /**
     * The status of whichever character the canvas is currently showing, recomputed from the grid,
     * the edits and the path in view. During a route replay that means the *route's* character and
     * step, so stepping through a route walks their stats forward; otherwise it is live progress.
     * Null while there is nothing coherent to describe - no grid, or a replay whose grid is still
     * loading, where the live path would briefly be attributed to the route's character.
     */
    val characterStatus: StateFlow<CharacterStatus?> =
        combine(uiState, routeView, baseStats) { state, route, stats ->
            when {
                !state.gridAvailable -> null
                route != null && state.gridType != route.gridType -> null
                else -> {
                    val viewed = route?.character ?: state.character
                    CharacterStatusCalculator.compute(
                        character = viewed,
                        baseStats = stats[viewed],
                        grid = state.grid,
                        overrides = route?.overrides ?: state.overrides,
                        activated = route?.activated ?: state.activated
                    )
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /**
     * The node the status sheet should send the player to for an ability, resolved against the same
     * view the sheet is describing. Null when no node on the grid holds it, in which case the caller
     * leaves the view where it is.
     */
    fun nodeForAbility(name: String, family: NodeType): String? {
        val state = uiState.value
        val route = _routeView.value
        return CharacterStatusCalculator.nodeForAbility(
            name = name,
            family = family,
            grid = state.grid,
            overrides = route?.overrides ?: state.overrides,
            activated = route?.activated ?: state.activated
        )
    }

    /**
     * The planner's two settings, offered in its own menu as well as in Settings, so switching how a
     * tap behaves mid-session or opening up the editor doesn't mean leaving the grid. Written to the
     * same store, so the two places can't disagree.
     */
    fun setTapActivates(value: Boolean) {
        viewModelScope.launch { settingsRepository.setSphereGridTapActivates(value) }
    }

    fun setFullNodeEditor(value: Boolean) {
        viewModelScope.launch { settingsRepository.setSphereGridFullNodeEditor(value) }
    }

    fun setGridType(type: GridType) {
        gridType.value = type
        // Node ids belong to one grid, so a path planned on the other one has nothing to show here.
        if (pathRequest.value?.gridType != type) pathRequest.value = null
    }

    // --- Path planning between two nodes ---

    /** The path the player has asked for, or null when none is being planned. */
    private val pathRequest = session.pathRequest

    /** The requested path resolved against the live grid, or null when none is being planned. */
    val pathPlan: StateFlow<PathPlan?> =
        combine(uiState, pathRequest) { state, request ->
            if (request == null || !state.gridAvailable) null else state.planPath(request)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Plans a path to [node], from the current start (the character, unless one was picked). */
    fun planPathTo(node: SphereGridNode) {
        pathRequest.value = currentRequest().copy(toId = node.id)
    }

    /** Plans a path starting at [node] instead of where the character is. */
    fun planPathFrom(node: SphereGridNode) {
        pathRequest.value = currentRequest().copy(fromId = node.id)
    }

    /** Starts the planned path from wherever the selected character is again. */
    fun planPathFromCharacter() {
        pathRequest.value = pathRequest.value?.copy(fromId = null)
    }

    fun setPathMode(mode: PathMode) {
        session.lastPathMode = mode
        pathRequest.value = pathRequest.value?.copy(mode = mode)
    }

    fun clearPath() {
        pathRequest.value = null
    }

    /** The open request on this grid, or a fresh one starting at the character. */
    private fun currentRequest(): PathRequest =
        pathRequest.value?.takeIf { it.gridType == gridType.value }
            ?: PathRequest(gridType.value, fromId = null, toId = null, mode = session.lastPathMode)

    // --- Point-to-point routes: step through a planned path, and keep it in a library ---

    /** Steps through the planned path node by node, without saving it. */
    fun stepThroughPlannedPath() {
        val plan = pathPlan.value ?: return
        val path = plan.path?.takeIf { plan.hasSteps } ?: return
        openPointView(
            PointRouteViewState(
                routeId = null,
                name = null,
                gridType = plan.request.gridType,
                character = character.value,
                mode = plan.request.mode,
                path = path
            )
        )
    }

    /** Saves the planned path to the saved paths library under [name]. */
    fun savePlannedPath(name: String) {
        val label = name.trim()
        val plan = pathPlan.value ?: return
        val path = plan.path?.takeIf { plan.hasSteps } ?: return
        if (label.isEmpty()) return
        val who = character.value
        viewModelScope.launch {
            repository.savePointRoute(label, plan.request.gridType, who, plan.request.mode, path)
            eventChannel.send(SphereGridEvent.Notice("Path saved to your library."))
        }
    }

    /** Saves the unsaved path being stepped through, and keeps stepping through it as that route. */
    fun saveViewedPointRoute(name: String) {
        val label = name.trim()
        val view = session.pointView.value?.takeIf { !it.isSaved } ?: return
        if (label.isEmpty()) return
        viewModelScope.launch {
            val id = repository.savePointRoute(label, view.gridType, view.character, view.mode, view.path)
            session.pointView.value = session.pointView.value
                ?.takeIf { it.path == view.path }
                ?.copy(routeId = id, name = label)
            eventChannel.send(SphereGridEvent.Notice("Path saved to your library."))
        }
    }

    /** Opens a saved point-to-point route to step through, on its own grid and character. */
    fun viewPointRoute(id: Long) {
        viewModelScope.launch {
            val route = repository.pointRoute(id) ?: run {
                eventChannel.send(SphereGridEvent.ImportFailed("That path couldn't be opened."))
                return@launch
            }
            openPointView(
                PointRouteViewState(
                    routeId = route.id,
                    name = route.name,
                    gridType = route.gridType,
                    character = route.character,
                    mode = route.mode,
                    path = route.path
                )
            )
        }
    }

    /**
     * Shows [view], switching to its grid and character so the live path under it is theirs. Any route
     * replay is closed first, since only one overlay can be on screen. The view always opens on the
     * path's start rather than wherever the last one was left. The grid and character it replaced are
     * remembered, so closing it returns the player to what they were looking at.
     */
    private fun openPointView(view: PointRouteViewState) {
        exitRouteView()
        if (session.pointView.value == null) {
            session.beforePointView = gridType.value to character.value
        }
        gridType.value = view.gridType
        character.value = view.character
        session.gridViews.remove(pointViewKey(view.gridType))
        session.pointView.value = view
    }

    /** Moves the point-to-point view to [step] (0 is the start). */
    fun setPointStep(step: Int) {
        val current = session.pointView.value ?: return
        session.pointView.value = current.copy(stepIndex = step.coerceIn(0, current.stepCount))
    }

    /** Closes the point-to-point view and goes back to the grid and character it was opened from. */
    fun exitPointView() {
        if (session.pointView.value == null) return
        session.pointView.value = null
        session.beforePointView?.let { (type, who) ->
            gridType.value = type
            character.value = who
        }
        session.beforePointView = null
    }

    fun renamePointRoute(id: Long, name: String) {
        val label = name.trim()
        if (label.isEmpty()) return
        viewModelScope.launch { repository.renamePointRoute(id, label) }
        session.pointView.value = session.pointView.value?.let {
            if (it.routeId == id) it.copy(name = label) else it
        }
    }

    /** Deletes a point-to-point route. If it is open, it stays on screen as an unsaved path. */
    fun deletePointRoute(id: Long) {
        viewModelScope.launch { repository.deletePointRoute(id) }
        session.pointView.value = session.pointView.value?.let {
            if (it.routeId == id) it.copy(routeId = null, name = null) else it
        }
    }

    fun setCharacter(value: GridCharacter) {
        character.value = value
    }

    /**
     * The primary tap action on a node. A still-locked gate is *opened* rather than path-toggled:
     * unlocking is a shared, grid-wide change, so it writes a blank override that turns the gate into
     * an ordinary node for every character. Any other node just toggles the selected character's path.
     */
    fun toggleActivation(node: SphereGridNode) {
        val state = uiState.value
        if (state.isLockedGate(node)) {
            viewModelScope.launch { repository.setContent(node.id, NodeContent.Empty, node.original) }
            return
        }
        val active = state.isActivated(node.id)
        viewModelScope.launch { repository.setActivation(character.value, node.id, !active) }
    }

    /**
     * Writes a shared content edit to [node], or reverts it. A lock can't be edited until it has been
     * opened (a blank override exists); reverting an opened gate's edit re-locks it.
     *
     * Ability nodes are refused while the full node editor is off, so the rule holds wherever the
     * write comes from and not only where the UI hides the button. Reverting is always allowed: a
     * node written while the setting was on would otherwise be stranded once it is turned back off.
     */
    fun setContent(node: SphereGridNode, content: NodeContent?) {
        val state = uiState.value
        if (state.isLockedGate(node)) return
        if (content != null && !state.canEdit(node)) return
        viewModelScope.launch { repository.setContent(node.id, content, node.original) }
    }

    /** Reverts every shared content edit. Caller confirms first - cannot be undone. */
    fun revertEdits() {
        viewModelScope.launch { repository.clearOverrides() }
    }

    /**
     * Clears the selected character's path on [gridType]'s grid, or on both grids when it is null.
     * Taken as an argument rather than read from the grid in view, so the clear always matches the
     * grid the confirmation named. Caller confirms first - cannot be undone.
     */
    fun clearCharacterPath(gridType: GridType?) {
        viewModelScope.launch { repository.clearCharacterActivations(character.value, gridType) }
    }

    /** Clears every character's path on both grids. Caller confirms first - cannot be undone. */
    fun clearAllPaths() {
        viewModelScope.launch { repository.clearAllActivations() }
    }

    /**
     * Adds every stat and ability node on the current grid to the selected character's path, so the
     * status sheet shows what they would look like with the whole grid taken. Locks and blanks are
     * left alone. Caller confirms first - this cannot be undone short of clearing the path, since
     * the nodes the player had actually taken are no longer distinguishable afterwards.
     */
    fun activateAllContentNodes() {
        viewModelScope.launch {
            val name = character.value.displayName
            val count = repository.activateContentNodes(character.value, gridType.value)
            eventChannel.send(
                SphereGridEvent.Notice(
                    if (count == 0) "Nothing to activate on this grid."
                    else "Activated $count nodes for $name."
                )
            )
        }
    }

    /** Snapshots a shareable build for the current grid/character and offers it to send. */
    fun exportBuild(scope: BuildScope) {
        viewModelScope.launch {
            val share = repository.exportBuild(scope, character.value, gridType.value)
            if (share != null) _pendingShare.value = share else eventChannel.send(nothingInScope("share"))
        }
    }

    /**
     * A plan ready to send, while the player picks between a code and a file. Held here rather than
     * in the screen's saved state, since the file form can run to tens of kilobytes.
     */
    private val _pendingShare = MutableStateFlow<SphereGridRepository.SharedBuild?>(null)
    val pendingShare: StateFlow<SphereGridRepository.SharedBuild?> = _pendingShare

    fun dismissShare() {
        _pendingShare.value = null
    }

    // --- Saved routes library + read-only replay ---

    /** The route currently open for replay, kept so switching characters needs no database read. */
    private var openRouteBuild: SphereGridBuild?
        get() = session.openRouteBuild
        set(value) { session.openRouteBuild = value }

    /** The id behind [openRouteBuild], so adopting it can mark that route as the loaded one. */
    private var openRouteId: Long?
        get() = session.openRouteId
        set(value) { session.openRouteId = value }

    /** Saves the current work as a named route in the library, and loads it for future updates. */
    fun saveCurrentAsRoute(name: String, scope: BuildScope) {
        val label = name.trim()
        if (label.isEmpty()) return
        viewModelScope.launch {
            val id = repository.saveCurrentAsRoute(label, scope, character.value, gridType.value)
            eventChannel.send(
                if (id != null) SphereGridEvent.Notice("Party plan saved to your library.")
                else nothingInScope("save")
            )
        }
    }

    /**
     * Overwrites the loaded route [id] with the current work (per [scope]), bumping its updated time.
     * A scope with nothing in it leaves the route as it was rather than emptying it.
     */
    fun updateRoute(id: Long, scope: BuildScope) {
        viewModelScope.launch {
            val updated = repository.updateRoute(id, scope, character.value, gridType.value)
            eventChannel.send(
                if (updated) SphereGridEvent.Notice("Party plan updated.") else nothingInScope("save")
            )
        }
    }

    /** Why a share or save did nothing: the chosen scope picked out no work on the grid in view. */
    private fun nothingInScope(action: String) = SphereGridEvent.Notice(
        "Nothing to $action with that choice on the ${gridType.value.label} grid."
    )

    /**
     * Brings in a pasted code - a shared build or a shared route, which are the same format. It is
     * saved to the library and opened for viewing, so the player can look it over before anything
     * of theirs changes; Make Live is the one step that puts it over their progress, behind its own
     * confirmation.
     */
    fun importCode(name: String, code: String) {
        viewModelScope.launch {
            repository.saveImportedRoute(name.trim(), code.trim())
                .onSuccess { id ->
                    enterRouteView(id)
                    eventChannel.send(
                        SphereGridEvent.Notice("Added to your party plans. Make Live to use it as your progress.")
                    )
                }
                .onFailure {
                    eventChannel.send(
                        SphereGridEvent.ImportFailed(it.message ?: "That code couldn't be read.")
                    )
                }
        }
    }

    /** The text of a plan file the app was opened with, waiting for the planner to offer it. */
    val incomingCode: StateFlow<String?> = session.incomingCode

    /**
     * Takes the waiting plan file as a short code for the Import code dialog, so the dialog holds a
     * few hundred characters rather than the whole file. Null, with a message, when the file isn't a
     * plan at all.
     */
    fun takeIncomingCode(): String? {
        val text = session.incomingCode.value ?: return null
        session.incomingCode.value = null
        return SphereGridBuildCodec.decode(text).fold(
            onSuccess = SphereGridBuildCodec::encodeForSharing,
            onFailure = { error ->
                // A plan from a newer app says so; anything else just isn't a plan.
                val reason = (error as? NewerPlanException)?.message ?: "That file isn't a Sphere Grid plan."
                eventChannel.trySend(SphereGridEvent.ImportFailed(reason))
                null
            }
        )
    }

    fun renameRoute(id: Long, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { repository.renameRoute(id, trimmed) }
    }

    fun deleteRoute(id: Long) {
        viewModelScope.launch { repository.deleteRoute(id) }
    }

    /** Empties the saved routes library. Caller confirms first - this cannot be undone. */
    fun clearAllRoutes() {
        viewModelScope.launch { repository.clearRoutes() }
    }

    /**
     * Hands a saved plan to the screen to send as a code or a file, like a build export. A plan whose
     * stored copy can't be read says so, rather than the Share tap doing nothing.
     */
    fun shareRoute(id: Long) {
        viewModelScope.launch {
            val share = repository.routeShare(id)
            if (share != null) {
                _pendingShare.value = share
            } else {
                eventChannel.send(SphereGridEvent.ImportFailed("That plan couldn't be read to share."))
            }
        }
    }

    /** Opens a saved route for read-only replay, switching the view to the route's grid. */
    fun enterRouteView(id: Long) {
        viewModelScope.launch {
            val build = repository.routeBuild(id) ?: run {
                eventChannel.send(SphereGridEvent.ImportFailed("That plan couldn't be opened."))
                return@launch
            }
            exitPointView()
            if (_routeView.value == null) session.beforeRouteView = gridType.value
            openRouteBuild = build
            openRouteId = id
            gridType.value = build.gridType
            val chars = build.events.filterIsInstance<RouteEvent.Activate>()
                .map { it.character }.distinct()
            val first = chars.firstOrNull()
            val steps = stepsFor(build, first)
            _routeView.value = RouteViewState(
                name = build.name ?: "Party plan",
                gridType = build.gridType,
                character = first ?: GridCharacter.DEFAULT,
                availableCharacters = chars,
                steps = steps,
                stepIndex = steps.size
            )
        }
    }

    /** Switches which character's path the current replay shows. */
    fun setRouteCharacter(value: GridCharacter) {
        val build = openRouteBuild ?: return
        val current = _routeView.value ?: return
        val steps = stepsFor(build, value)
        _routeView.value = current.copy(character = value, steps = steps, stepIndex = steps.size)
    }

    /**
     * The replay timeline for [character]: that character's activations in path order, each preceded
     * by the edit on that node (edits are grid-wide, so they ride the path of whoever takes the node).
     * The edit is anchored to its node's activation rather than to where it sits in the payload, so a
     * route saved before the ordering fix - whose edits were mis-interleaved - still replays correctly.
     * Edits on nodes the character never takes are left out. Null [character] yields every edit, for
     * an edits-only route with no path to walk.
     */
    private fun stepsFor(build: SphereGridBuild, character: GridCharacter?): List<RouteStep> {
        if (character == null) {
            return build.events.filterIsInstance<RouteEvent.Edit>()
                .map { RouteStep.Edit(it.nodeId, it.content) }
        }
        val editByNode = build.events.filterIsInstance<RouteEvent.Edit>().associateBy { it.nodeId }
        val steps = ArrayList<RouteStep>()
        val emitted = HashSet<String>()
        build.events.forEach { event ->
            if (event is RouteEvent.Activate && event.character == character) {
                editByNode[event.nodeId]?.let { edit ->
                    if (emitted.add(edit.nodeId)) steps.add(RouteStep.Edit(edit.nodeId, edit.content))
                }
                steps.add(RouteStep.Activate(event.nodeId))
            }
        }
        return steps
    }

    /** Reveals the route up to [step] nodes (0..path length). */
    fun setRouteStep(step: Int) {
        val current = _routeView.value ?: return
        _routeView.value = current.copy(stepIndex = step.coerceIn(0, current.stepCount))
    }

    /** Closes the route replay and goes back to the grid it was opened from. */
    fun exitRouteView() = closeRouteView(restoreGrid = true)

    /**
     * Ends the replay. [restoreGrid] puts back the grid the player was on before it opened; adopting
     * the route passes false, since the adopted path is on the route's grid and should be on screen.
     */
    private fun closeRouteView(restoreGrid: Boolean) {
        val wasOpen = _routeView.value != null
        openRouteBuild = null
        openRouteId = null
        _routeView.value = null
        val before = session.beforeRouteView
        session.beforeRouteView = null
        if (wasOpen && restoreGrid && before != null) gridType.value = before
    }

    /**
     * Overwrites the player's live progress with the route being viewed and leaves the replay,
     * switching to the viewed character so the adopted path is on screen. Caller confirms first -
     * this replaces the grid edits and the route's character paths and can't be undone.
     *
     * [scope] decides how much of a multi-character route is adopted. Narrowed to the viewed
     * character, only their path is replaced and everyone else's live path is left as it was; the
     * route's grid edits are applied either way, since they are shared and the path depends on them.
     */
    fun applyRouteToProgress(scope: RouteApplyScope = RouteApplyScope.ALL_CHARACTERS) {
        val build = openRouteBuild ?: return
        val viewedCharacter = _routeView.value?.character
        val fullAdopt = scope == RouteApplyScope.ALL_CHARACTERS || viewedCharacter == null
        val toApply = if (fullAdopt) build else build.forCharacterOnly(viewedCharacter)
        // Adopting the whole route makes the live grid that route, so mark it loaded; a narrowed
        // adopt only replaces one character's path, leaving a blend that matches no single route.
        val adoptedRouteId = openRouteId.takeIf { fullAdopt }
        viewModelScope.launch {
            repository.applyBuild(toApply, build.gridType)
                .onSuccess {
                    viewedCharacter?.let { character.value = it }
                    closeRouteView(restoreGrid = false)
                    repository.setActiveRouteId(adoptedRouteId)
                    eventChannel.send(SphereGridEvent.Notice("Plan applied to your grid."))
                }
                .onFailure {
                    eventChannel.send(
                        SphereGridEvent.ImportFailed(it.message ?: "That plan couldn't be applied.")
                    )
                }
        }
    }

    /** The player settings the planner reads, combined into one value for the state fold. */
    private data class GridSettings(
        val tapActivates: Boolean,
        val fullNodeEditor: Boolean
    )

    private data class GridLoad(
        val type: GridType,
        val grid: GridData,
        val isLoading: Boolean = false
    )

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                        as FfxApplication
                SphereGridViewModel(
                    app.container.sphereGridRepository,
                    app.container.settingsRepository,
                    app.container.sphereGridSession
                )
            }
        }
    }
}
