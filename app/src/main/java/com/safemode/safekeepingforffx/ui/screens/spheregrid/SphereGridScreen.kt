package com.safemode.safekeepingforffx.ui.screens.spheregrid

import android.content.ClipData
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FirstPage
import androidx.compose.material.icons.automirrored.filled.LastPage
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.AssistChip
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforffx.data.reference.BuildScope
import com.safemode.safekeepingforffx.data.reference.GridCharacter
import com.safemode.safekeepingforffx.data.reference.GridData
import com.safemode.safekeepingforffx.data.reference.GridType
import com.safemode.safekeepingforffx.data.reference.NodeContent
import com.safemode.safekeepingforffx.data.reference.NodeType
import com.safemode.safekeepingforffx.data.reference.SphereGridNode
import com.safemode.safekeepingforffx.data.repository.SphereGridRepository
import com.safemode.safekeepingforffx.ui.components.HelpTip
import com.safemode.safekeepingforffx.ui.components.ScreenHelpEffect
import java.text.DateFormat
import java.util.Date
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

/**
 * World width framed when the view is sent to a node, by a route replay step or by tapping an
 * ability in the status sheet. Wide enough that the surrounding neighbourhood stays on screen, so
 * the node arrives in context rather than filling the viewport on its own.
 */
private const val FOCUS_WORLD_SPAN = 520f

/**
 * Frames a reveal waits for the layout to settle before checking whether its node is in view: at
 * least the minimum, so a panel still on its way in is accounted for, and never past the maximum.
 */
private const val REVEAL_MIN_FRAMES = 4
private const val REVEAL_MAX_FRAMES = 12

private val GridBackground = Color(0xFF161824)

/** Light text for the value/name labels sitting on the dark grid backing. */
private val LabelColor = Color(0xFFEBEBF2)

/** Gold ring: this node's content was edited away from vanilla (a shared, grid-wide change). */
private val EditedAccent = Color(0xFFFFD54F)

private data class ConfirmAction(
    val title: String,
    val message: String,
    val confirmLabel: String,
    val onConfirm: () -> Unit
)

/**
 * Which confirmation is open, as plain data. A [ConfirmAction] holds a callback and can't be saved,
 * so this is what is kept across a rotation and the dialog is rebuilt from it each time it shows.
 */
private sealed interface PendingConfirm {
    data object RevertEdits : PendingConfirm
    data object ClearAllPaths : PendingConfirm
    data object ActivateAll : PendingConfirm
    data object DeleteAllRoutes : PendingConfirm
    data class ApplyRoute(val scope: RouteApplyScope) : PendingConfirm
    data class DeleteRoute(val id: Long) : PendingConfirm
    data class DeletePointRoute(val id: Long) : PendingConfirm
}

private val PendingConfirmSaver = Saver<PendingConfirm?, String>(
    save = { pending ->
        when (pending) {
            null -> null
            PendingConfirm.RevertEdits -> "revert"
            PendingConfirm.ClearAllPaths -> "clearAll"
            PendingConfirm.ActivateAll -> "activateAll"
            PendingConfirm.DeleteAllRoutes -> "deleteAllRoutes"
            is PendingConfirm.ApplyRoute -> "apply:${pending.scope.name}"
            is PendingConfirm.DeleteRoute -> "deleteRoute:${pending.id}"
            is PendingConfirm.DeletePointRoute -> "deletePoint:${pending.id}"
        }
    },
    restore = { saved ->
        val kind = saved.substringBefore(':')
        val arg = saved.substringAfter(':', "")
        when (kind) {
            "revert" -> PendingConfirm.RevertEdits
            "clearAll" -> PendingConfirm.ClearAllPaths
            "activateAll" -> PendingConfirm.ActivateAll
            "deleteAllRoutes" -> PendingConfirm.DeleteAllRoutes
            "apply" -> RouteApplyScope.entries.firstOrNull { it.name == arg }?.let(PendingConfirm::ApplyRoute)
            "deleteRoute" -> arg.toLongOrNull()?.let(PendingConfirm::DeleteRoute)
            "deletePoint" -> arg.toLongOrNull()?.let(PendingConfirm::DeletePointRoute)
            else -> null
        }
    }
)

/**
 * A saved pan/zoom transform. Kept per grid *and* character, so each character remembers where the
 * player left their own grid and switching away and back returns there rather than leaving the view
 * over whoever was on screen last. Transform is screen = world * [scale] + [offset].
 */
internal data class GridView(val scale: Float, val offset: Offset)

/**
 * The slot one character's view of one grid is remembered under.
 *
 * Keyed by grid *and* character deliberately: keyed by grid alone, switching to another character
 * and back would leave the canvas wherever that other character had been, because the returning
 * character's own view had already been overwritten.
 */
internal fun gridViewKey(gridType: GridType, character: GridCharacter): String =
    "${gridType.name}/${character.name}"

/**
 * The slot a route replay's view of one grid is remembered under. Kept apart from every
 * [gridViewKey] so stepping through a route never moves where the player left their own characters,
 * and not keyed by the route's character, since the replay bar drives the camera by stepping.
 */
internal fun routeViewKey(gridType: GridType): String = "ROUTE/${gridType.name}"

/**
 * Below this much height, on a window wider than it is tall, the planner's controls move into a panel
 * beside the grid. A phone on its side falls under it; a tablet on its side has room to stack them.
 */
private val SIDE_PANEL_BELOW_HEIGHT = 480.dp

/**
 * The narrowest window that gets the side panel: the panel plus at least 240dp of grid. A narrower
 * one, such as half a phone's width in split screen, would leave the grid too thin to use, so it keeps
 * the stacked layout, where the bars under the grid are capped and the grid always keeps some height.
 */
private val SIDE_PANEL_MIN_WIDTH = 600.dp

/** How wide the side panel is: room for the pickers and the path bar's buttons on one line each. */
private val SIDE_PANEL_WIDTH = 360.dp

