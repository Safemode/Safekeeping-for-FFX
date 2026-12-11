package com.safemode.safekeepingforffx.ui.screens.checklist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforffx.FfxApplication
import com.safemode.safekeepingforffx.data.reference.ChecklistCategory
import com.safemode.safekeepingforffx.data.reference.GameVersion
import com.safemode.safekeepingforffx.data.reference.GridCharacter
import com.safemode.safekeepingforffx.data.repository.ChecklistRepository
import com.safemode.safekeepingforffx.data.repository.FavoritesRepository
import com.safemode.safekeepingforffx.data.repository.SettingsRepository
import com.safemode.safekeepingforffx.domain.ChecklistItem
import com.safemode.safekeepingforffx.domain.forVersion
import com.safemode.safekeepingforffx.domain.hidingFound
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * The line a per-character row shows for [character], e.g. "Tidus: 150 to learn". Grouped with a
 * fixed locale so the thousands separator matches the rest of the app's English text.
 */
internal fun characterNote(character: GridCharacter, count: Int): String =
    "${character.displayName}: ${"%,d".format(Locale.US, count)} to learn"

data class ChecklistUiState(
    /** Every item in the category, regardless of the search. Progress is counted from this. */
    val items: List<ChecklistItem> = emptyList(),
    /** What the list actually renders: [items] narrowed by [query], less what [hideFound] holds back. */
    val visibleItems: List<ChecklistItem> = emptyList(),
    /** Whether found items are kept out of view. Only ever true on a list that tracks progress. */
    val hideFound: Boolean = false,
    /** How many found items matching the search are out of view because of [hideFound]. */
    val hiddenCount: Int = 0,
    val query: String = "",
    val foundCount: Int = 0,
    val totalCount: Int = 0,
    val note: String? = null,
    val sort: ChecklistSort = ChecklistSort.DEFAULT,
    /** False for the categories that have only one sensible order, which hides the picker. */
    val canSort: Boolean = false,
    /** Whose ticks are showing, on a per-character list. Null for every other list. */
    val character: GridCharacter? = null,
    val isLoading: Boolean = true
) {
    val isSearching: Boolean get() = query.isNotBlank()
    val hasNoMatches: Boolean get() = isSearching && visibleItems.isEmpty()
}

/** How the list is being looked at, folded into one flow so the main combine stays small. */
private data class ChecklistDisplay(
    val sort: ChecklistSort,
    val hideFound: Boolean,
    val kept: Set<String>
)

/**
 * Drives any [ChecklistCategory]. Every category is structurally the same - a fixed list of
 * reference items plus stored progress - so they share one ViewModel rather than one each.
 */
