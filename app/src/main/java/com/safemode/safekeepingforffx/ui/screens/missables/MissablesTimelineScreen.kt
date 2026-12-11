package com.safemode.safekeepingforffx.ui.screens.missables

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.safemode.safekeepingforffx.data.reference.ChecklistCategory
import com.safemode.safekeepingforffx.ui.components.HelpTip
import com.safemode.safekeepingforffx.ui.components.ScreenHelpEffect
import com.safemode.safekeepingforffx.ui.components.ChecklistItemRow
import com.safemode.safekeepingforffx.ui.components.FoundNoun
import com.safemode.safekeepingforffx.ui.components.HiddenFoundNote
import com.safemode.safekeepingforffx.ui.components.HideFoundToggle
import com.safemode.safekeepingforffx.ui.components.SectionHeader

/** One rendered row: a stage header, or a flagged entry filed under it. */
private sealed interface TimelineRow {
    val key: String

    data class Stage(val label: String) : TimelineRow {
        override val key get() = "stage_$label"
    }

    data class Entry(val entry: TimelineItem) : TimelineRow {
        // Same item can only appear once, and its id is unique across categories by construction.
        override val key get() = "${entry.categoryId}_${entry.item.id}"
    }
}

private fun timelineRows(stages: List<TimelineStage>): List<TimelineRow> =
    stages.flatMap { stage ->
        listOf(TimelineRow.Stage(stage.label)) + stage.items.map { TimelineRow.Entry(it) }
    }

/**
 * A story-ordered digest of everything the other lists flag as missable or guarded. The checkbox
 * ticks an item off right here, writing to the list it lives in; tapping the rest of the row opens it
 * there, with full context. Collected items show struck through, so the timeline doubles as an
 * at-a-glance "what's still at risk" view.
 */
@Composable
fun MissablesTimelineScreen(
    categories: List<ChecklistCategory>,
    /** Opens the flagged item in the list that owns it, scrolled to it. */
    onOpen: (categoryId: String, itemId: String) -> Unit,
    modifier: Modifier = Modifier,
    /** Offers this screen's tips to the top bar's help button. */
    onHelpChange: (List<HelpTip>?) -> Unit = {},
    viewModel: MissablesTimelineViewModel = viewModel(
        factory = MissablesTimelineViewModel.factory(categories)
    )
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val rows = remember(state.stages) { timelineRows(state.stages) }

    ScreenHelpEffect(
        tips = listOf(
            HelpTip(
                Icons.Outlined.Info,
                "Everything that can be lost or blocked, in the order you reach it. Tick an item " +
                    "to mark it collected, or tap the row to open it in its own list."
            )
        ),
        onHelpChange = onHelpChange
    )

    Column(modifier = modifier.fillMaxSize()) {

        if (!state.isLoading) {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${state.collectedCount} of ${state.totalCount} collected",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                // Only once something is collected, like a list's reset button: until then there
                // is nothing for it to hide.
                if (state.collectedCount > 0) {
                    HideFoundToggle(
                        hiding = state.hideFound,
                        onHidingChange = viewModel::setHideFound,
                        noun = COLLECTED_ITEMS
                    )
                }
            }
        }
        HorizontalDivider()

        if (state.isEmpty) {
            Text(
                text = "Nothing here is at risk on this game version. Switch to the International / " +
                    "HD Remaster version in Settings to also see Dark-Aeon-guarded items.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }

        if (!state.isEmpty && state.stages.isEmpty() && state.hiddenCount > 0) {
            Text(
                text = "Everything at risk is collected.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }

        LazyColumn {
            items(rows, key = { it.key }) { row ->
                when (row) {
                    is TimelineRow.Stage -> SectionHeader(row.label)
                    is TimelineRow.Entry -> {
                        val entry = row.entry
                        ChecklistItemRow(
                            item = entry.item,
                            onCheckedChange = {},
                            onLongPress = {},
                            trackProgress = false,
                            // The row opens the item in its own list; ticking has a checkbox of its
                            // own, which writes to that list, so the two taps never mean the same.
                            onClick = { onOpen(entry.categoryId, entry.item.id) },
                            onClickLabel = "Open in ${entry.categoryLabel}",
                            onTickInPlace = if (entry.canTick) {
                                { collected -> viewModel.setCollected(entry, collected) }
                            } else {
                                null
                            },
                            sourceLabel = entry.categoryLabel
                        )
                        HorizontalDivider()
                    }
                }
            }

            if (state.hiddenCount > 0) {
                item(key = "hidden_found") {
                    HiddenFoundNote(
                        count = state.hiddenCount,
                        noun = COLLECTED_ITEMS,
                        onShow = { viewModel.setHideFound(false) }
                    )
                }
            }
        }
    }
}

/** The timeline's word for an entry that is done, matching its "X of Y collected" count. */
private val COLLECTED_ITEMS = FoundNoun("collected item", "collected items")