/** The most of the screen's height the bars under the grid may take before they scroll. */
private const val FOOTER_MAX_FRACTION = 0.45f

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SphereGridScreen(
    modifier: Modifier = Modifier,
    /**
     * Claims the back press while there is something on screen to close first. Handled by the app
     * scaffold rather than a BackHandler here, which the scaffold's own handler would pre-empt.
     */
    onBackHandlerChange: ((() -> Unit)?) -> Unit = {},
    /** Offers the planner's tips to the top bar's help button. */
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    viewModel: SphereGridViewModel = viewModel(factory = SphereGridViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    val helpName = state.character.displayName
    ScreenHelpEffect(
        tips = listOf(
            HelpTip(
                Icons.Outlined.TouchApp,
                if (state.tapActivates) {
                    "Tap a node to activate it for $helpName; long-press it for its content, its " +
                        "editor, and paths to or from it."
                } else {
                    "Tap a node for its content, to activate it for $helpName, to edit it, or to " +
                        "plan a path to or from it."
                }
            ),
            HelpTip(
                Icons.Outlined.Info,
                "Node edits are shared across everyone; each character tracks their own path. " +
                    "Activated nodes and the links between them are drawn in the character's own " +
                    "colour; edited nodes carry a gold dot. The Legend button beside the grid shows " +
                    "what each node's colour and icon mean."
            ),
            HelpTip(
                Icons.Outlined.Route,
                "\"Path to here\" plans the cheapest way to a node in Sphere Levels and lists the Key " +
                    "Spheres it needs. After \"Path from here\", tap a node to make it the " +
                    "destination. Step through it node by node, or save it to Point-to-Point " +
                    "Routes in the menu."
            )
        ),
        onHelpChange = onHelpChange
    )
    var selectedNodeId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingNodeId by rememberSaveable { mutableStateOf<String?>(null) }
    // Every dialog and sheet that can be open is remembered across a rotation, so turning the phone
    // never closes one or loses what was typed into it.
    var pendingConfirm by rememberSaveable(stateSaver = PendingConfirmSaver) { mutableStateOf<PendingConfirm?>(null) }
    var showShareDialog by rememberSaveable { mutableStateOf(false) }
    var showImportDialog by rememberSaveable { mutableStateOf(false) }
    var showStatusSheet by rememberSaveable { mutableStateOf(false) }
    var showLegend by rememberSaveable { mutableStateOf(false) }

    // Saved routes library + read-only replay of a route.
    val routeView by viewModel.routeView.collectAsStateWithLifecycle()
    val routes by viewModel.routes.collectAsStateWithLifecycle()
    val loadedRoute by viewModel.loadedRoute.collectAsStateWithLifecycle()
    val charactersOnGrid by viewModel.charactersOnGrid.collectAsStateWithLifecycle()
    val hasAnyPath by viewModel.hasAnyPath.collectAsStateWithLifecycle()
    val pathPlan by viewModel.pathPlan.collectAsStateWithLifecycle()
    // Point-to-point routes library + stepping through one.
    val pointView by viewModel.pointView.collectAsStateWithLifecycle()
    val pointRoutes by viewModel.pointRoutes.collectAsStateWithLifecycle()
    var showPointRoutesSheet by rememberSaveable { mutableStateOf(false) }
    // Which path the save dialog is naming: the planned one, or the unsaved one being stepped through.
    var savePointFromView by rememberSaveable { mutableStateOf<Boolean?>(null) }
    // Routes being renamed are remembered by id and looked up, since the routes themselves can't be saved.
    var pointRouteToRenameId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showRoutesSheet by rememberSaveable { mutableStateOf(false) }
    var showSaveRouteDialog by rememberSaveable { mutableStateOf(false) }
    var showImportRouteDialog by rememberSaveable { mutableStateOf(false) }
    var routeToRenameId by rememberSaveable { mutableStateOf<Long?>(null) }
    var showRouteApplyScope by rememberSaveable { mutableStateOf(false) }
    var showClearPathDialog by rememberSaveable { mutableStateOf(false) }
    // Which node the canvas should ease to, bumped each time something asks to be taken there:
    // stepping a route replay, or tapping an ability in the character status sheet.
    var focusTarget by remember { mutableStateOf<String?>(null) }
    var focusSignal by remember { mutableIntStateOf(0) }
    // A node to keep in view once the path bar has opened under the grid: the one just picked as a
    // path's start or destination, which the bar would otherwise cover.
    var revealTarget by remember { mutableStateOf<String?>(null) }
    var revealSignal by remember { mutableIntStateOf(0) }

    // Per-grid pan/zoom memory: each grid keeps its own view when the player switches away and back,
    // held by the ViewModel's session so it also survives backing out of the screen. resetSignal
    // nudges the canvas to re-fit; canResetView drives the overlay reset button, which only shows
    // once the current grid's view has been moved off its default fit.
    val savedGridViews = viewModel.savedGridViews
    var resetSignal by remember { mutableIntStateOf(0) }
    var canResetView by remember { mutableStateOf(false) }

    val context = LocalContext.current
    val clipboard = LocalClipboard.current
    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is SphereGridEvent.ExportReady -> {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Sphere grid route", event.code)))
                    context.startActivity(
                        Intent.createChooser(
                            Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, event.code)
                            },
                            "Share code"
                        )
                    )
                    Toast.makeText(context, "Code copied to clipboard", Toast.LENGTH_SHORT).show()
                }
                is SphereGridEvent.ImportDone -> {
                    showImportDialog = false
                    Toast.makeText(context, event.summary.message(), Toast.LENGTH_LONG).show()
                }
                is SphereGridEvent.ImportFailed ->
                    Toast.makeText(context, event.reason, Toast.LENGTH_LONG).show()
                is SphereGridEvent.Notice ->
                    Toast.makeText(context, event.message, Toast.LENGTH_SHORT).show()
            }
        }
    }

    val nodesById = remember(state.grid) { state.grid.nodes.associateBy { it.id } }

    val textMeasurer = rememberTextMeasurer()
    val sphereIcons = rememberSphereIcons()
    // The legend gets its own painter instances, separate from the grid's. A VectorPainter keeps its
    // last draw size in snapshot state, so sharing one instance between the grid (drawn large and at
    // zoom-dependent sizes) and the legend (a fixed tiny swatch) made the legend icons jump on zoom
    // and tap. Independent painters keep the legend's size and placement fixed.
    val legendIcons = rememberSphereIcons()
    // Value/name labels are measured lazily and memoized - there are only a few dozen distinct
    // strings, so each is measured once and reused every frame.
    val labelStyle = remember {
        TextStyle(fontWeight = FontWeight.Medium, fontSize = 30.sp, textAlign = TextAlign.Center)
    }
    val labelCache = remember { mutableMapOf<String, TextLayoutResult>() }

    val activeRoute = routeView
    // Locks opened since a saved route was planned no longer need a key. A node the grid hasn't
    // loaded yet is assumed still closed, so the route's keys don't blink away while it loads.
    val activePoint = pointView?.withLocksStillClosed { id ->
        nodesById[id]?.let(state::isLockedGate) ?: true
    }
    // Stepping through a point-to-point route opens on its start. Keyed by the route and its nodes, so
    // stepping doesn't re-trigger it, but coming back to the screen mid-way returns to the node reached.
    LaunchedEffect(activePoint?.routeId, activePoint?.path?.nodeIds) {
        activePoint?.let {
            focusTarget = it.currentNodeId
            focusSignal++
        }
    }
    val selected = selectedNodeId?.let { nodesById[it] }

    // What a node holds and what can be done with it: read-only during a replay, the full set of
    // actions otherwise. Shown in a bottom sheet, or in the side panel when there is one.
    val nodeDetails: @Composable (SphereGridNode) -> Unit = { node ->
        if (activePoint != null) {
            val step = activePoint.stepOf(node.id)
            RouteNodeDetail(
                node = node,
                current = state.current(node),
                description = when (step) {
                    null -> "Not on this path."
                    0 -> "Where the path starts."
                    else -> "Step $step of ${activePoint.stepCount} on this path."
                }
            )
        } else if (activeRoute != null) {
            // Read-only inspection during replay: the route's content for this node and its step.
            val step = activeRoute.activationStepOf(node.id)
            val who = activeRoute.character.displayName
            RouteNodeDetail(
                node = node,
                current = activeRoute.contentAt(node.id, node.original),
                description = if (step != null) {
                    "Step $step on $who's path in \"${activeRoute.name}\"."
                } else {
                    "Not on $who's path in this route."
                }
            )
        } else {
            NodeDetail(
                node = node,
                current = state.current(node),
                characterName = state.character.displayName,
                isActivated = state.isActivated(node.id),
                canEdit = state.canEdit(node),
                onToggleActivation = { viewModel.toggleActivation(node) },
                onEdit = {
                    editingNodeId = node.id
                    selectedNodeId = null
                },
                onRevert = {
                    viewModel.setContent(node, null)
                    selectedNodeId = null
                },
                onPathTo = {
                    viewModel.planPathTo(node)
                    selectedNodeId = null
                    revealTarget = node.id
                    revealSignal++
                },
                onPathFrom = {
                    viewModel.planPathFrom(node)
                    selectedNodeId = null
                    revealTarget = node.id
                    revealSignal++
                }
            )
        }
    }

    // On a short, wide window - a phone on its side - the controls move into a panel beside the grid,
    // so the grid keeps the full height instead of being squeezed out by the bars above and below it.
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val sidePanel = maxWidth > maxHeight && maxHeight < SIDE_PANEL_BELOW_HEIGHT &&
            maxWidth >= SIDE_PANEL_MIN_WIDTH
        val windowHeight = maxHeight
        // A node opened on a short, wide screen shows in the side panel rather than a bottom sheet,
        // which would be too short there to reach its buttons.
        val nodeInPanel = sidePanel && selected != null

        // Back closes what is open, innermost first: a node in the side panel, then a replay - a
        // point-to-point step-through or a saved route, returning to the grid as it was - then the
        // planned path's bar, rather than leaving the planner. A node in a bottom sheet closes itself.
        val replaying = activePoint != null || activeRoute != null
        val planning = pathPlan != null
        DisposableEffect(nodeInPanel, replaying, planning) {
            onBackHandlerChange(
                when {
                    nodeInPanel -> {
                        { selectedNodeId = null }
                    }
                    replaying -> {
                        { if (viewModel.pointView.value != null) viewModel.exitPointView() else viewModel.exitRouteView() }
                    }
                    planning -> viewModel::clearPath
                    else -> null
                }
            )
            onDispose { onBackHandlerChange(null) }
        }

        // The pickers above the grid, or a replay's header while one is open.
        val header: @Composable () -> Unit = {
            if (activePoint != null) {
                PointRouteBar(
                    view = activePoint,
                    onExit = viewModel::exitPointView,
                    onSave = { savePointFromView = true }
                )
            } else if (activeRoute != null) {
                RouteReplayBar(
                    route = activeRoute,
                    onSelectCharacter = viewModel::setRouteCharacter,
                    onExit = viewModel::exitRouteView,
                    onApply = {
                        // A route carrying several paths asks how much of it to take before the
                        // overwrite warning, so the warning can name what is actually at stake.
                        if (activeRoute.availableCharacters.size > 1) {
                            showRouteApplyScope = true
                        } else {
                            pendingConfirm = PendingConfirm.ApplyRoute(RouteApplyScope.ALL_CHARACTERS)
                        }
                    }
                )
            } else {
                SelectorBar(
                    gridType = state.gridType,
                    onGridTypeChange = viewModel::setGridType,
                    onOpenStatus = { showStatusSheet = true },
                    hasEdits = state.hasEdits,
                    characterHasPath = state.characterHasPath,
                    characterName = state.character.displayName,
                    onRevertEdits = { pendingConfirm = PendingConfirm.RevertEdits },
                    onClearPath = { showClearPathDialog = true },
                    anyCharacterHasPath = hasAnyPath,
                    onClearAllPaths = { pendingConfirm = PendingConfirm.ClearAllPaths },
                    canActivateAll = state.gridAvailable && !state.isLoading,
                    onActivateAll = { pendingConfirm = PendingConfirm.ActivateAll },
                    canShare = state.hasAnythingToShare,
                    onShareBuild = { showShareDialog = true },
                    onImportBuild = { showImportDialog = true },
                    onOpenRoutes = { showRoutesSheet = true },
                    canSaveRoute = state.hasAnythingToShare,
                    onSaveRoute = { showSaveRouteDialog = true },
                    onOpenPointRoutes = { showPointRoutesSheet = true },
                    compact = sidePanel
                )
                CharacterRow(selected = state.character, onSelect = viewModel::setCharacter)
            }
        }

        val grid: @Composable (Modifier) -> Unit = { gridModifier ->
            Box(modifier = gridModifier) {
                    when {
                        !state.gridType.isAvailable -> ExpertPlaceholder(
                            onShowStandard = { viewModel.setGridType(GridType.STANDARD) }
                        )
                        state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        // Same for a point-to-point route opened on the other grid.
                        activePoint != null && state.gridType != activePoint.gridType ->
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        activePoint != null -> GridCanvas(
                            grid = state.grid,
                            gridType = state.gridType,
                            savedViews = savedGridViews,
                            resetSignal = resetSignal,
                            onCanResetChange = { canResetView = it },
                            overrides = state.overrides,
                            // The live path with the walked part of this one on top, so the route is seen
                            // against where the character already is.
                            activated = state.activated + activePoint.walked,
                            characterColor = activePoint.character.activationColor(),
                            selectedId = selectedNodeId,
                            tapActivates = false,
                            readOnly = true,
                            orderLabels = activePoint.orderLabels,
                            focusNodeId = focusTarget,
                            focusSignal = focusSignal,
                            homeNodeId = activePoint.currentNodeId,
                            plannedPath = activePoint.remaining,
                            plannedEnds = listOf(activePoint.path.nodeIds.first(), activePoint.path.nodeIds.last()),
                            plannedLocks = activePoint.locksAhead,
                            viewKey = pointViewKey(state.gridType),
                            icons = sphereIcons,
                            textMeasurer = textMeasurer,
                            labelCache = labelCache,
                            labelStyle = labelStyle,
                            onActivate = {},
                            onDetails = { selectedNodeId = it },
                            modifier = Modifier.fillMaxSize()
                        )
                        // Entering a route on a different grid: wait for that grid to load before overlaying
                        // the route, so live progress never flashes under the replay for a frame.
                        activeRoute != null && state.gridType != activeRoute.gridType ->
                            CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                        activeRoute != null -> GridCanvas(
                            grid = state.grid,
                            gridType = state.gridType,
                            savedViews = savedGridViews,
                            resetSignal = resetSignal,
                            onCanResetChange = { canResetView = it },
                            overrides = activeRoute.overrides,
                            activated = activeRoute.activated,
                            characterColor = activeRoute.character.activationColor(),
                            selectedId = selectedNodeId,
                            tapActivates = false,
                            readOnly = true,
                            orderLabels = activeRoute.orderLabels,
                            focusNodeId = focusTarget,
                            focusSignal = focusSignal,
                            viewKey = routeViewKey(state.gridType),
                            icons = sphereIcons,
                            textMeasurer = textMeasurer,
                            labelCache = labelCache,
                            labelStyle = labelStyle,
                            onActivate = {},
                            onDetails = { selectedNodeId = it },
                            modifier = Modifier.fillMaxSize()
                        )
                        else -> GridCanvas(
                            grid = state.grid,
                            gridType = state.gridType,
                            savedViews = savedGridViews,
                            resetSignal = resetSignal,
                            onCanResetChange = { canResetView = it },
                            overrides = state.overrides,
                            activated = state.activated,
                            characterColor = state.character.activationColor(),
                            selectedId = selectedNodeId,
                            tapActivates = state.tapActivates,
                            focusNodeId = focusTarget,
                            focusSignal = focusSignal,
                            homeNodeId = state.homeNodeId,
                            plannedPath = pathPlan?.path?.nodeIds.orEmpty(),
                            plannedEnds = listOfNotNull(pathPlan?.fromId, pathPlan?.request?.toId),
                            plannedLocks = pathPlan?.lockIds.orEmpty(),
                            onPickDestination = if (pathPlan?.tapPicksDestination == true) {
                                { id -> nodesById[id]?.let(viewModel::planPathTo) }
                            } else {
                                null
                            },
                            revealNodeId = revealTarget,
                            revealSignal = revealSignal,
                            viewKey = gridViewKey(state.gridType, state.character),
                            icons = sphereIcons,
                            textMeasurer = textMeasurer,
                            labelCache = labelCache,
                            labelStyle = labelStyle,
                            onActivate = { id -> nodesById[id]?.let(viewModel::toggleActivation) },
                            onDetails = { selectedNodeId = it },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    // Actions stacked bottom-right: save the current work as a route, go back to this
                    // character, and zoom out to the whole grid. Each appears only when it applies, so the
                    // stack shows just the buttons that currently do something.
                    val gridShown = state.gridAvailable && !state.isLoading
                    val homeNodeId = state.homeNodeId
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp),
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // What each node's colour and icon means. Kept off screen until asked for, so
                        // the grid gets the room a permanent legend row would take.
                        FilledTonalIconButton(onClick = { showLegend = true }) {
                            Icon(imageVector = Icons.Filled.Category, contentDescription = "Legend")
                        }
                        // Save the current work as a route - the same action as the overflow menu's "Save
                        // current as route". Hidden during a replay, when there is nothing built to save,
                        // and beside the side panel, whose own Save as route button takes its place.
                        if (!sidePanel && activeRoute == null && activePoint == null && gridShown &&
                            state.hasAnythingToShare
                        ) {
                            FilledTonalIconButton(onClick = { showSaveRouteDialog = true }) {
                                Icon(
                                    imageVector = Icons.Filled.Save,
                                    contentDescription = "Save current work as a route"
                                )
                            }
                        }
                        // Back to where this character is: the node they last activated on this grid, or - with
                        // no path here yet - where the game starts them. Hidden during a route replay, where
                        // the live path is not what is on screen and the replay bar drives the view instead.
                        if (activeRoute == null && activePoint == null && gridShown && homeNodeId != null) {
                            FilledTonalIconButton(
                                onClick = {
                                    focusTarget = homeNodeId
                                    focusSignal++
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.MyLocation,
                                    contentDescription = if (state.lastActivatedNodeId != null) {
                                        "Go to ${state.character.displayName}'s last activated node"
                                    } else {
                                        "Go to ${state.character.displayName}'s starting position"
                                    }
                                )
                            }
                        }
                        // Reset view: only once the view has been moved off the default fit.
                        if (canResetView && gridShown) {
                            FilledTonalIconButton(onClick = { resetSignal++ }) {
                                Icon(
                                    imageVector = Icons.Filled.CenterFocusStrong,
                                    contentDescription = "Reset view to fit the whole grid"
                                )
                            }
                        }
                    }
            }
        }

        // The bars under the grid: a replay's step controls, or the planned path.
        val footer: @Composable () -> Unit = {
            if (activeRoute != null) {
                // A short caption for the step just reached, so an edit reads as clearly as an activation.
                val stepText = activeRoute.currentStep?.let { step ->
                    when (step) {
                        is RouteStep.Edit ->
                            if (step.content is NodeContent.Empty) "Cleared node" else "Set to ${step.content.label()}"
                        is RouteStep.Activate -> {
                            val original = nodesById[step.nodeId]?.original ?: NodeContent.Empty
                            val content = activeRoute.contentAt(step.nodeId, original)
                            if (content is NodeContent.Empty) "Activated blank node" else "Activated ${content.label()}"
                        }
                    }
                }
                RouteStepBar(
                    route = activeRoute,
                    currentStepText = stepText,
                    onStep = { newIndex ->
                        val clamped = newIndex.coerceIn(0, activeRoute.stepCount)
                        viewModel.setRouteStep(clamped)
                        // Focus the node this step lands on; step 0 has none, so the view stays put.
                        focusTarget = activeRoute.steps.getOrNull(clamped - 1)?.nodeId
                        focusSignal++
                    }
                )
            }

            if (activePoint != null) {
                val reached = nodesById[activePoint.currentNodeId]
                val caption = when {
                    reached == null -> null
                    activePoint.stepIndex == 0 -> "Start: ${state.current(reached).endpointLabel()}"
                    else -> pointStepCaption(
                        content = state.current(reached),
                        alreadyActivated = state.isActivated(reached.id)
                    )
                }
                StepBar(
                    stepIndex = activePoint.stepIndex,
                    stepCount = activePoint.stepCount,
                    emptyText = "This path has no steps.",
                    currentStepText = caption,
                    onStep = { newIndex ->
                        val clamped = newIndex.coerceIn(0, activePoint.stepCount)
                        viewModel.setPointStep(clamped)
                        focusTarget = activePoint.path.nodeIds.getOrNull(clamped)
                        focusSignal++
                    }
                )
            }

            // The path planner works on live progress only, so it steps aside during either replay.
            val plan = pathPlan
            if (activeRoute == null && activePoint == null && plan != null) {
                // The side panel puts its own divider between the bar and the pickers.
                if (!sidePanel) HorizontalDivider()
                PathPlanBar(
                    plan = plan,
                    characterName = state.character.displayName,
                    fromLabel = plan.fromId?.let { nodesById[it] }?.let { state.current(it).endpointLabel() },
                    toLabel = plan.request.toId?.let { nodesById[it] }?.let { state.current(it).endpointLabel() },
                    tapActivates = state.tapActivates,
                    onModeChange = viewModel::setPathMode,
                    onStartFromCharacter = viewModel::planPathFromCharacter,
                    onStepThrough = viewModel::stepThroughPlannedPath,
                    onSave = { savePointFromView = false },
                    onClose = viewModel::clearPath
                )
            }
        }

        if (sidePanel) {
            // While a path is planned it is what the player is working on, so its bar leads the panel
            // and the pickers follow. A replay keeps its header on top, above its step controls.
            val planFirst = activeRoute == null && activePoint == null && pathPlan != null
            val panelScroll = rememberScrollState()
            LaunchedEffect(planFirst, selectedNodeId) { panelScroll.scrollTo(0) }
            // Collected only while the panel is up, so the totals are computed only when shown.
            val status by viewModel.characterStatus.collectAsStateWithLifecycle()
            // The panel's swatches get their own painters, for the same reason as the legend's.
            val panelIcons = rememberSphereIcons()
            // Below the pickers on live progress: the character's totals, then the route and build
            // actions. A replay shows someone else's progress, so it leaves these out.
            val panelExtras: @Composable () -> Unit = {
                HorizontalDivider()
                status?.let {
                    PanelStatusSummary(status = it, icons = panelIcons)
                    HorizontalDivider()
                }
                PanelShortcuts(
                    canSaveRoute = state.hasAnythingToShare,
                    canShare = state.hasAnythingToShare,
                    onOpenRoutes = { showRoutesSheet = true },
                    onOpenPointRoutes = { showPointRoutesSheet = true },
                    onSaveRoute = { showSaveRouteDialog = true },
                    onShareBuild = { showShareDialog = true }
                )
            }
            Row(modifier = Modifier.fillMaxSize()) {
                grid(Modifier.weight(1f).fillMaxHeight())
                VerticalDivider()
                Column(modifier = Modifier.width(SIDE_PANEL_WIDTH).fillMaxHeight()) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(panelScroll)
                    ) {
                        if (selected != null) {
                            NodePanelHeader(onClose = { selectedNodeId = null })
                            nodeDetails(selected)
                        } else if (planFirst) {
                            footer()
                            HorizontalDivider()
                            header()
                            panelExtras()
                        } else {
                            header()
                            if (replaying) {
                                HorizontalDivider()
                                footer()
                            } else {
                                panelExtras()
                            }
                        }
                    }
                    MoreBelowBar(panelScroll)
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                header()
                HorizontalDivider()
                grid(Modifier.fillMaxWidth().weight(1f))
                // Capped and scrollable, so a tall bar can never squeeze the grid out entirely.
                Column(
                    modifier = Modifier
                        .heightIn(max = windowHeight * FOOTER_MAX_FRACTION)
                        .verticalScroll(rememberScrollState())
                ) {
                    footer()
                }
            }
        }

        if (selected != null && !sidePanel) {
            val sheetState = rememberModalBottomSheetState()
            ModalBottomSheet(
                onDismissRequest = { selectedNodeId = null },
                sheetState = sheetState
            ) {
                nodeDetails(selected)
            }
        }
    }

    if (showLegend) {
        LegendDialog(icons = legendIcons, onDismiss = { showLegend = false })
    }

    val editing = editingNodeId?.let { nodesById[it] }
    if (editing != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { editingNodeId = null },
            sheetState = sheetState
        ) {
            NodeEditor(
                node = editing,
                current = state.current(editing),
                abilities = state.grid.abilities,
                fullCatalog = state.fullNodeEditor,
                onApply = { content ->
                    viewModel.setContent(editing, content)
                    editingNodeId = null
                }
            )
        }
    }

    if (showShareDialog) {
        ShareScopeDialog(
            characterName = state.character.displayName,
            onDismiss = { showShareDialog = false },
            onPick = { scope ->
                showShareDialog = false
                viewModel.exportBuild(scope)
            }
        )
    }

    if (showImportDialog) {
        ImportBuildDialog(
            onDismiss = { showImportDialog = false },
            onImport = viewModel::importBuild
        )
    }

    if (showStatusSheet) {
        // Collected here rather than at the top of the screen so the totals are only recomputed
        // while the sheet is actually open.
        val status by viewModel.characterStatus.collectAsStateWithLifecycle()
        CharacterStatusSheet(
            status = status,
            gridLabel = state.gridType.label,
            onSelectCharacter = viewModel::setCharacter,
            onSelectAbility = { name, family ->
                // Close the sheet and ease the grid onto that ability's node. If an edit has taken
                // the ability off the grid entirely there is nowhere to go, so the sheet stays open
                // rather than dismissing to an unchanged view.
                viewModel.nodeForAbility(name, family)?.let { nodeId ->
                    focusTarget = nodeId
                    focusSignal++
                    showStatusSheet = false
                }
            },
            onDismiss = { showStatusSheet = false }
        )
    }

    if (showRoutesSheet) {
        RoutesSheet(
            routes = routes,
            onDismiss = { showRoutesSheet = false },
            onView = { id ->
                showRoutesSheet = false
                viewModel.enterRouteView(id)
            },
            onShare = viewModel::shareRoute,
            onRename = { routeToRenameId = it.id },
            onDelete = { route -> pendingConfirm = PendingConfirm.DeleteRoute(route.id) },
            onDeleteAll = { pendingConfirm = PendingConfirm.DeleteAllRoutes },
            onImportRoute = { showImportRouteDialog = true }
        )
    }

    if (showSaveRouteDialog) {
        // Offer "Update" only when the loaded route is for the grid on screen; a route captures one
        // grid, so saving an Expert grid over a Standard route would silently change its type.
        val updatableRoute = loadedRoute?.takeIf { it.gridType == state.gridType }
        SaveRouteDialog(
            characterName = state.character.displayName,
            updatableRouteName = updatableRoute?.name,
            // Work spanning more than one character defaults to saving every path.
            defaultAllPaths = charactersOnGrid.size > 1,
            onDismiss = { showSaveRouteDialog = false },
            onSave = { name, scope ->
                showSaveRouteDialog = false
                viewModel.saveCurrentAsRoute(name, scope)
            },
            onUpdate = { scope ->
                showSaveRouteDialog = false
                updatableRoute?.let { viewModel.updateRoute(it.id, scope) }
            }
        )
    }

    if (showImportRouteDialog) {
        ImportRouteDialog(
            onDismiss = { showImportRouteDialog = false },
            onImport = { name, code ->
                showImportRouteDialog = false
                viewModel.importRouteToLibrary(name, code)
            }
        )
    }

    if (showRouteApplyScope && activeRoute != null) {
        RouteApplyScopeDialog(
            route = activeRoute,
            onDismiss = { showRouteApplyScope = false },
            onPick = { scope ->
                showRouteApplyScope = false
                pendingConfirm = PendingConfirm.ApplyRoute(scope)
            }
        )
    }

    if (showClearPathDialog) {
        ClearPathDialog(
            characterName = state.character.displayName,
            gridType = state.gridType,
            // The path spans both grids, so split it to show what each choice would clear.
            nodesOnThisGrid = state.activated.count { it in state.grid.nodeIds },
            nodesOnBothGrids = state.activated.size,
            onDismiss = { showClearPathDialog = false },
            onConfirm = { gridType ->
                showClearPathDialog = false
                viewModel.clearCharacterPath(gridType)
            }
        )
    }

    if (showPointRoutesSheet) {
        PointRoutesSheet(
            routes = pointRoutes,
            onDismiss = { showPointRoutesSheet = false },
            onView = { id ->
                showPointRoutesSheet = false
                viewModel.viewPointRoute(id)
            },
            onRename = { pointRouteToRenameId = it.id },
            onDelete = { route -> pendingConfirm = PendingConfirm.DeletePointRoute(route.id) },
            tapActivates = state.tapActivates
        )
    }

    savePointFromView?.let { fromView ->
        val plan = pathPlan
        val suggested = if (fromView) {
            activePoint?.let { pointRouteName(it.character.displayName, it.path, nodesById, state) }
        } else {
            plan?.path?.let { pointRouteName(state.character.displayName, it, nodesById, state) }
        }
        SavePointRouteDialog(
            suggestedName = suggested.orEmpty(),
            onDismiss = { savePointFromView = null },
            onSave = { name ->
                savePointFromView = null
                if (fromView) viewModel.saveViewedPointRoute(name) else viewModel.savePlannedPath(name)
            }
        )
    }

    // Looked up rather than held, so it waits for the library to load again after a rotation.
    pointRouteToRenameId?.let { id -> pointRoutes.firstOrNull { it.id == id } }?.let { route ->
        RenameRouteDialog(
            currentName = route.name,
            onDismiss = { pointRouteToRenameId = null },
            onRename = { name ->
                viewModel.renamePointRoute(route.id, name)
                pointRouteToRenameId = null
            }
        )
    }

    routeToRenameId?.let { id -> routes.firstOrNull { it.id == id } }?.let { route ->
        RenameRouteDialog(
            currentName = route.name,
            onDismiss = { routeToRenameId = null },
            onRename = { name ->
                viewModel.renameRoute(route.id, name)
                routeToRenameId = null
            }
        )
    }

    // The open confirmation, rebuilt from what was asked for. One that names a route waits for the
    // library to load after a rotation, rather than showing with nothing to name.
    val confirm: ConfirmAction? = when (val pending = pendingConfirm) {
        null -> null
        PendingConfirm.RevertEdits -> ConfirmAction(
            title = "Revert all edits?",
            message = "Every node's content goes back to vanilla on both grids. Opened locks close " +
                "again and come off any path that ran through them. This can't be undone.",
            confirmLabel = "Revert all",
            onConfirm = viewModel::revertEdits
        )
        PendingConfirm.ClearAllPaths -> ConfirmAction(
            title = "Clear all paths?",
            message = "Every character's activated path on both grids will be cleared. Grid edits are " +
                "kept. This can't be undone.",
            confirmLabel = "Clear all paths",
            onConfirm = viewModel::clearAllPaths
        )
        PendingConfirm.ActivateAll -> ConfirmAction(
            title = "Activate everything for ${state.character.displayName}?",
            message = "Every attribute and ability node on the ${state.gridType.label} grid joins " +
                "${state.character.displayName}'s path, so Character Status shows their totals with " +
                "the whole grid taken. Locks and blank nodes are left alone. The path they have now " +
                "can't be brought back afterwards - only cleared and rebuilt.",
            confirmLabel = "Activate all",
            onConfirm = viewModel::activateAllContentNodes
        )
        PendingConfirm.DeleteAllRoutes -> routes.size.takeIf { it > 0 }?.let { count ->
            ConfirmAction(
                title = "Delete all saved routes?",
                message = "This removes all $count saved ${if (count == 1) "route" else "routes"} from " +
                    "your library. This can't be undone.",
                confirmLabel = "Delete all",
                onConfirm = { viewModel.clearAllRoutes() }
            )
        }
        is PendingConfirm.ApplyRoute -> activeRoute?.let { route ->
            applyRouteConfirm(route, pending.scope) { viewModel.applyRouteToProgress(pending.scope) }
        }
        is PendingConfirm.DeleteRoute -> routes.firstOrNull { it.id == pending.id }?.let { route ->
            ConfirmAction(
                title = "Delete \"${route.name}\"?",
                message = "This removes the saved route from your library. This can't be undone.",
                confirmLabel = "Delete",
                onConfirm = { viewModel.deleteRoute(route.id) }
            )
        }
        is PendingConfirm.DeletePointRoute -> pointRoutes.firstOrNull { it.id == pending.id }?.let { route ->
            ConfirmAction(
                title = "Delete \"${route.name}\"?",
                message = "This removes the point-to-point route from your library. This can't be undone.",
                confirmLabel = "Delete",
                onConfirm = { viewModel.deletePointRoute(route.id) }
            )
        }
    }

    confirm?.let { action ->
        AlertDialog(
            onDismissRequest = { pendingConfirm = null },
            title = { Text(action.title) },
            text = { ScrollingDialogBody { Text(action.message) } },
            confirmButton = {
                TextButton(
                    onClick = {
                        action.onConfirm()
                        pendingConfirm = null
                    }
                ) {
                    Text(action.confirmLabel, color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingConfirm = null }) { Text("Cancel") }
            }
        )
    }
}