class ChecklistViewModel(
    private val repository: ChecklistRepository,
    private val settingsRepository: SettingsRepository,
    private val favoritesRepository: FavoritesRepository,
    private val category: ChecklistCategory,
    /**
     * Where the selected character is kept. App-scoped, like the Sphere Grid Planner's session, so
     * leaving a per-character list and coming back finds the same character on screen.
     */
    characterMemory: ChecklistCharacterMemory = ChecklistCharacterMemory()
) : ViewModel() {

    private val _query = MutableStateFlow("")

    /** Whose progress is on screen. Only ever read for a [ChecklistCategory.perCharacter] list. */
    private val character = characterMemory.forCategory(category.id)

    /** Looked up once: the per-character figures never change, only which one is showing. */
    private val countsById = category.items.associate { it.id to it.characterCounts }

    /** Stamps each row with [selected]'s figure. Rows with no figure for them are left as they are. */
    private fun List<ChecklistItem>.withCharacterNotes(selected: GridCharacter) = map { item ->
        val count = countsById[item.id]?.get(selected) ?: return@map item
        item.copy(characterNote = characterNote(selected, count))
    }

    /**
     * The stored ticks for this list, paired with the character they belong to. Switching character
     * swaps the query underneath rather than filtering one combined list, and pairing the two means
     * the picker and the rows can never show different characters, even for a frame mid-switch.
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val progress: Flow<Pair<List<ChecklistItem>, GridCharacter?>> =
        if (category.perCharacter) {
            character.flatMapLatest { selected ->
                repository.observeCategory(category.progressKey(selected), category.items)
                    .map { items -> items.withCharacterNotes(selected) to selected }
            }
        } else {
            repository.observeCategory(category.id, category.items).map { it to null }
        }

    /**
     * Progress and stars are stored apart - one is "have I got this", the other is "keep this where
     * I can find it" - and are merged here rather than in [ChecklistRepository], which would other-
     * wise have to know about a feature that has nothing to do with reference data.
     */
    private val listing = combine(
        progress,
        // Keyed by the list, not the character: a star is shared by every character's copy.
        favoritesRepository.observeCategory(category.id)
    ) { (items, selected), favorites ->
        items.map { it.copy(isFavorite = it.id in favorites) } to selected
    }

    /**
     * Remembered per category, so coming back to a list finds it the way you left it. Read straight
     * from storage rather than mirrored into a local flow, which keeps one source of truth and means
     * a restored backup shows up without the screen being reopened.
     *
     * Categories without a story order are pinned to the default instead of reading anything: they
     * have nothing to offer a stored value, and one left behind by an earlier build shouldn't be
     * able to reorder a list the picker can no longer reach.
     */
    private val sort: Flow<ChecklistSort> =
        if (category.hasStoryOrder) {
            settingsRepository.checklistSort(category.id)
                .map { ChecklistSort.fromStored(it) }
                // DataStore republishes on every write, so without this an unrelated setting
                // changing would rebuild the whole list.
                .distinctUntilChanged()
        } else {
            flowOf(ChecklistSort.DEFAULT)
        }

    /**
     * Remembered per list, like the sort. A reference list has nothing to find, so it never reads a
     * stored value.
     */
    private val hideFound: Flow<Boolean> =
        if (category.trackProgress) {
            settingsRepository.hideFound(category.id).distinctUntilChanged()
        } else {
            flowOf(false)
        }

    /**
     * Found items that stay on screen while [hideFound] is on: the ones ticked on this visit and the
     * one a link opened the list on. Scoped to this ViewModel, so leaving the list lets them go.
     */
    private val keptVisible = MutableStateFlow<Set<String>>(emptySet())

    private val display = combine(sort, hideFound, keptVisible, ::ChecklistDisplay)

    val uiState = combine(
        listing,
        settingsRepository.gameVersion,
        _query,
        display
    ) { (items, selected), version, query, (sort, hide, kept) ->
        val adjusted = items.map { it.forVersion(version) }.inOrder(sort)
        val visible = adjusted
            .filter { it.matches(query) }
            .hidingFound(hide, kept, id = { it.id }, isFound = { it.isChecked })
        ChecklistUiState(
            items = adjusted,
            visibleItems = visible.shown,
            hideFound = hide,
            hiddenCount = visible.hiddenCount,
            query = query,
            // Counted from the whole list, not the filtered one: searching narrows what you see,
            // it doesn't change how much of the category you've collected.
            // Derived, never stored - a persisted counter is a desync bug waiting to happen.
            foundCount = adjusted.count { it.isChecked },
            totalCount = adjusted.size,
            note = noteFor(version),
            sort = sort,
            canSort = category.hasStoryOrder,
            character = selected,
            isLoading = false
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChecklistUiState(
            totalCount = category.items.size,
            // Settled up front so the picker doesn't pop in a frame after the list.
            canSort = category.hasStoryOrder,
            // Also settled up front, so the character picker is there from the first frame.
            character = if (category.perCharacter) character.value else null
        )
    )

    /**
     * Turning it either way starts afresh: switched on, it hides everything found, including what was
     * ticked a moment ago.
     */
    fun setHideFound(hide: Boolean) {
        if (!category.trackProgress) return
        keptVisible.value = emptySet()
        viewModelScope.launch { settingsRepository.setHideFound(category.id, hide) }
    }

    /** Keeps [itemId] on screen while found items are hidden, for a link that opens the list on it. */
    fun reveal(itemId: String) {
        keptVisible.update { it + itemId }
    }

    /** No-op for categories without story stages, so the screen can call it unconditionally. */
    fun setSort(sort: ChecklistSort) {
        if (!category.hasStoryOrder) return
        viewModelScope.launch { settingsRepository.setChecklistSort(category.id, sort.name) }
    }

    /**
     * Every field the row can show is searchable, so "Besaid", "sigil" and a player's name all
     * find something. Blank query matches everything.
     */
    private fun ChecklistItem.matches(query: String): Boolean {
        val needle = query.trim()
        if (needle.isEmpty()) return true
        return sequenceOf(title, location, detail, section, tag, stageNote)
            .any { it?.contains(needle, ignoreCase = true) == true }
    }

    /** Scoped to this ViewModel, which is keyed by category, so a search never leaks across lists. */
    fun setQuery(query: String) {
        _query.update { query }
    }

    private fun noteFor(version: GameVersion): String? =
        listOfNotNull(
            category.note,
            category.darkAeonNote.takeIf { version.hasDarkAeons }
        ).joinToString(" ").ifBlank { null }

    /**
     * Writes straight to the database and lets Room's Flow push the change back. One source of
     * truth, so the checkbox can never disagree with what was actually saved.
     */
    fun setChecked(itemId: String, checked: Boolean) {
        val key = currentProgressKey()
        // Stays in view until the list is left, even while found items are hidden, so a tick never
        // pulls the row out from under the thumb or shifts the rows below into its place.
        if (checked) keptVisible.update { it + itemId }
        viewModelScope.launch {
            repository.setChecked(key, itemId, checked)

            // Only lists with a completion item pay for the extra read. Read back from storage
            // after the write rather than from uiState, so two quick taps can't each see a list
            // missing the other's tick and leave the completion item out of step.
            val completionId = category.completionItemId ?: return@launch
            val checkedIds = repository.observeCategory(key, category.items).first()
                .filter { it.isChecked }
                .mapTo(HashSet()) { it.id }
            category.completionUpdate(checkedIds, itemId)?.let { complete ->
                // Ticked on the player's behalf by the tick they just made, so it stays too.
                if (complete) keptVisible.update { it + completionId }
                repository.setChecked(key, completionId, complete)
            }
        }
    }

    /** Same one-source-of-truth path as [setChecked]: write it, let the Flow bring it back. */
    fun setFavorite(itemId: String, favorite: Boolean) {
        viewModelScope.launch {
            favoritesRepository.setFavorite(category.id, itemId, favorite)
        }
    }

    /**
     * Unchecks this list only - and on a per-character list, only the selected character's copy.
     * Caller must confirm with the user first - this cannot be undone.
     */
    fun resetCategory() {
        val key = currentProgressKey()
        viewModelScope.launch { repository.clearCategory(key) }
    }

    /** No-op for a list that isn't per character, so the screen can call it unconditionally. */
    fun setCharacter(selected: GridCharacter) {
        if (category.perCharacter) character.value = selected
    }

    /**
     * Read when the box is tapped rather than when the write lands, so a tick made just before
     * switching character still goes to the character it was made for.
     */
    private fun currentProgressKey(): String = category.progressKey(character.value)

    companion object {
        fun factory(category: ChecklistCategory) = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                        as FfxApplication
                ChecklistViewModel(
                    app.container.checklistRepository,
                    app.container.settingsRepository,
                    app.container.favoritesRepository,
                    category,
                    app.container.checklistCharacterMemory
                )
            }
        }
    }
}
