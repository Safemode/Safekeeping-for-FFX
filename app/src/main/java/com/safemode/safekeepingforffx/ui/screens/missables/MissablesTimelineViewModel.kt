package com.safemode.safekeepingforffx.ui.screens.missables

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforffx.FfxApplication
import com.safemode.safekeepingforffx.data.reference.ChecklistCategory
import com.safemode.safekeepingforffx.data.reference.GameVersion
import com.safemode.safekeepingforffx.data.repository.ChecklistRepository
import com.safemode.safekeepingforffx.data.repository.SettingsRepository
import com.safemode.safekeepingforffx.domain.ChecklistItem
import com.safemode.safekeepingforffx.domain.forVersion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One flagged item on the timeline, tagged with the list it actually lives in. */
data class TimelineItem(
    val categoryId: String,
    val categoryLabel: String,
    val item: ChecklistItem,
    /**
     * Whether the timeline offers a checkbox for it. False on a per-character list, where a tick
     * belongs to one character and the timeline doesn't say which.
     */
    val canTick: Boolean = true
) {
    /** Unique across the timeline: item ids are only unique within their list. */
    val key: String get() = "$categoryId/${item.id}"
}

/** A story point and everything flagged that becomes reachable at it. */
data class TimelineStage(
    val label: String,
    val items: List<TimelineItem>
)

data class MissablesTimelineUiState(
    /** What the timeline shows: every flagged item, less the collected ones while [hideFound] is on. */
    val stages: List<TimelineStage> = emptyList(),
    val totalCount: Int = 0,
    val collectedCount: Int = 0,
    /** Whether collected items are kept out of view. */
    val hideFound: Boolean = false,
    /** How many collected items are out of view because of [hideFound]. */
    val hiddenCount: Int = 0,
    val isLoading: Boolean = true
) {
    /** Nothing flagged for this version - the whole list is empty rather than mid-load. */
    val isEmpty: Boolean get() = !isLoading && totalCount == 0
}

/** The story point that holds everything with no stage set - kept last. */
const val UNSTAGED_LABEL = "Not tied to a stage"

/**
 * The key the timeline's "hide collected" choice is stored under. Not a category id - the timeline
 * owns no list of its own - so it is named here, apart from them.
 */
const val MISSABLES_TIMELINE_LIST_ID = "missables_timeline"

/**
 * The timeline with collected items taken out, and any stage that leaves empty dropped with them.
 * Items whose [TimelineItem.key] is in [kept] stay although collected: the ones ticked here on this
 * visit, so a row doesn't vanish from under the thumb that ticked it. Pure, like
 * [buildTimelineStages], so it can be tested on its own.
 */
fun List<TimelineStage>.withoutCollected(kept: Set<String> = emptySet()): List<TimelineStage> =
    mapNotNull { stage ->
        stage.items
            .filterNot { it.item.isChecked && it.key !in kept }
            .takeIf { it.isNotEmpty() }
            ?.let { stage.copy(items = it) }
    }

/**
 * Pure transform behind the timeline, factored out of the ViewModel so it can be tested without a
 * database or Android at all: given the flagged items and the game version, produce the stage
 * groups in story order.
 *
 * Applies the version first, then keeps only what still carries a caution - so a Guarded item on the
 * PS2 release, whose caution [forVersion] strips, correctly drops out here.
 */
fun buildTimelineStages(items: List<TimelineItem>, version: GameVersion): List<TimelineStage> {
    val flagged = items
        .map { it.copy(item = it.item.forVersion(version)) }
        .filter { it.item.caution != null }

    val ordered = flagged.sortedWith(
        compareBy(
            { it.item.storyStage?.ordinal ?: Int.MAX_VALUE },
            { it.categoryLabel },
            { it.item.title }
        )
    )

    // groupBy keeps first-seen order, and the list is already in stage order, so the unstaged bucket
    // (storyStage == null, sorted last) lands at the bottom on its own.
    return ordered
        .groupBy { it.item.storyStage }
        .map { (stage, entries) -> TimelineStage(stage?.label ?: UNSTAGED_LABEL, entries) }
}

/**
 * Gathers everything the other checklists have flagged - permanently [com.safemode.safekeepingforffx
 * .data.reference.Caution.Missable] or Dark-Aeon-guarded - into one view, ordered by when in the
 * story it first becomes reachable. It stores nothing of its own: the checked state is read straight
 * from each source list through [ChecklistRepository], so ticking an item off in its own list shows
 * up here too, and the reverse.
 *
 * Guarded items drop out on the original PS2 release for the same reason they do everywhere else in
 * the app - no Dark Aeons there - via [ChecklistItem.forVersion], so this list is honest per version.
 */
class MissablesTimelineViewModel(
    private val checklistRepository: ChecklistRepository,
    private val settingsRepository: SettingsRepository,
    categories: List<ChecklistCategory>
) : ViewModel() {

    private val categoriesById = categories.associateBy { it.id }

    /**
     * Items ticked here on this visit, which stay in view while collected items are hidden. Scoped
     * to this ViewModel, so leaving the timeline lets them go.
     */
    private val keptVisible = MutableStateFlow<Set<String>>(emptySet())

    /**
     * Every source category's live progress, folded into one flat list tagged with its origin. The
     * per-category flows are combined rather than read once so a check ticked anywhere updates here.
     * A per-character list counts an item collected only once every character has it.
     */
    private val sourcedItems: Flow<List<TimelineItem>> = combine(
        categories.map { category ->
            checklistRepository.observeCategoryEverywhere(category).map { items ->
                items.map {
                    TimelineItem(category.id, category.label, it, canTick = !category.perCharacter)
                }
            }
        }
    ) { perCategory -> perCategory.toList().flatten() }

    val uiState = combine(
        sourcedItems,
        settingsRepository.gameVersion,
        settingsRepository.hideFound(MISSABLES_TIMELINE_LIST_ID).distinctUntilChanged(),
        keptVisible
    ) { items, version, hide, kept ->
        val stages = buildTimelineStages(items, version)
        val shown = if (hide) stages.withoutCollected(kept) else stages
        // Counted before hiding: what is out of view is still collected, and still flagged.
        MissablesTimelineUiState(
            stages = shown,
            totalCount = stages.sumOf { it.items.size },
            collectedCount = stages.sumOf { stage -> stage.items.count { it.item.isChecked } },
            hideFound = hide,
            hiddenCount = stages.sumOf { it.items.size } - shown.sumOf { it.items.size },
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MissablesTimelineUiState()
    )

    /**
     * Ticks an item from the timeline, through the same path a tick in its own list takes, so its list
     * and any completion item stay in step. Ignored for an item the timeline offers no checkbox for.
     */
    fun setCollected(entry: TimelineItem, collected: Boolean) {
        if (!entry.canTick) return
        val category = categoriesById[entry.categoryId] ?: return
        if (collected) keptVisible.update { it + entry.key }
        viewModelScope.launch {
            checklistRepository.setChecked(category, category.id, entry.item.id, collected)
        }
    }

    /**
     * Turning it either way starts afresh: switched on, it hides everything collected, including what
     * was ticked here a moment ago.
     */
    fun setHideFound(hide: Boolean) {
        keptVisible.value = emptySet()
        viewModelScope.launch { settingsRepository.setHideFound(MISSABLES_TIMELINE_LIST_ID, hide) }
    }

    companion object {
        fun factory(categories: List<ChecklistCategory>) = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                        as FfxApplication
                MissablesTimelineViewModel(
                    app.container.checklistRepository,
                    app.container.settingsRepository,
                    categories
                )
            }
        }
    }
}
