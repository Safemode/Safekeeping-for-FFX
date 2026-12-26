package com.safemode.safekeepingforffx.ui.screens.monsterarena

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforffx.data.reference.CreationProgress
import com.safemode.safekeepingforffx.data.reference.MAX_CAPTURES
import com.safemode.safekeepingforffx.data.reference.Monster
import com.safemode.safekeepingforffx.data.reference.MonsterColumns
import com.safemode.safekeepingforffx.data.reference.monsterType
import com.safemode.safekeepingforffx.ui.components.HelpTip
import com.safemode.safekeepingforffx.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforffx.ui.components.FavoriteStar
import com.safemode.safekeepingforffx.ui.components.FoundNoun
import com.safemode.safekeepingforffx.ui.components.HiddenFoundNote
import com.safemode.safekeepingforffx.ui.components.HideFoundToggle
import com.safemode.safekeepingforffx.ui.components.SearchField
import com.safemode.safekeepingforffx.ui.components.rememberSearchState
import com.safemode.safekeepingforffx.ui.components.SectionHeader
import com.safemode.safekeepingforffx.ui.util.rememberLeadingItemsScrollRoom
import kotlinx.coroutines.withTimeoutOrNull

/** The arena's word for an entry that is done, matching its "fully captured" count. */
private val CAPTURED_FIENDS = FoundNoun("fully captured fiend", "fully captured fiends")

/**
 * Material's minimum touch target, and so the height of an [IconButton]. Rows reserve it whether
 * or not they have a button, which is what keeps every row the same height and stops the layout
 * jumping when a button appears.
 */
private val ACTION_SLOT = 48.dp

/**
 * Capture tracker for the Monster Arena: every fiend, grouped by the area it is caught in, counted
 * from zero to ten. Counts are written straight through to the database on each tap, so there is
 * nothing to save and nothing to lose.
 */