/**
 * The grid picker and the character status button on the left, an overflow menu of destructive
 * actions on the right. The two buttons share a scrolling strip so a narrow screen slides them
 * rather than squashing their labels. In the side panel they split one row between them instead.
 */
@Composable
private fun SelectorBar(
    gridType: GridType,
    onGridTypeChange: (GridType) -> Unit,
    onOpenStatus: () -> Unit,
    hasEdits: Boolean,
    characterHasPath: Boolean,
    characterName: String,
    onRevertEdits: () -> Unit,
    onClearPath: () -> Unit,
    anyCharacterHasPath: Boolean,
    onClearAllPaths: () -> Unit,
    canActivateAll: Boolean,
    onActivateAll: () -> Unit,
    canShare: Boolean,
    onShareBuild: () -> Unit,
    onImportBuild: () -> Unit,
    onOpenRoutes: () -> Unit,
    canSaveRoute: Boolean,
    onSaveRoute: () -> Unit,
    onOpenPointRoutes: () -> Unit,
    /** Fits both buttons on one row with smaller labels, for the narrow side panel. */
    compact: Boolean = false
) {
    var gridMenu by remember { mutableStateOf(false) }
    var overflow by remember { mutableStateOf(false) }

    // In the side panel both buttons share one row: each takes half of it, with a smaller label and
    // tighter padding, so neither has to wrap onto a line of its own.
    // A button's own label style is labelLarge; it is named here because this is read outside the
    // button, where the ambient text style would be the larger body style.
    val labelStyle = if (compact) MaterialTheme.typography.labelMedium else MaterialTheme.typography.labelLarge
    val buttonPadding = if (compact) {
        PaddingValues(horizontal = 10.dp, vertical = 8.dp)
    } else {
        ButtonDefaults.ContentPadding
    }

    val gridButton: @Composable (Modifier) -> Unit = { buttonModifier ->
        Box(modifier = buttonModifier) {
            OutlinedButton(
                onClick = { gridMenu = true },
                contentPadding = buttonPadding,
                modifier = if (compact) Modifier.fillMaxWidth() else Modifier
            ) {
                Text(
                    "${gridType.label} Grid",
                    style = labelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // Only in the panel, where the button has a set width to share with the arrow. In
                    // portrait's scrolling strip there is no set width, and a weight would squeeze the
                    // label to nothing.
                    modifier = if (compact) Modifier.weight(1f, fill = false) else Modifier
                )
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = gridMenu, onDismissRequest = { gridMenu = false }) {
                GridType.entries.forEach { type ->
                    DropdownMenuItem(
                        text = {
                            Text(if (type.isAvailable) type.label else "${type.label} (coming soon)")
                        },
                        onClick = {
                            onGridTypeChange(type)
                            gridMenu = false
                        }
                    )
                }
            }
        }
    }

    val statusButton: @Composable (Modifier) -> Unit = { buttonModifier ->
        OutlinedButton(onClick = onOpenStatus, contentPadding = buttonPadding, modifier = buttonModifier) {
            Icon(
                imageVector = Icons.Filled.BarChart,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 16.dp else 18.dp)
            )
            Spacer(Modifier.width(if (compact) 4.dp else 6.dp))
            Text(
                "Character Status",
                style = labelStyle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 12.dp, end = 4.dp, top = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (compact) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                gridButton(Modifier.weight(1f))
                statusButton(Modifier.weight(1f))
            }
        } else {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                gridButton(Modifier)
                statusButton(Modifier)
            }
        }

        Box {
            IconButton(onClick = { overflow = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "More actions")
            }
            DropdownMenu(expanded = overflow, onDismissRequest = { overflow = false }) {
                DropdownMenuItem(
                    text = { Text("Share build") },
                    enabled = canShare,
                    onClick = {
                        overflow = false
                        onShareBuild()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Import build") },
                    onClick = {
                        overflow = false
                        onImportBuild()
                    }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Routes") },
                    onClick = {
                        overflow = false
                        onOpenRoutes()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Save current as route") },
                    enabled = canSaveRoute,
                    onClick = {
                        overflow = false
                        onSaveRoute()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Point-to-Point Routes") },
                    onClick = {
                        overflow = false
                        onOpenPointRoutes()
                    }
                )
                HorizontalDivider()
                DropdownMenuItem(
                    text = { Text("Activate all attribute and ability nodes") },
                    enabled = canActivateAll,
                    onClick = {
                        overflow = false
                        onActivateAll()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Revert all edits") },
                    enabled = hasEdits,
                    onClick = {
                        overflow = false
                        onRevertEdits()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Clear $characterName's path") },
                    enabled = characterHasPath,
                    onClick = {
                        overflow = false
                        onClearPath()
                    }
                )
                DropdownMenuItem(
                    text = { Text("Clear all paths") },
                    enabled = anyCharacterHasPath,
                    onClick = {
                        overflow = false
                        onClearAllPaths()
                    }
                )
            }
        }
    }
}

/**
 * Asks how much of a multi-character route to adopt, ahead of the overwrite warning. Taking just the
 * character on screen is the safe answer, so it leads.
 */
@Composable
private fun RouteApplyScopeDialog(
    route: RouteViewState,
    onDismiss: () -> Unit,
    onPick: (RouteApplyScope) -> Unit
) {
    val count = route.availableCharacters.size
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Apply which paths?") },
        text = {
            ScrollingDialogBody {
                Text(
                    "\"${route.name}\" carries paths for $count characters. Choose how much of it to " +
                        "make your own:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                listOf(
                    RouteApplyScope.VIEWED_CHARACTER to
                        "${route.character.displayName}'s path only",
                    RouteApplyScope.ALL_CHARACTERS to "All $count characters' paths"
                ).forEach { (scope, label) ->
                    Text(
                        text = label,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onPick(scope) }
                            .padding(vertical = 14.dp)
                    )
                    HorizontalDivider()
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/**
 * Confirms clearing one character's path, and asks which grid it should come off: the one in view or
 * both. The grid in view leads as the narrower choice, unless the character has nothing there - then
 * that option is disabled and both grids is preselected, since it is the only one that does anything.
 * [onConfirm] gets the grid to clear, or null for both.
 */
@Composable
private fun ClearPathDialog(
    characterName: String,
    gridType: GridType,
    nodesOnThisGrid: Int,
    nodesOnBothGrids: Int,
    onDismiss: () -> Unit,
    onConfirm: (GridType?) -> Unit
) {
    val canClearThisGrid = nodesOnThisGrid > 0
    var bothGrids by rememberSaveable { mutableStateOf(!canClearThisGrid) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clear $characterName's path?") },
        text = {
            ScrollingDialogBody {
                Text(
                    "Grid edits and other characters' paths are kept. This can't be undone.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                Column(modifier = Modifier.selectableGroup()) {
                    ClearPathOption(
                        label = "${gridType.label} grid only",
                        detail = nodeCount(nodesOnThisGrid),
                        selected = !bothGrids,
                        enabled = canClearThisGrid,
                        onClick = { bothGrids = false }
                    )
                    ClearPathOption(
                        label = "Both grids",
                        detail = nodeCount(nodesOnBothGrids),
                        selected = bothGrids,
                        enabled = true,
                        onClick = { bothGrids = true }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(if (bothGrids) null else gridType) }) {
                Text("Clear path", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/** One grid choice in [ClearPathDialog], with how many nodes it would clear. */
@Composable
private fun ClearPathOption(
    label: String,
    detail: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RADIO_ROW_MIN_HEIGHT)
            .selectable(selected = selected, enabled = enabled, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, enabled = enabled, onClick = null)
        Spacer(Modifier.size(12.dp))
        Column {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                }
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun nodeCount(count: Int): String = if (count == 1) "1 node" else "$count nodes"

/** The overwrite warning, worded for how much of the route is about to be adopted. */
private fun applyRouteConfirm(
    route: RouteViewState,
    scope: RouteApplyScope,
    onConfirm: () -> Unit
): ConfirmAction {
    val viewedOnly = scope == RouteApplyScope.VIEWED_CHARACTER
    val paths = when {
        viewedOnly -> "${route.character.displayName}'s path"
        route.availableCharacters.size > 1 ->
            "the paths of all ${route.availableCharacters.size} characters in the route"
        else -> "the route's character paths"
    }
    val untouched = if (viewedOnly) " Every other character's path is left alone." else ""
    return ConfirmAction(
        title = "Make this your live progress?",
        message = "This overwrites your ${route.gridType.label} grid edits and $paths on it with " +
            "\"${route.name}\".$untouched The other grid is left alone. This can't be undone.",
        confirmLabel = "Overwrite",
        onConfirm = onConfirm
    )
}

/** Lets the player choose how much of their work a shared build code should carry. */
@Composable
private fun ShareScopeDialog(
    characterName: String,
    onDismiss: () -> Unit,
    onPick: (BuildScope) -> Unit
) {
    TwoPaneAlertDialog(
        onDismissRequest = onDismiss,
        title = "Share build",
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
        stackedGap = 8.dp,
        first = {
            Text(
                "A build code copies to your clipboard and opens the share sheet. Choose what to " +
                    "include:",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        second = {
            BuildScope.entries.forEach { scope ->
                Text(
                    text = scope.shareLabel(characterName),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(scope) }
                        .padding(vertical = 14.dp)
                )
                HorizontalDivider()
            }
        }
    )
}

/** Pastes a build code and imports it, warning first that it replaces the current edits/paths. */
@Composable
private fun ImportBuildDialog(
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    var code by rememberSaveable { mutableStateOf("") }
    TwoPaneAlertDialog(
        onDismissRequest = onDismiss,
        title = "Import build",
        first = {
            Text(
                "Paste a build code to import it. Importing replaces this grid's edits and any " +
                    "character paths the code includes - this can't be undone. The other " +
                    "grid is left alone.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        second = {
            androidx.compose.material3.OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Build code") },
                minLines = 3,
                maxLines = 6
            )
        },
        confirmButton = {
            TextButton(
                enabled = code.isNotBlank(),
                onClick = { onImport(code.trim()) }
            ) {
                Text("Import")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

/** The scope label with the current character's name filled in, for the share dialog. */
private fun BuildScope.shareLabel(characterName: String): String = when (this) {
    BuildScope.EDITS_AND_CURRENT -> "Edits + $characterName's path"
    BuildScope.EDITS_AND_ALL -> "Edits + all characters' paths"
    BuildScope.CURRENT_PATH -> "$characterName's path only"
    BuildScope.EDITS_ONLY -> "Grid edits only"
}

/** A short, human summary of what an import applied, for the confirmation toast. */
private fun SphereGridRepository.ImportSummary.message(): String {
    val parts = buildList {
        editCount?.let { add(if (it == 1) "1 grid edit" else "$it grid edits") }
        pathCounts?.let { counts ->
            val named = counts.entries.filter { it.value > 0 }
            when {
                named.isEmpty() -> add("no character paths")
                named.size == 1 -> add("${named.first().key.displayName}'s path")
                else -> add("${named.size} character paths")
            }
        }
    }
    return if (parts.isEmpty()) "Nothing to import." else "Imported ${parts.joinToString(" and ")}."
}

@Composable
private fun ExpertPlaceholder(onShowStandard: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "The Expert Sphere Grid isn't available yet.",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(12.dp))
        OutlinedButton(onClick = onShowStandard) { Text("Show Standard grid") }
    }
}

/** The top of the side panel while it shows a node: a label and a way back to the panel's controls. */
@Composable
private fun NodePanelHeader(onClose: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 4.dp, top = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "Node",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        IconButton(onClick = onClose) {
            Icon(
                Icons.Filled.Close,
                contentDescription = "Close node",
                tint = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

/** Node details: activate for the current character, see vanilla vs current content, and edit it. */
@Composable
private fun NodeDetail(
    node: SphereGridNode,
    current: NodeContent,
    characterName: String,
    isActivated: Boolean,
    /** False for a node the player may not rewrite - an ability node with the full editor off. */
    canEdit: Boolean,
    onToggleActivation: () -> Unit,
    onEdit: () -> Unit,
    onRevert: () -> Unit,
    onPathTo: () -> Unit,
    onPathFrom: () -> Unit
) {
    val edited = current != node.original
    // A gate nobody has opened yet still holds its Lock content; opening it is a shared change, so it
    // gets an Unlock action rather than the per-character activation switch.
    val isLocked = current is NodeContent.Lock
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Text(text = current.kindLabel(), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.size(12.dp))

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (isLocked) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text("Locked gate", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Unlocking turns this into a blank node for every character. You can " +
                            "then write content onto it.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.size(10.dp))
                    OutlinedButton(onClick = onToggleActivation) { Text("Unlock (make blank)") }
                }
            } else {
                Row(
                    modifier = Modifier
                        .clickable(onClick = onToggleActivation)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Activated by $characterName",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = if (isActivated) "On this character's path" else "Not activated yet",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isActivated, onCheckedChange = { onToggleActivation() })
                }
            }
        }

        Spacer(Modifier.size(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ContentCard(heading = "Original", content = node.original, modifier = Modifier.weight(1f))
            ContentCard(
                heading = "Current",
                content = current,
                highlighted = edited,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.size(16.dp))
        Text(
            text = current.activationSentence(),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.size(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onPathTo, modifier = Modifier.weight(1f)) {
                Text("Path to here")
            }
            OutlinedButton(onClick = onPathFrom, modifier = Modifier.weight(1f)) {
                Text("Path from here")
            }
        }

        if (current.isEditable) {
            if (canEdit || edited) {
                Spacer(Modifier.size(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (canEdit) {
                        OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) {
                            Text("Edit content")
                        }
                    }
                    // Revert survives the setting being turned off, so a node written while the full
                    // editor was on is never stranded with content and no way back.
                    if (edited) {
                        TextButton(onClick = onRevert, modifier = Modifier.weight(1f)) {
                            Text("Revert to original")
                        }
                    }
                }
            }
            if (!canEdit) {
                Spacer(Modifier.size(12.dp))
                Text(
                    text = "Ability nodes can only be activated. Turn on \"$FULL_EDITOR_LABEL\" in " +
                        "Settings to rewrite them.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ContentCard(
    heading: String,
    content: NodeContent,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = if (highlighted) {
            androidx.compose.foundation.BorderStroke(2.dp, EditedAccent)
        } else {
            null
        }
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = heading,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(content.displayType.color(), CircleShape)
                        .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
                )
                Spacer(Modifier.width(8.dp))
                Text(text = content.label(), style = MaterialTheme.typography.titleMedium)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NodeEditor(
    node: SphereGridNode,
    current: NodeContent,
    abilities: List<com.safemode.safekeepingforffx.data.reference.GridAbility>,
    fullCatalog: Boolean,
    onApply: (NodeContent?) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    // Restricted to the max-stats spheres, abilities are off the table entirely, so the search box
    // and the whole list below it come off with them.
    val catalog = if (fullCatalog) AttributeCatalog else MaxStatAttributeCatalog
    val filtered = remember(query, abilities, fullCatalog) {
        if (!fullCatalog) return@remember emptyList()
        val needle = query.trim()
        if (needle.isEmpty()) abilities
        else abilities.filter { it.name.contains(needle, ignoreCase = true) }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 560.dp)
            .padding(horizontal = 20.dp)
    ) {
        item {
            Text("Edit content", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.size(4.dp))
            Text(
                text = "Currently: ${current.label()}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(
                    onClick = { onApply(NodeContent.Empty) },
                    label = { Text("Clear (Empty)") }
                )
                if (current != node.original) {
                    AssistChip(
                        onClick = { onApply(null) },
                        label = { Text("Revert to original") }
                    )
                }
            }
            Spacer(Modifier.size(16.dp))
            Text("Attributes", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.size(8.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                catalog.forEach { attr ->
                    FilterChip(
                        selected = current == attr,
                        onClick = { onApply(attr) },
                        label = { Text(attr.label()) },
                        leadingIcon = { ColorDot(attr.displayType.color()) }
                    )
                }
            }
            if (fullCatalog) {
                Spacer(Modifier.size(20.dp))
                Text("Abilities", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.size(8.dp))
                SearchBox(query = query, onQueryChange = { query = it })
                Spacer(Modifier.size(8.dp))
            } else {
                // Without this the short list looks like the whole editor, and there is nothing on
                // screen to say the abilities and smaller stat values are a setting away.
                Spacer(Modifier.size(12.dp))
                Text(
                    text = "Showing the spheres a max-stats plan uses. Turn on \"$FULL_EDITOR_LABEL\" " +
                        "in Settings for every attribute value and all 85 abilities.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(filtered, key = { "${it.family}_${it.name}" }) { ability ->
            val content = NodeContent.Ability(ability.name, ability.family)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onApply(content) }
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ColorDot(ability.family.color())
                Spacer(Modifier.width(12.dp))
                Text(text = ability.name, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.weight(1f))
                Text(
                    text = ability.family.attributeName(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            HorizontalDivider()
        }

        item { Spacer(Modifier.size(24.dp)) }
    }
}

@Composable
fun ColorDot(color: Color) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .background(color, CircleShape)
            .border(1.dp, Color.Black.copy(alpha = 0.25f), CircleShape)
    )
}

@Composable
private fun SearchBox(query: String, onQueryChange: (String) -> Unit) {
    androidx.compose.material3.OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        placeholder = { Text("Search abilities") }
    )
}

/** Header shown while replaying a saved route: its name, a way out, a character picker, and actions. */
@Composable
private fun RouteReplayBar(
    route: RouteViewState,
    onSelectCharacter: (GridCharacter) -> Unit,
    onExit: () -> Unit,
    onApply: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onExit) {
                Icon(Icons.Filled.Close, contentDescription = "Exit route view")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Viewing route",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(route.name, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
            // "Make this my live progress" as a direct button rather than an overflow menu.
            OutlinedButton(onClick = onApply) {
                Icon(
                    imageVector = Icons.Filled.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Make Live", maxLines = 1)
            }
        }
        if (route.availableCharacters.size > 1) {
            CharacterRow(
                selected = route.character,
                onSelect = onSelectCharacter,
                characters = route.availableCharacters
            )
        }
    }
}

/** The replay scrubber: step through the route one event at a time, or drag to any point. */
@Composable
private fun RouteStepBar(route: RouteViewState, currentStepText: String?, onStep: (Int) -> Unit) {
    StepBar(
        stepIndex = route.stepIndex,
        stepCount = route.stepCount,
        emptyText = "${route.character.displayName} has no steps in this route.",
        currentStepText = currentStepText,
        onStep = onStep
    )
}

/**
 * A step-by-step scrubber: first/previous/next/last buttons around a slider, under a "Step N of M"
 * line with a caption for the step just reached. Shared by route replay and point-to-point routes.
 */
@Composable
internal fun StepBar(
    stepIndex: Int,
    stepCount: Int,
    emptyText: String,
    currentStepText: String?,
    onStep: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        if (stepCount == 0) {
            Text(
                emptyText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Step ${stepIndex} of ${stepCount}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (currentStepText != null) {
                Text(
                    "  ·  $currentStepText",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = { onStep(0) },
                enabled = stepIndex > 0
            ) { Icon(Icons.Filled.FirstPage, contentDescription = "Jump to start") }
            IconButton(
                onClick = { onStep(stepIndex - 1) },
                enabled = stepIndex > 0
            ) { Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous step") }
            Slider(
                value = stepIndex.toFloat(),
                onValueChange = { onStep(it.roundToInt()) },
                valueRange = 0f..stepCount.toFloat(),
                steps = (stepCount - 1).coerceAtLeast(0),
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { onStep(stepIndex + 1) },
                enabled = stepIndex < stepCount
            ) { Icon(Icons.Filled.ChevronRight, contentDescription = "Next step") }
            IconButton(
                onClick = { onStep(stepCount) },
                enabled = stepIndex < stepCount
            ) { Icon(Icons.AutoMirrored.Filled.LastPage, contentDescription = "Jump to end") }
        }
    }
}

/** The saved routes library: view, share, rename or delete a route, or import a new one. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RoutesSheet(
    routes: List<SphereGridRepository.SavedRoute>,
    onDismiss: () -> Unit,
    onView: (Long) -> Unit,
    onShare: (Long) -> Unit,
    onRename: (SphereGridRepository.SavedRoute) -> Unit,
    onDelete: (SphereGridRepository.SavedRoute) -> Unit,
    onDeleteAll: () -> Unit,
    onImportRoute: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState()
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Saved routes",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                if (routes.isNotEmpty()) {
                    TextButton(onClick = onDeleteAll) {
                        Text("Delete all", color = MaterialTheme.colorScheme.error)
                    }
                }
                TextButton(onClick = onImportRoute) { Text("Import") }
            }
            Spacer(Modifier.size(8.dp))
            if (routes.isEmpty()) {
                Text(
                    "No saved routes yet. Use \"Save current as route\" to store your path in the " +
                        "order you took it, or import a route someone shared.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(routes, key = { it.id }) { route ->
                        RouteRow(
                            route = route,
                            onView = { onView(route.id) },
                            onShare = { onShare(route.id) },
                            onRename = { onRename(route) },
                            onDelete = { onDelete(route) }
                        )
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

/**
 * A saved route's last-updated stamp, e.g. "Sep 29, 2026 · 2:03 PM". Uses the platform's locale
 * formats so it reads naturally wherever the player is.
 */
internal fun formatRouteTimestamp(millis: Long): String {
    val date = Date(millis)
    val day = DateFormat.getDateInstance(DateFormat.MEDIUM).format(date)
    val time = DateFormat.getTimeInstance(DateFormat.SHORT).format(date)
    return "$day · $time"
}

/** One row in the routes library: tap to replay, overflow to share/rename/delete. */
@Composable
private fun RouteRow(
    route: SphereGridRepository.SavedRoute,
    onView: () -> Unit,
    onShare: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    val pathCount = route.pathCounts.values.count { it > 0 }
    val subtitle = buildList {
        add("${route.gridType.label} grid")
        if (route.editCount > 0) add(if (route.editCount == 1) "1 edit" else "${route.editCount} edits")
        if (pathCount > 0) add(if (pathCount == 1) "1 path" else "$pathCount paths")
    }.joinToString(" · ")

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onView)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(route.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "Updated ${formatRouteTimestamp(route.updatedAt)}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Box {
            IconButton(onClick = { menu = true }) {
                Icon(Icons.Filled.MoreVert, contentDescription = "Route actions")
            }
            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                DropdownMenuItem(
                    text = { Text("View") },
                    onClick = { menu = false; onView() }
                )
                DropdownMenuItem(
                    text = { Text("Share") },
                    onClick = { menu = false; onShare() }
                )
                DropdownMenuItem(
                    text = { Text("Rename") },
                    onClick = { menu = false; onRename() }
                )
                DropdownMenuItem(
                    text = { Text("Delete") },
                    onClick = { menu = false; onDelete() }
                )
            }
        }
    }
}

/**
 * Names the current work and picks how much of it to keep, then saves it as a route. When a route is
 * loaded ([updatableRouteName] non-null), it also offers to overwrite that route instead of adding a
 * new one; the scope picker below applies to whichever is chosen.
 */
@Composable
private fun SaveRouteDialog(
    characterName: String,
    updatableRouteName: String?,
    defaultAllPaths: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, BuildScope) -> Unit,
    onUpdate: (BuildScope) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    // Default the scope to all paths for multi-character work, otherwise just this character's.
    var scope by rememberSaveable(defaultAllPaths) {
        mutableStateOf(if (defaultAllPaths) BuildScope.EDITS_AND_ALL else BuildScope.EDITS_AND_CURRENT)
    }
    // Default to updating the loaded route, since that's the more likely intent once one is open.
    var updateExisting by rememberSaveable(updatableRouteName) { mutableStateOf(updatableRouteName != null) }
    TwoPaneAlertDialog(
        onDismissRequest = onDismiss,
        title = "Save route",
        // What to save as: update the loaded route or a new one, and the new one's name.
        first = {
            if (updatableRouteName != null) {
                Column(modifier = Modifier.selectableGroup()) {
                    RadioOption(
                        selected = updateExisting,
                        label = "Update \"$updatableRouteName\"",
                        onClick = { updateExisting = true }
                    )
                    RadioOption(
                        selected = !updateExisting,
                        label = "Save as a new route",
                        onClick = { updateExisting = false }
                    )
                }
            }
            if (!updateExisting) {
                if (updatableRouteName != null) Spacer(Modifier.size(12.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Route name") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        // What to include.
        second = {
            Text("Include:", style = MaterialTheme.typography.labelLarge)
            Column(modifier = Modifier.selectableGroup()) {
                BuildScope.entries.forEach { option ->
                    RadioOption(
                        selected = option == scope,
                        label = option.shareLabel(characterName),
                        onClick = { scope = option }
                    )
                }
            }
        },
        confirmButton = {
            if (updateExisting) {
                TextButton(onClick = { onUpdate(scope) }) { Text("Update") }
            } else {
                TextButton(enabled = name.isNotBlank(), onClick = { onSave(name.trim(), scope) }) {
                    Text("Save")
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * One choice in a dialog's radio list. The whole row is the single tap target, at least
 * [RADIO_ROW_MIN_HEIGHT] tall, so a tap anywhere on it picks this option and no other.
 */
@Composable
private fun RadioOption(selected: Boolean, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = RADIO_ROW_MIN_HEIGHT)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.size(12.dp))
        Text(label)
    }
}

/** Minimum height of a radio row in a dialog: a full-size tap target. */
private val RADIO_ROW_MIN_HEIGHT = 48.dp

/** Pastes a route code and adds it to the library, optionally under a chosen name. */
@Composable
private fun ImportRouteDialog(
    onDismiss: () -> Unit,
    onImport: (String, String) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    TwoPaneAlertDialog(
        onDismissRequest = onDismiss,
        title = "Import route",
        first = {
            Text(
                "Paste a route code to add it to your library. You can replay it without touching " +
                    "your own progress.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        second = {
            androidx.compose.material3.OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Name (optional)") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.size(8.dp))
            androidx.compose.material3.OutlinedTextField(
                value = code,
                onValueChange = { code = it },
                label = { Text("Route code") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(enabled = code.isNotBlank(), onClick = { onImport(name.trim(), code.trim()) }) {
                Text("Import")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Renames a saved route. */
@Composable
private fun RenameRouteDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    var name by rememberSaveable(currentName) { mutableStateOf(currentName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename route") },
        text = {
            androidx.compose.material3.OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                singleLine = true,
                label = { Text("Route name") },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(enabled = name.isNotBlank(), onClick = { onRename(name.trim()) }) {
                Text("Rename")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/** Read-only node inspection during replay: the route's content for a node and where it falls. */
@Composable
private fun RouteNodeDetail(
    node: SphereGridNode,
    current: NodeContent,
    /** Where the node falls in what is being replayed, already worded for the player. */
    description: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp)
    ) {
        Text(text = current.kindLabel(), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.size(12.dp))
        ContentCard(heading = "Content", content = current, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.size(16.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * A node's fallback content in a replay when the route hasn't (yet) edited it. Normally its vanilla
 * original - but a lock the route's path has already reached is by definition unlocked, so it shows
 * as a blank node instead of a lock. The database only keeps a node's final edit, so a lock that was
 * unlocked and then filled loses its "unlocked to blank" step; this infers it from the activation.
 */
private fun routeUnlockedOriginal(
    node: SphereGridNode,
    readOnly: Boolean,
    activated: Set<String>
): NodeContent =
    if (readOnly && node.original is NodeContent.Lock && node.id in activated) {
        NodeContent.Empty
    } else {
        node.original
    }

/** The pan/zoom canvas. Transform is screen = world * scale + offset. */
@Composable
private fun GridCanvas(
    grid: GridData,
    gridType: GridType,
    savedViews: MutableMap<String, GridView>,
    resetSignal: Int,
    onCanResetChange: (Boolean) -> Unit,
    overrides: Map<String, NodeContent>,
    activated: Set<String>,
    characterColor: Color,
    selectedId: String?,
    tapActivates: Boolean,
    icons: SphereIcons,
    textMeasurer: TextMeasurer,
    labelCache: MutableMap<String, TextLayoutResult>,
    labelStyle: TextStyle,
    onActivate: (String) -> Unit,
    onDetails: (String) -> Unit,
    modifier: Modifier = Modifier,
    /** Read-only replay: taps only open node details, never toggle activation. */
    readOnly: Boolean = false,
    /** Activation-order number to draw on each revealed node, for route replay. */
    orderLabels: Map<String, Int> = emptyMap(),
    /** The node to ease the view onto when [focusSignal] changes. */
    focusNodeId: String? = null,
    /** Bumped by the caller each time it wants the view to re-focus (one focus per request). */
    focusSignal: Int = 0,
    /**
     * The node to open on when [viewKey] has no remembered view yet - where the character left off,
     * or where they start. Null falls back to framing the whole grid.
     */
    homeNodeId: String? = null,
    /** A planned path to draw over the grid, in order from its start. Empty when none is planned. */
    plannedPath: List<String> = emptyList(),
    /** The planned path's chosen start and destination, ringed even before a path connects them. */
    plannedEnds: List<String> = emptyList(),
    /** Unopened locks on the planned path, ringed to show they need a key. */
    plannedLocks: Set<String> = emptySet(),
    /**
     * Called with the tapped node instead of activating it or opening its details, while the path
     * planner wants a destination. Null when a tap does its usual thing.
     */
    onPickDestination: ((String) -> Unit)? = null,
    /** A node to bring into view, without zooming, when [revealSignal] changes. */
    revealNodeId: String? = null,
    /** Bumped by the caller each time [revealNodeId] should be brought into view. */
    revealSignal: Int = 0,
    /** Which slot of [savedViews] this canvas owns: one view per grid and character. */
    viewKey: String
) {
    val bounds = grid.bounds
    val nodes = grid.nodes
    val edges = remember(grid) {
        val byId = nodes.associateBy { it.id }
        grid.edges.mapNotNull { e ->
            val a = byId[e.fromId]
            val b = byId[e.toId]
            if (a != null && b != null) EdgeSegment(a.id, b.id, a.x, a.y, b.x, b.y) else null
        }
    }
    // Blank nodes the character has walked through. They earn no activation rim - they gave nothing -
    // so the path is instead drawn on across them, which needs them identified before the draw pass.
    val blanksOnPath = remember(nodes, overrides, activated, readOnly) {
        nodes.mapNotNullTo(HashSet()) { node ->
            val content = overrides[node.id] ?: routeUnlockedOriginal(node, readOnly, activated)
            node.id.takeIf { it in activated && content is NodeContent.Empty }
        }
    }
    // Which side each node's label sits on, decided once from its connections so it points into the
    // emptiest direction instead of always downward onto whatever node is below it.
    val labelPlacement = remember(grid) {
        val byId = nodes.associateBy { it.id }
        val adjacency = HashMap<String, MutableList<SphereGridNode>>()
        grid.edges.forEach { e ->
            val a = byId[e.fromId]
            val b = byId[e.toId]
            if (a != null && b != null) {
                adjacency.getOrPut(a.id) { mutableListOf() }.add(b)
                adjacency.getOrPut(b.id) { mutableListOf() }.add(a)
            }
        }
        nodes.associate { it.id to labelPlacementFor(it, adjacency[it.id]) }
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var minScale by remember { mutableFloatStateOf(0.05f) }
    var maxScale by remember { mutableFloatStateOf(2f) }

    // The fit-and-centre transform for this grid in the current viewport: the whole grid framed with
    // a small margin, centred on its bounding box. Null until the canvas has been measured.
    val fitView: GridView? = if (
        canvasSize.width == 0 || canvasSize.height == 0 || bounds.width == 0f || bounds.height == 0f
    ) {
        null
    } else {
        val fit = minOf(canvasSize.width / bounds.width, canvasSize.height / bounds.height) * 0.95f
        GridView(
            scale = fit,
            offset = Offset(
                x = canvasSize.width / 2f - (bounds.minX + bounds.width / 2f) * fit,
                y = canvasSize.height / 2f - (bounds.minY + bounds.height / 2f) * fit
            )
        )
    }

    fun applyView(view: GridView) {
        scale = view.scale
        offset = view.offset
        savedViews[viewKey] = view
    }

    /** The neighbourhood view centred on [node]: the same framing a focus request eases to. */
    fun viewOn(node: SphereGridNode, fit: GridView, ceiling: Float): GridView {
        val zoom = (canvasSize.width / FOCUS_WORLD_SPAN).coerceIn(fit.scale, ceiling)
        return GridView(
            scale = zoom,
            offset = Offset(
                x = canvasSize.width / 2f - node.x * zoom,
                y = canvasSize.height / 2f - node.y * zoom
            )
        )
    }

    // The view for whoever is on screen. Each grid and character keeps its own pan/zoom, so switching
    // away and back returns to where the player left *that* character. The first time a character is
    // shown there is nothing to restore, so they land on their home node - where they left off, or
    // where the game starts them - zoomed into its neighbourhood, and the whole grid is framed only
    // when there is nowhere in particular to open on. Runs on first measure and whenever the grid,
    // character or viewport changes.
    LaunchedEffect(viewKey, canvasSize) {
        val fit = fitView ?: return@LaunchedEffect
        val ceiling = fit.scale * 14f
        minScale = fit.scale * 0.7f
        maxScale = ceiling
        val saved = savedViews[viewKey]
        val home = homeNodeId?.let { id -> nodes.firstOrNull { it.id == id } }
        when {
            saved != null -> {
                scale = saved.scale.coerceIn(minScale, maxScale)
                offset = saved.offset
            }
            home != null -> applyView(viewOn(home, fit, ceiling))
            else -> applyView(fit)
        }
    }

    // The reset control only appears once the view has been nudged off the default fit. Derived, so
    // only a change in the answer recomposes: reading scale and offset directly here would recompose
    // the whole canvas on every frame of a pinch or drag.
    val atDefaultView by remember(fitView) {
        derivedStateOf {
            fitView == null ||
                (abs(scale - fitView.scale) <= fitView.scale * 0.001f &&
                    abs(offset.x - fitView.offset.x) <= 0.5f &&
                    abs(offset.y - fitView.offset.y) <= 0.5f)
        }
    }
    val canReset = fitView != null && !atDefaultView
    LaunchedEffect(canReset) { onCanResetChange(canReset) }

    // A reset request from the overlay button re-frames the whole grid.
    LaunchedEffect(resetSignal) {
        if (resetSignal != 0) fitView?.let { applyView(it) }
    }

    // Ease the view to centre on the requested node, zoomed in to a comfortable neighbourhood: the
    // node a replay step lands on, or the one behind an ability tapped in the status sheet.
    LaunchedEffect(focusSignal) {
        if (focusSignal == 0) return@LaunchedEffect
        val target = nodes.firstOrNull { it.id == focusNodeId } ?: return@LaunchedEffect
        val fit = fitView ?: return@LaunchedEffect
        val end = viewOn(target, fit, maxScale)
        val endScale = end.scale
        val endOffset = end.offset
        val startScale = scale
        val startOffset = offset
        animate(initialValue = 0f, targetValue = 1f, animationSpec = tween(durationMillis = 350)) { t, _ ->
            scale = startScale + (endScale - startScale) * t
            offset = Offset(
                x = startOffset.x + (endOffset.x - startOffset.x) * t,
                y = startOffset.y + (endOffset.y - startOffset.y) * t
            )
        }
        savedViews[viewKey] = GridView(scale, offset)
    }

    // Keep a node the player just picked on screen. Picking a path's end opens the path bar under the
    // grid, which shrinks the canvas and can cover the very node that was picked. Waits for that
    // layout to settle, then pans - never zooms - and only if the node ended up out of view.
    LaunchedEffect(revealSignal) {
        if (revealSignal == 0) return@LaunchedEffect
        var settledSize = canvasSize
        var stableFrames = 0
        var frames = 0
        while (frames < REVEAL_MAX_FRAMES && (frames < REVEAL_MIN_FRAMES || stableFrames < 2)) {
            withFrameNanos { }
            frames++
            if (canvasSize == settledSize) stableFrames++ else {
                settledSize = canvasSize
                stableFrames = 0
            }
        }
        val target = nodes.firstOrNull { it.id == revealNodeId } ?: return@LaunchedEffect
        val width = canvasSize.width.toFloat()
        val height = canvasSize.height.toFloat()
        if (width == 0f || height == 0f) return@LaunchedEffect
        val margin = minOf(width, height) * 0.12f
        val sx = target.x * scale + offset.x
        val sy = target.y * scale + offset.y
        if (sx in margin..(width - margin) && sy in margin..(height - margin)) return@LaunchedEffect
        val start = offset
        val end = Offset(width / 2f - target.x * scale, height / 2f - target.y * scale)
        animate(initialValue = 0f, targetValue = 1f, animationSpec = tween(durationMillis = 300)) { t, _ ->
            offset = Offset(start.x + (end.x - start.x) * t, start.y + (end.y - start.y) * t)
        }
        savedViews[viewKey] = GridView(scale, offset)
    }

    Canvas(
        modifier = modifier
            .clipToBounds()
            .onSizeChanged { canvasSize = it }
            .background(GridBackground)
            .pointerInput(nodes) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(minScale, maxScale)
                    val worldX = (centroid.x - offset.x) / scale
                    val worldY = (centroid.y - offset.y) / scale
                    applyView(
                        GridView(
                            scale = newScale,
                            offset = Offset(
                                x = centroid.x - worldX * newScale + pan.x,
                                y = centroid.y - worldY * newScale + pan.y
                            )
                        )
                    )
                }
            }
            .pointerInput(nodes, tapActivates, readOnly, onPickDestination != null) {
                fun nodeAt(pos: Offset): String? {
                    val worldX = (pos.x - offset.x) / scale
                    val worldY = (pos.y - offset.y) / scale
                    val touch = (44f / scale).coerceAtLeast(NodeSizing.ABILITY_RADIUS)
                    var bestId: String? = null
                    var bestDist = touch
                    nodes.forEach { node ->
                        val d = hypot(node.x - worldX, node.y - worldY)
                        if (d <= bestDist) {
                            bestDist = d
                            bestId = node.id
                        }
                    }
                    return bestId
                }
                detectTapGestures(
                    onTap = { pos ->
                        // In read-only replay a tap only inspects a node; it never toggles activation.
                        // While the planner wants a destination, a tap picks it and leaves the node be.
                        nodeAt(pos)?.let {
                            when {
                                onPickDestination != null -> onPickDestination(it)
                                !readOnly && tapActivates -> onActivate(it)
                                else -> onDetails(it)
                            }
                        }
                    },
                    // Long-press always opens details, so the editor stays reachable in either mode.
                    onLongPress = { pos -> nodeAt(pos)?.let(onDetails) }
                )
            }
    ) {
        val edgeColor = Color.White.copy(alpha = 0.22f)
        val edgeWidth = (1.4f * scale).coerceIn(0.6f, 3f)
        // A link both of whose ends the character has taken is part of their path; drawn thicker and
        // in their own colour so a route reads as a connected chain rather than scattered rings.
        val linkWidth = (2.6f * scale).coerceIn(1.2f, 5f)

        // Base pass: every link except the ones that are fully on the path (those go on top, below).
        edges.forEach { seg ->
            if (seg.fromId in activated && seg.toId in activated) return@forEach
            val ax = seg.ax * scale + offset.x
            val ay = seg.ay * scale + offset.y
            val bx = seg.bx * scale + offset.x
            val by = seg.by * scale + offset.y
            if (!segmentVisible(ax, ay, bx, by, size.width, size.height)) return@forEach
            drawLine(edgeColor, Offset(ax, ay), Offset(bx, by), strokeWidth = edgeWidth)
        }

        // Highlight pass: activated links on top so crossings never bury the path.
        edges.forEach { seg ->
            if (seg.fromId !in activated || seg.toId !in activated) return@forEach
            val ax = seg.ax * scale + offset.x
            val ay = seg.ay * scale + offset.y
            val bx = seg.bx * scale + offset.x
            val by = seg.by * scale + offset.y
            if (!segmentVisible(ax, ay, bx, by, size.width, size.height)) return@forEach
            drawLine(characterColor, Offset(ax, ay), Offset(bx, by), strokeWidth = linkWidth)
        }

        // Planned path pass: dashed, over the character's own path so the plan shows even where it
        // runs back along nodes they have already taken, and under the nodes so none is hidden.
        if (plannedPath.size > 1) {
            val dash = (linkWidth * 2.4f).coerceAtLeast(4f)
            val dashEffect = PathEffect.dashPathEffect(floatArrayOf(dash, dash * 0.7f))
            val plannedWidth = linkWidth * 1.3f
            plannedPath.zipWithNext().forEach { (fromId, toId) ->
                val a = grid.nodesById[fromId] ?: return@forEach
                val b = grid.nodesById[toId] ?: return@forEach
                val ax = a.x * scale + offset.x
                val ay = a.y * scale + offset.y
                val bx = b.x * scale + offset.x
                val by = b.y * scale + offset.y
                if (!segmentVisible(ax, ay, bx, by, size.width, size.height)) return@forEach
                drawLine(
                    PlannedPathColor,
                    Offset(ax, ay),
                    Offset(bx, by),
                    strokeWidth = plannedWidth,
                    pathEffect = dashEffect
                )
            }
        }

        nodes.forEach { node ->
            val cx = node.x * scale + offset.x
            val cy = node.y * scale + offset.y
            val content = overrides[node.id] ?: routeUnlockedOriginal(node, readOnly, activated)
            val dtype = content.displayType
            val r = (dtype.nodeRadius() * scale).coerceAtLeast(1.5f)
            if (cx < -r || cy < -r || cx > size.width + r || cy > size.height + r) return@forEach

            val color = dtype.color()
            val center = Offset(cx, cy)
            val isActivated = activated.contains(node.id)

            // A blank node gained nothing when it was taken, so it keeps the plain edge even on the
            // path - the coloured links running through it already show the path passes here, and
            // ringing every empty node buries the nodes that actually gave something. Write content
            // onto it and it earns its rim like any other node.
            val ringed = isActivated && content !is NodeContent.Empty
            drawCircle(color = color, radius = r, center = center)
            // The rim marks activation - the selected character's own colour when they have taken this
            // node, a plain dark edge otherwise. Because it rides the node's own outline it never
            // reaches a neighbouring node, so a whole activated path stays readable instead of a mass
            // of rings.
            drawCircle(
                color = if (ringed) characterColor else Color.Black.copy(alpha = 0.3f),
                radius = r,
                center = center,
                style = Stroke(
                    width = if (ringed) (r * 0.18f).coerceAtLeast(1.6f)
                    else (r * 0.12f).coerceAtLeast(0.8f)
                )
            )

            if (r >= 9f) {
                val glyphColor = dtype.iconColor(color)
                val icon = if (dtype.isLock) {
                    (node.original as? NodeContent.Lock)?.level?.let { icons.forLock(it) }
                } else {
                    icons.forType(dtype)
                }
                icon?.let {
                    drawNodeIcon(it, center, r, glyphColor, dtype.iconScale(), dtype.iconOutline(), dtype.iconOutlineFactor())
                }
            }

            // In route replay the activation-order number sits above the node; otherwise the value or
            // ability name sits beside it.
            if (r >= LabelTuning.MIN_RADIUS) {
                val order = orderLabels[node.id]
                if (order != null) {
                    val text = order.toString()
                    val result = labelCache.getOrPut("#$text") { textMeasurer.measure(text, labelStyle) }
                    drawNodeLabel(result, center, r, LabelColor, LabelPlacement.UP)
                } else {
                    val label = when (content) {
                        is NodeContent.Attribute -> "+${content.value}"
                        is NodeContent.Ability -> wrapAbilityLabel(content.name)
                        else -> null
                    }
                    if (label != null) {
                        val result = labelCache.getOrPut(label) { textMeasurer.measure(label, labelStyle) }
                        val placement = labelPlacement[node.id] ?: LabelPlacement.DOWN
                        drawNodeLabel(result, center, r, LabelColor, placement)
                    }
                }
            }

            // Edited content is flagged with a small gold dot in the corner - inside the node, so it
            // can't crowd neighbours either.
            if (overrides.containsKey(node.id)) {
                val dot = Offset(cx + r * 0.5f, cy - r * 0.5f)
                val dotRadius = (r * 0.26f).coerceAtLeast(2f)
                drawCircle(EditedAccent, radius = dotRadius, center = dot)
                drawCircle(
                    Color.Black.copy(alpha = 0.35f),
                    radius = dotRadius,
                    center = dot,
                    style = Stroke(width = (dotRadius * 0.28f).coerceAtLeast(1f))
                )
            }
            // The tapped node gets a thin outer highlight; only ever one at a time.
            if (node.id == selectedId) {
                drawCircle(
                    color = Color.White,
                    radius = r + r * 0.12f,
                    center = center,
                    style = Stroke(width = (r * 0.14f).coerceAtLeast(1.2f))
                )
            }
        }

        // Walked blanks, drawn last so they sit on the node rather than under it. The character's own
        // link is carried on across the node at low opacity, so the path visibly runs through it -
        // enough to show the node was tapped without the full rim that would claim it gave something.
        // The faint hub keeps a blank readable even when nothing next to it is on the path.
        if (blanksOnPath.isNotEmpty()) {
            val blankRadius = (NodeType.EMPTY.nodeRadius() * scale).coerceAtLeast(1.5f)
            val trailColor = characterColor.copy(alpha = 0.4f)
            val trailWidth = linkWidth * 0.8f

            nodes.forEach { node ->
                if (node.id !in blanksOnPath) return@forEach
                val cx = node.x * scale + offset.x
                val cy = node.y * scale + offset.y
                if (cx < -blankRadius || cy < -blankRadius ||
                    cx > size.width + blankRadius || cy > size.height + blankRadius
                ) {
                    return@forEach
                }
                drawCircle(trailColor, radius = blankRadius * 0.28f, center = Offset(cx, cy))
            }

            edges.forEach { seg ->
                if (seg.fromId !in activated || seg.toId !in activated) return@forEach
                val fromBlank = seg.fromId in blanksOnPath
                val toBlank = seg.toId in blanksOnPath
                if (!fromBlank && !toBlank) return@forEach
                val ax = seg.ax * scale + offset.x
                val ay = seg.ay * scale + offset.y
                val bx = seg.bx * scale + offset.x
                val by = seg.by * scale + offset.y
                if (!segmentVisible(ax, ay, bx, by, size.width, size.height)) return@forEach
                val len = hypot(bx - ax, by - ay)
                if (len < 0.5f) return@forEach
                val ux = (bx - ax) / len
                val uy = (by - ay) / len
                // Only the stretch inside the blank itself, so the line stops at its rim and never
                // paints over the node at the other end.
                if (fromBlank) {
                    drawLine(
                        trailColor,
                        Offset(ax, ay),
                        Offset(ax + ux * blankRadius, ay + uy * blankRadius),
                        strokeWidth = trailWidth
                    )
                }
                if (toBlank) {
                    drawLine(
                        trailColor,
                        Offset(bx, by),
                        Offset(bx - ux * blankRadius, by - uy * blankRadius),
                        strokeWidth = trailWidth
                    )
                }
            }
        }

        // The planned path's ends, and every lock on it that still needs a key, get an orange ring
        // outside the node, clear of the activation rim and the selection highlight.
        (plannedEnds.asSequence() + plannedLocks.asSequence()).distinct().forEach { id ->
            val node = grid.nodesById[id] ?: return@forEach
            // Read the same way the node itself is drawn, so a lock a replay has walked through is
            // ringed at the size of the blank it is shown as.
            val content = overrides[node.id] ?: routeUnlockedOriginal(node, readOnly, activated)
            val r = (content.displayType.nodeRadius() * scale).coerceAtLeast(1.5f)
            val cx = node.x * scale + offset.x
            val cy = node.y * scale + offset.y
            val ringRadius = r * 1.35f
            if (cx < -ringRadius || cy < -ringRadius ||
                cx > size.width + ringRadius || cy > size.height + ringRadius
            ) {
                return@forEach
            }
            drawCircle(
                color = PlannedPathColor,
                radius = ringRadius,
                center = Offset(cx, cy),
                style = Stroke(width = (r * 0.16f).coerceAtLeast(1.6f))
            )
        }
    }
}

/**
 * Splits a multi-word ability name across two lines so it takes up less width beside the node and is
 * less likely to run into a neighbour - e.g. "Silence Attack" becomes "Silence\nAttack". The break is
 * the word boundary nearest the middle by character count. Single-word names are left as one line.
 */
private fun wrapAbilityLabel(name: String): String {
    val words = name.split(' ').filter { it.isNotEmpty() }
    if (words.size < 2) return name
    val target = name.length / 2
    var bestSplit = 1
    var bestDiff = Int.MAX_VALUE
    var consumed = 0
    for (i in 0 until words.size - 1) {
        consumed += words[i].length + 1 // include the space that would be replaced by a break
        val diff = abs(consumed - target)
        if (diff < bestDiff) {
            bestDiff = diff
            bestSplit = i + 1
        }
    }
    val first = words.subList(0, bestSplit).joinToString(" ")
    val second = words.subList(bestSplit, words.size).joinToString(" ")
    return "$first\n$second"
}

/**
 * Picks the side for a node's label: the direction pointing away from the average of its neighbours,
 * so labels lean into open space. Falls back to below for an isolated or symmetrically-surrounded
 * node.
 */
private fun labelPlacementFor(node: SphereGridNode, neighbours: List<SphereGridNode>?): LabelPlacement {
    if (neighbours.isNullOrEmpty()) return LabelPlacement.DOWN
    var sx = 0f
    var sy = 0f
    neighbours.forEach { n ->
        val dx = n.x - node.x
        val dy = n.y - node.y
        val len = hypot(dx, dy)
        if (len > 0f) {
            sx += dx / len
            sy += dy / len
        }
    }
    // Away from the crowd.
    val ax = -sx
    val ay = -sy
    if (abs(ax) < 0.15f && abs(ay) < 0.15f) return LabelPlacement.DOWN
    return if (abs(ax) > abs(ay)) {
        if (ax > 0f) LabelPlacement.RIGHT else LabelPlacement.LEFT
    } else {
        if (ay > 0f) LabelPlacement.DOWN else LabelPlacement.UP
    }
}

private data class EdgeSegment(
    val fromId: String,
    val toId: String,
    val ax: Float,
    val ay: Float,
    val bx: Float,
    val by: Float
)

private fun segmentVisible(ax: Float, ay: Float, bx: Float, by: Float, w: Float, h: Float): Boolean {
    if (ax < 0f && bx < 0f) return false
    if (ay < 0f && by < 0f) return false
    if (ax > w && bx > w) return false
    if (ay > h && by > h) return false
    return true
}

/**
 * The body of a dialog, which scrolls when it is taller than the room a short screen leaves, such as
 * a phone held sideways. A divider shows at the top or bottom edge while there is more to scroll that
 * way, so options past the edge aren't missed. The dividers are always laid out, only coloured in when
 * needed, so the dialog doesn't shift as they come and go.
 */
@Composable
internal fun ScrollingDialogBody(content: @Composable ColumnScope.() -> Unit) {
    val scroll = rememberScrollState()
    Column {
        HorizontalDivider(color = if (scroll.canScrollBackward) DividerDefaults.color else Color.Transparent)
        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(scroll),
            content = content
        )
        HorizontalDivider(color = if (scroll.canScrollForward) DividerDefaults.color else Color.Transparent)
    }
}

/**
 * True on a short, wide window, such as a phone held sideways: the same shape that gets the planner's
 * side panel. Read it outside a dialog, since inside one the window is the dialog's own.
 */
@Composable
private fun isShortWideWindow(): Boolean {
    val size = LocalWindowInfo.current.containerSize
    val (width, height) = with(LocalDensity.current) { size.width.toDp() to size.height.toDp() }
    return width > height && height < SIDE_PANEL_BELOW_HEIGHT && width >= SIDE_PANEL_MIN_WIDTH
}

/**
 * An [AlertDialog] whose body has two parts: [first], the lead-in (a description, or what to save
 * as), and [second], what to pick or fill in. Elsewhere they stack, [stackedGap] apart, in an ordinary
 * dialog. On a short, wide window, such as a phone held sideways, a stacked dialog runs out of height,
 * so it turns sideways too: the title, [first] and the buttons go in the left column and [second] gets
 * the whole height of the right one. Each part still scrolls if it runs out of room, as in split
 * screen or with a large font.
 */
@Composable
private fun TwoPaneAlertDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    first: @Composable ColumnScope.() -> Unit,
    second: @Composable ColumnScope.() -> Unit,
    stackedGap: Dp = 12.dp
) {
    if (!isShortWideWindow()) {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            title = { Text(title) },
            text = {
                ScrollingDialogBody {
                    first()
                    Spacer(Modifier.size(stackedGap))
                    second()
                }
            },
            confirmButton = confirmButton,
            dismissButton = dismissButton
        )
        return
    }
    SideBySideDialog(onDismissRequest, title, confirmButton, dismissButton, first, second)
}

/**
 * The sideways layout of [TwoPaneAlertDialog], styled to match an [AlertDialog]. It takes the Material
 * maximum dialog width rather than the platform's narrow default, so each column has room.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SideBySideDialog(
    onDismissRequest: () -> Unit,
    title: String,
    confirmButton: @Composable () -> Unit,
    dismissButton: @Composable () -> Unit,
    first: @Composable ColumnScope.() -> Unit,
    second: @Composable ColumnScope.() -> Unit
) {
    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = AlertDialogDefaults.shape,
            color = AlertDialogDefaults.containerColor,
            tonalElevation = AlertDialogDefaults.TonalElevation
        ) {
            // Min intrinsic height: as tall as the taller column needs, so the buttons can sit at the
            // bottom of the left one, level with the end of the right one.
            Row(
                modifier = Modifier
                    .height(IntrinsicSize.Min)
                    .padding(TWO_PANE_PADDING),
                horizontalArrangement = Arrangement.spacedBy(TWO_PANE_GAP)
            ) {
                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = AlertDialogDefaults.titleContentColor
                    )
                    Spacer(Modifier.size(16.dp))
                    Box(modifier = Modifier.weight(1f)) { DialogBodyText { ScrollingDialogBody(first) } }
                    Spacer(Modifier.size(16.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        dismissButton()
                        confirmButton()
                    }
                }
                Box(modifier = Modifier.weight(1f)) { DialogBodyText { ScrollingDialogBody(second) } }
            }
        }
    }
}

/** The text style and colour an [AlertDialog] gives its body, for [SideBySideDialog]'s columns. */
@Composable
private fun DialogBodyText(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalContentColor provides AlertDialogDefaults.textContentColor) {
        ProvideTextStyle(MaterialTheme.typography.bodyMedium, content)
    }
}

/** Padding around a [SideBySideDialog], as an [AlertDialog] has. */
private val TWO_PANE_PADDING = 24.dp

/** Space between the two columns of a [SideBySideDialog]. */
private val TWO_PANE_GAP = 24.dp

/** What each kind of node looks like, two to a row, opened from the grid's legend button. */
@Composable
private fun LegendDialog(icons: SphereIcons, onDismiss: () -> Unit) {
    val entries = remember {
        listOf(
            NodeType.HP, NodeType.MP, NodeType.STRENGTH, NodeType.DEFENSE, NodeType.MAGIC,
            NodeType.MAGIC_DEFENSE, NodeType.AGILITY, NodeType.ACCURACY, NodeType.EVASION,
            NodeType.LUCK, NodeType.WHITE_MAGIC, NodeType.BLACK_MAGIC, NodeType.SKILL,
            NodeType.SPECIAL, NodeType.LOCK, NodeType.EMPTY
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Legend") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                entries.chunked(2).forEach { pair ->
                    Row {
                        pair.forEach { type ->
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                LegendSwatch(type = type, icons = icons)
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = type.legendLabel(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun LegendSwatch(
    type: NodeType,
    icons: SphereIcons
) {
    Canvas(modifier = Modifier.size(24.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f
        val color = type.color()
        drawCircle(color = color, radius = r, center = center)
        if (type == NodeType.EMPTY) return@Canvas
        val glyphColor = type.iconColor(color)
        val icon = if (type.isLock) icons.forLock(1) else icons.forType(type)
        icon?.let {
            drawNodeIcon(it, center, r, glyphColor, NodeSizing.LEGEND_ICON_SCALE, type.iconOutline(), type.iconOutlineFactor())
        }
    }
}