@Composable
fun MonsterArenaScreen(
    modifier: Modifier = Modifier,
    /** An item to open narrowed to, set when an item list row sent you here to find its sources. */
    initialItemFilter: String? = null,
    /** A fiend to open scrolled to and expanded, set when a favorite sent you here. */
    focusMonsterId: String? = null,
    onSearchDismissChange: ((() -> Unit)?) -> Unit = {},
    /** Offers this screen's tips to the top bar's help button. */
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    viewModel: MonsterArenaViewModel = viewModel(factory = MonsterArenaViewModel.Factory)
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val search = rememberSearchState(null, viewModel::setQuery)
    val listState = rememberLazyListState()
    // The search field and the divider under it lead the list and scroll away with it, as on every
    // checklist, rather than sitting above the list and collapsing on scroll. Scrolling to a fiend
    // counts past them.
    val leadingItemCount = 2
    // A list only a little taller than the screen would run out of scroll before the search field
    // cleared; a spacer at the end makes up the difference, as on the checklists.
    val scrollRoom = rememberLeadingItemsScrollRoom(listState, leadingItemCount)
    val snackbar = remember { SnackbarHostState() }

    // Applied once per arrival rather than on every composition, so dismissing the filter sticks -
    // including across a rotation, which is why the guard is saveable.
    var appliedItemFilter by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(initialItemFilter) {
        if (initialItemFilter != null && initialItemFilter != appliedItemFilter) {
            appliedItemFilter = initialItemFilter
            viewModel.setItemFilter(initialItemFilter)
        }
    }

    // Store the id rather than the monster so the expansion survives rotation. One at a time: two
    // open rows would push everything else off screen.
    var expandedId by rememberSaveable { mutableStateOf<String?>(null) }

    // The fiend a favorite opened the arena on stays in view even when fully captured fiends are
    // hidden, or the link would land on nothing.
    LaunchedEffect(focusMonsterId) {
        focusMonsterId?.let(viewModel::reveal)
    }

    // Applied once per arrival, like the item filter above, so collapsing the fiend you were sent to
    // sticks instead of springing back open on the next recomposition. Waits until the fiend is in
    // the list, since the reveal above lands a moment after the arena loads.
    var appliedFocus by rememberSaveable { mutableStateOf<String?>(null) }
    // Walking the same shape the LazyColumn lays out - one item per area header, then one per
    // fiend - is the only way to know how many headers sit above the row.
    val focusIndex = focusMonsterId?.let { state.byArea.indexOfCapture(it) }
    LaunchedEffect(focusMonsterId, state.isLoading, focusIndex != null) {
        if (state.isLoading) return@LaunchedEffect
        val target = focusMonsterId ?: return@LaunchedEffect
        if (target == appliedFocus) return@LaunchedEffect
        val index = focusIndex ?: return@LaunchedEffect
        appliedFocus = target
        expandedId = target
        listState.scrollToItem(leadingItemCount + index)
    }

    // A long-press fill says what it did and offers to put the count back, since it can jump a fiend
    // from any count straight to ten. Material's shortest duration is 4 seconds, so the snackbar is
    // shown indefinitely and timed out here; cancelling showSnackbar dismisses it.
    LaunchedEffect(viewModel) {
        viewModel.filledUp.collect { filled ->
            val result = withTimeoutOrNull(FILL_SNACKBAR_MS) {
                snackbar.showSnackbar(
                    message = "${filled.name} set to $MAX_CAPTURES / $MAX_CAPTURES",
                    actionLabel = "Undo",
                    duration = SnackbarDuration.Indefinite
                )
            }
            if (result == SnackbarResult.ActionPerformed) viewModel.undoFill(filled)
        }
    }
    var showResetDialog by rememberSaveable { mutableStateOf(false) }
    // The creation whose auto-capture confirmation is open. Stored by id, not by object, so it
    // survives rotation and always reflects the latest computed targets.
    var autoCaptureId by rememberSaveable { mutableStateOf<String?>(null) }

    val keyboard = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    // Same as the other categories: back clears an active search before it leaves the screen. The
    // item filter deliberately isn't part of this - it came from the screen you were on, so back
    // belongs to that screen, and the chip carries its own way out.
    DisposableEffect(state.isSearching) {
        onSearchDismissChange(
            if (state.isSearching) {
                {
                    search.clearText()
                    focusManager.clearFocus()
                    keyboard?.hide()
                }
            } else {
                null
            }
        )
        onDispose { onSearchDismissChange(null) }
    }

    ScreenHelpEffect(
        tips = listOf(
            HelpTip(
                Icons.Outlined.Info,
                "Tap a fiend to see its details. Hold + to set it straight to " +
                    "$MAX_CAPTURES / $MAX_CAPTURES. Tap a creation's lock to capture the fiends it needs."
            )
        ),
        onHelpChange = onHelpChange
    )

    if (state.isLoading) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (state.isEmpty) {
                Text(
                    text = "No fiends are listed yet. Add them to monster_arena.csv.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
                return@Column
            }

            // The count and its bar, matching a checklist's progress header.
            Column(modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "${state.capturedCount} of ${state.totalCount} fiends fully captured",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    // Only once a fiend is fully captured, like the reset button: until then there is
                    // nothing for it to hide.
                    if (state.capturedCount > 0) {
                        HideFoundToggle(
                            hiding = state.hideFound,
                            onHidingChange = viewModel::setHideFound,
                            noun = CAPTURED_FIENDS
                        )
                    }
                    // The slot is always laid out, so the button appearing at the first capture doesn't
                    // shove the summary text down. Hidden at zero: a destructive control shouldn't sit
                    // there offering to undo nothing.
                    Box(
                        modifier = Modifier.size(ACTION_SLOT),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.hasProgress) {
                            IconButton(onClick = { showResetDialog = true }) {
                                Icon(
                                    imageVector = Icons.Outlined.RestartAlt,
                                    contentDescription = "Reset capture counts",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
                LinearProgressIndicator(
                    progress = {
                        if (state.totalCount == 0) 0f else state.capturedCount.toFloat() / state.totalCount
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 12.dp, top = 8.dp)
                )
            }

            // Pinned, unlike the search field: the filter is the reason the list is this short, so it
            // has to stay visible for as long as it is narrowing what you see.
            state.itemFilter?.let { item ->
                ItemFilterChip(item = item, onClear = { viewModel.setItemFilter(null) })
            }

            HorizontalDivider()

            LazyColumn(state = listState) {
                // Leading items - kept in sync with [leadingItemCount] above.
                item(key = "search") {
                    SearchField(
                        state = search,
                        placeholder = "Search fiends, areas, types, drops",
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
                item(key = "leading_divider") { HorizontalDivider() }

                if (state.hasNoMatches) {
                    item(key = "no_matches") {
                        Text(
                            text = when {
                                // Everything asked for is there, only fully captured and out of view.
                                // The note at the end of the list offers it back.
                                state.hiddenCount > 0 && state.itemFilter != null && state.isSearching ->
                                    "Every fiend carrying ${state.itemFilter} that matches " +
                                        "\"${state.query.trim()}\" is fully captured."

                                state.hiddenCount > 0 && state.itemFilter != null ->
                                    "Every fiend carrying ${state.itemFilter} is fully captured."

                                state.hiddenCount > 0 && state.isSearching ->
                                    "Every fiend matching \"${state.query.trim()}\" is fully captured."

                                state.hiddenCount > 0 -> "Every fiend is fully captured."

                                // Both narrowing at once is the only way the item jump can land on
                                // nothing, so the message has to name both rather than blame the search.
                                state.itemFilter != null && state.isSearching ->
                                    "No fiend carrying ${state.itemFilter} matches \"${state.query.trim()}\"."

                                state.itemFilter != null -> "No fiend carries ${state.itemFilter}."

                                else -> "Nothing matches \"${state.query.trim()}\"."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                state.byArea.forEach { (area, captures) ->
                    item(key = "area_$area") {
                        SectionHeader(
                            title = area,
                            trailing = state.areaProgress[area]?.let { "${it.found} / ${it.total}" }
                        )
                    }

                    items(captures, key = { it.monster.id }) { capture ->
                        val isExpanded = capture.monster.id == expandedId
                        val progress = state.creationProgress[capture.monster.id]
                        // Only capture-based creations carry a target set, and only while one is still
                        // locked is there anything for the tap to do - once it is open every fiend it
                        // wants is already at its count. Everything else gets a plain, inert lock.
                        val canAutoCapture = state.autoCaptures.containsKey(capture.monster.id) &&
                            progress?.unlocked != true
                        val canFill = capture.monster.isCapturable && !capture.isComplete

                        MonsterRow(
                            capture = capture,
                            progress = progress,
                            expanded = isExpanded,
                            onClick = {
                                expandedId = if (isExpanded) null else capture.monster.id
                            },
                            onLockClick = if (canAutoCapture) {
                                { autoCaptureId = capture.monster.id }
                            } else {
                                null
                            },
                            onDecrement = { viewModel.adjust(capture, -1) },
                            onIncrement = { viewModel.adjust(capture, 1) },
                            isFavorite = capture.monster.id in state.favorites,
                            onFavoriteChange = { favorite ->
                                viewModel.setFavorite(capture.monster.id, favorite)
                            },
                            onFillUp = if (canFill) {
                                { viewModel.fillUp(capture) }
                            } else {
                                null
                            }
                        )

                        AnimatedVisibility(
                            visible = isExpanded,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut()
                        ) {
                            MonsterDetails(capture.monster)
                        }

                        HorizontalDivider()
                    }
                }

                if (state.hiddenCount > 0) {
                    item(key = "hidden_found") {
                        HiddenFoundNote(
                            count = state.hiddenCount,
                            noun = CAPTURED_FIENDS,
                            onShow = { viewModel.setHideFound(false) }
                        )
                    }
                }

                // Must stay the last item - the room is measured on the assumption that it is.
                item(key = "scroll_room") { Spacer(Modifier.height(scrollRoom)) }
            }
        }

        SnackbarHost(hostState = snackbar, modifier = Modifier.align(Alignment.BottomCenter))
    }

    val autoCapture = autoCaptureId?.let { state.autoCaptures[it] }
    if (autoCapture != null) {
        AutoCaptureDialog(
            auto = autoCapture,
            onConfirm = {
                viewModel.autoCapture(autoCapture)
                autoCaptureId = null
            },
            onDismiss = { autoCaptureId = null }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Monster Arena?") },
            text = {
                Text(
                    "Every capture count in this category goes back to zero. Your other lists " +
                        "are untouched. This can't be undone."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.resetCaptures()
                        showResetDialog = false
                    }
                ) {
                    Text("Reset", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) { Text("Cancel") }
            }
        )
    }
}

/**
 * Where a fiend sits in the flattened list the arena renders: each area contributes its header row
 * and then one row per fiend. Null when the fiend isn't on screen, which a search or an item filter
 * can easily arrange.
 */
private fun Map<String, List<MonsterCapture>>.indexOfCapture(monsterId: String): Int? {
    var index = 0
    forEach { (_, captures) ->
        index++
        captures.forEach { capture ->
            if (capture.monster.id == monsterId) return index
            index++
        }
    }
    return null
}

/**
 * Says which item the list is narrowed to and takes it off again, for the jump in from the item
 * list. A chip rather than a pre-filled search box because the two filter differently: this one
 * matches whole items, so Potion means Potion and not Hi-Potion.
 */
@Composable
private fun ItemFilterChip(item: String, onClear: () -> Unit, modifier: Modifier = Modifier) {
    InputChip(
        selected = true,
        onClick = onClear,
        label = { Text("Fiends carrying $item") },
        trailingIcon = {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Show every fiend again",
                modifier = Modifier.size(18.dp)
            )
        },
        modifier = modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
    )
}

/**
 * Columns already surfaced on the collapsed row itself - the fiend's type, and a creation's
 * condition and reward - so the expanded view drops them rather than repeating them.
 */
private val INLINE_DETAIL_KEYS = setOf(
    MonsterColumns.MONSTER_TYPE,
    MonsterColumns.UNLOCK_CONDITION,
    MonsterColumns.UNLOCK_REWARD
)

/** The extra CSV columns, revealed under the fiend rather than over the page. */
@Composable
private fun MonsterDetails(monster: Monster, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(start = 32.dp, end = 16.dp, top = 8.dp, bottom = 12.dp)
    ) {
        val rows = monster.details.filterKeys { it !in INLINE_DETAIL_KEYS }
        if (rows.isEmpty()) {
            Text(
                text = "No extra information recorded for this fiend yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            return@Column
        }

        // Blank columns were dropped at parse time, so every row here has a value.
        rows.forEach { (label, value) ->
            Row(modifier = Modifier.padding(vertical = 3.dp)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(104.dp)
                )
                Text(text = value, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MonsterRow(
    capture: MonsterCapture,
    progress: CreationProgress?,
    expanded: Boolean,
    onClick: () -> Unit,
    /** Opens a locked creation's auto-capture confirmation. Null leaves the lock a plain mark. */
    onLockClick: (() -> Unit)?,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    isFavorite: Boolean,
    onFavoriteChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** Holding +: fills the fiend straight to the maximum. Null where there is nothing to fill. */
    onFillUp: (() -> Unit)? = null
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            // The stepper buttons and the lock consume their own taps, so a row-level click can
            // safely open the details without stealing them.
            .clickable(
                onClickLabel = if (expanded) "Hide details" else "Show details",
                onClick = onClick
            )
            .semantics { stateDescription = if (expanded) "Expanded" else "Collapsed" }
            // Matches the height a stepper gives a row, so creations - which have no stepper - sit
            // at the same rhythm as everything else rather than reading as a denser list.
            .heightIn(min = ACTION_SLOT + 8.dp)
            .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The only visible sign that the row opens, so it stays even though the whole row is the
        // target; it flips while the details are open.
        Icon(
            imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .padding(end = 8.dp)
                .size(18.dp)
        )

        // Name plus its subtext - the fiend's type, or a creation's unlock note and reward - kept
        // in one column so every second line starts at the same place all the way down the list.
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = capture.monster.name,
                style = MaterialTheme.typography.titleSmall
            )
            if (capture.monster.isCapturable) {
                capture.monster.monsterType?.let { type ->
                    Text(
                        text = type,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (progress != null) {
                CreationSubtext(progress)
            }
        }

        // Arena creations are unlocked rather than captured, so they carry no count at all - a lock
        // that opens once their condition is met stands in for the stepper.
        if (capture.monster.isCapturable) {
            if (capture.isComplete) {
                Icon(
                    imageVector = Icons.Filled.CheckCircle,
                    contentDescription = "Fully captured",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(end = 4.dp)
                        .size(20.dp)
                )
            }

            IconButton(onClick = onDecrement, enabled = capture.count > 0) {
                Icon(Icons.Filled.Remove, contentDescription = "One fewer ${capture.monster.name}")
            }

            Text(
                text = "${capture.count} / $MAX_CAPTURES",
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center,
                color = if (capture.isComplete) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                // Fixed width so the buttons don't shuffle sideways as the number changes.
                modifier = Modifier.width(64.dp)
            )

            // Tap for one more; hold to go straight to the maximum, next to the count it changes.
            StepperButton(
                icon = Icons.Filled.Add,
                contentDescription = "One more ${capture.monster.name}",
                enabled = capture.count < MAX_CAPTURES,
                onClick = onIncrement,
                onLongClick = onFillUp,
                onLongClickLabel = "Set ${capture.monster.name} to $MAX_CAPTURES / $MAX_CAPTURES"
            )
        } else {
            val unlocked = progress?.unlocked == true
            val lock = @Composable {
                Icon(
                    imageVector = if (unlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                    contentDescription = if (onLockClick != null) {
                        "Locked. Capture the fiends ${capture.monster.name} needs"
                    } else if (unlocked) {
                        "Unlocked"
                    } else {
                        "Locked"
                    },
                    tint = if (unlocked) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
            // Same slot either way, so the lock lands in one place down the list whether or not it
            // is the tappable kind - and next to the star, which is the control it now behaves like.
            if (onLockClick != null) {
                IconButton(onClick = onLockClick, modifier = Modifier.size(ACTION_SLOT)) { lock() }
            } else {
                Box(modifier = Modifier.size(ACTION_SLOT), contentAlignment = Alignment.Center) {
                    lock()
                }
            }
        }

        // Last in the row, past the stepper, so the star sits in the same place on every row -
        // including the creations, which have a lock where the buttons would be.
        FavoriteStar(
            isFavorite = isFavorite,
            onFavoriteChange = onFavoriteChange,
            itemName = capture.monster.name
        )
    }
}

/**
 * An icon button that also takes a long-press, which [IconButton] doesn't. Sized and rippled like one,
 * so it sits in the stepper beside the real [IconButton] without looking any different.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StepperButton(
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    onLongClickLabel: String?
) {
    val tint = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = DISABLED_ALPHA)
    }
    Box(
        modifier = Modifier
            .size(ACTION_SLOT)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = false, radius = ACTION_SLOT / 2),
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClickLabel.takeIf { onLongClick != null }
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = tint)
    }
}

/** How faded a disabled stepper button is, matching Material's disabled content. */
private const val DISABLED_ALPHA = 0.38f

/** How long the "set to 10 / 10" snackbar stays up before it dismisses itself. */
private const val FILL_SNACKBAR_MS = 3_000L

/**
 * Above this many fiends the per-fiend list is dropped from the confirmation - the "every fiend"
 * originals would otherwise print the whole bestiary. The summary line carries the meaning anyway.
 */
private const val MAX_LISTED_FIENDS = 12

/**
 * Confirms a creation's auto-capture before it writes anything: it says how many fiends
 * it will set and to what, lists them when the list is short enough to be useful, and is clear that
 * higher counts are left untouched.
 */
@Composable
private fun AutoCaptureDialog(
    auto: CreationAutoCapture,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Auto-capture ${auto.creationName}?") },
        text = {
            Column {
                val amount = auto.uniformAmount
                val amountPhrase = if (amount != null) {
                    "to $amount / $MAX_CAPTURES each"
                } else {
                    "to their required counts"
                }
                Text(
                    "Sets the ${auto.fiends.size} fiends ${auto.creationName} needs $amountPhrase, " +
                        "which unlocks it. Any already higher are left as they are."
                )
                if (auto.fiends.size <= MAX_LISTED_FIENDS) {
                    Spacer(Modifier.height(8.dp))
                    auto.fiends.forEach { fiend ->
                        Text(
                            text = "${fiend.name}  -  ${fiend.amount} / $MAX_CAPTURES",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Capture") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

/**
 * The two lines under a creation's name: what unlocks it (with a captured-so-far tally while it is
 * still locked) and what it pays out. Turns green the moment the creation opens.
 */
@Composable
private fun CreationSubtext(progress: CreationProgress, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        if (progress.requirement.isNotEmpty()) {
            val tally = if (!progress.unlocked && progress.required > 0) {
                "  -  ${progress.current} / ${progress.required}"
            } else {
                ""
            }
            Text(
                text = progress.requirement + tally,
                style = MaterialTheme.typography.bodySmall,
                color = if (progress.unlocked) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
        }
        if (progress.reward.isNotEmpty()) {
            Text(
                text = "Unlock Reward: ${progress.reward}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
