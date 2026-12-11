package com.safemode.safekeepingforffx.ui.screens.monsterarena

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforffx.FfxApplication
import com.safemode.safekeepingforffx.data.reference.CreationProgress
import com.safemode.safekeepingforffx.data.reference.MAX_CAPTURES
import com.safemode.safekeepingforffx.data.reference.MONSTER_ARENA_ID
import com.safemode.safekeepingforffx.data.reference.Monster
import com.safemode.safekeepingforffx.data.reference.carriesItem
import com.safemode.safekeepingforffx.data.reference.computeCreationProgress
import com.safemode.safekeepingforffx.data.reference.creationCaptureTargets
import com.safemode.safekeepingforffx.data.reference.creationKind
import com.safemode.safekeepingforffx.data.reference.matchesSearch
import com.safemode.safekeepingforffx.data.repository.FavoritesRepository
import com.safemode.safekeepingforffx.data.repository.MonsterArenaRepository
import com.safemode.safekeepingforffx.data.repository.SettingsRepository
import com.safemode.safekeepingforffx.domain.hidingFound
import com.safemode.safekeepingforffx.domain.ProgressCount
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One fiend plus how many of it the player has caught. */
data class MonsterCapture(val monster: Monster, val count: Int) {
    val isComplete: Boolean get() = count >= MAX_CAPTURES
}

/** One fiend a creation's auto-capture would raise, and the count it would raise it to. */
data class AutoCaptureFiend(val id: String, val name: String, val amount: Int)

/**
 * Everything a creation's auto-capture needs: which fiends it would set and to what. Only ever
 * built for creations won by capturing, so a non-null entry is also the signal that the lock is
 * worth making tappable at all.
 */
data class CreationAutoCapture(
    val creationId: String,
    val creationName: String,
    val fiends: List<AutoCaptureFiend>
) {
    /** The single amount every fiend is raised to, or null on the rare mix (none in the data). */
    val uniformAmount: Int? get() = fiends.map { it.amount }.distinct().singleOrNull()

    val targets: Map<String, Int> get() = fiends.associate { it.id to it.amount }
}

/**
 * A fiend raised straight to [MAX_CAPTURES] by a long-press, with the count it had before, so the
 * screen can offer to put it back.
 */
data class FilledUp(val monsterId: String, val name: String, val previous: Int)

/** The free-text search and the item filter, carried together so one [combine] can take both. */
private data class Filters(val query: String, val item: String?)

/** Whether fully captured fiends are hidden, and which stay in view regardless. */
private data class HideFound(val hide: Boolean, val kept: Set<String>)

data class MonsterArenaUiState(
    val isLoading: Boolean = true,
    val query: String = "",
    /**
     * An item the list is narrowed to, set when an item list row sent you here. Unlike [query] it
     * matches whole items only, so Potion doesn't drag in the Hi-Potions.
     */
    val itemFilter: String? = null,
    /** Ordered by area, in the order the areas appear in the source file. */
    val byArea: Map<String, List<MonsterCapture>> = emptyMap(),
    /**
     * Live unlock state for every creation, keyed by its monster id. Computed over the full fiend
     * list, not the filtered view, so a creation still knows it is unlocked while a search hides
     * the fiends that unlocked it.
     */
    val creationProgress: Map<String, CreationProgress> = emptyMap(),
    /**
     * Auto-capture data for each capture-based creation, keyed by its id. A creation missing from
     * this map (the conquest-gated originals) simply keeps an inert lock.
     */
    val autoCaptures: Map<String, CreationAutoCapture> = emptyMap(),
    val capturedCount: Int = 0,
    val totalCount: Int = 0,
    /**
     * Fully captured against capturable, per area, over every fiend rather than the filtered view, so
     * an area's header keeps its true count while a search or "hide found" thins its rows.
     */
    val areaProgress: Map<String, ProgressCount> = emptyMap(),
    /** Any count above zero, which is what makes a reset worth offering. */
    val hasProgress: Boolean = false,
    /** Ids of the starred fiends, so each row can draw its own star. */
    val favorites: Set<String> = emptySet(),
    /** Whether fully captured fiends are kept out of view. Creations always stay. */
    val hideFound: Boolean = false,
    /** How many fully captured fiends passing the search and item filter are out of view. */
    val hiddenCount: Int = 0
) {
    val isSearching: Boolean get() = query.isNotBlank()

    /** True while anything at all is narrowing the list, which is what an empty result means. */
    val isFiltered: Boolean get() = isSearching || itemFilter != null
    val hasNoMatches: Boolean get() = (isFiltered || hiddenCount > 0) && byArea.isEmpty()
    val isEmpty: Boolean get() = !isLoading && totalCount == 0
}

class MonsterArenaViewModel(
    private val repository: MonsterArenaRepository,
    private val favoritesRepository: FavoritesRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _query = MutableStateFlow("")
    private val _itemFilter = MutableStateFlow<String?>(null)
    private val monsters = MutableStateFlow<List<Monster>>(emptyList())
    private val loaded = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            monsters.value = runCatching { repository.monsters() }.getOrDefault(emptyList())
            loaded.value = true
        }
    }

    private val filters = combine(_query, _itemFilter) { query, item -> Filters(query, item) }

    /**
     * Fiends that stay in view while fully captured ones are hidden: the ones counted up on this
     * visit, so a fiend reaching ten doesn't vanish mid-tap, and the one a favorite opened the arena
     * on. Scoped to this ViewModel, so leaving the arena lets them go.
     */
    private val keptVisible = MutableStateFlow<Set<String>>(emptySet())

    private val hideFound = combine(
        settingsRepository.hideFound(MONSTER_ARENA_ID).distinctUntilChanged(),
        keptVisible,
        ::HideFound
    )

    /** Counts and stars are both per fiend and both stored, so they travel together. */
    private val progress = combine(
        repository.observeCaptures(),
        favoritesRepository.observeCategory(MONSTER_ARENA_ID)
    ) { counts, favorites -> counts to favorites }

    val uiState = combine(
        monsters,
        progress,
        filters,
        loaded,
        hideFound
    ) { all, (counts, favorites), (query, itemFilter), isLoaded, (hide, kept) ->
        val captures = all.map { MonsterCapture(it, counts[it.id] ?: 0) }
        val needle = query.trim()
        // Both narrow at once and independently: the filter says which fiends carry the item, the
        // search then looks inside that. Hiding comes last, so its count says how many of what you
        // asked for are out of view. A creation has no count to complete, so it is never hidden.
        val visible = captures
            .filter { itemFilter == null || it.monster.carriesItem(itemFilter) }
            .filter { needle.isEmpty() || it.monster.matchesSearch(needle) }
            .hidingFound(
                hide,
                kept,
                id = { it.monster.id },
                isFound = { it.monster.isCapturable && it.isComplete }
            )

        val byId = all.associateBy { it.id }
        val autoCaptures = all
            .filter { it.creationKind() != null }
            .mapNotNull { creation ->
                val targets = creationCaptureTargets(creation, all)
                if (targets.isEmpty()) return@mapNotNull null
                // targets keeps file order, so the dialog lists fiends area by area.
                val fiends = targets.mapNotNull { (id, amount) ->
                    byId[id]?.let { AutoCaptureFiend(id, it.name, amount) }
                }
                creation.id to CreationAutoCapture(creation.id, creation.name, fiends)
            }
            .toMap()

        MonsterArenaUiState(
            isLoading = !isLoaded,
            query = query,
            itemFilter = itemFilter,
            // groupBy keeps insertion order, so areas stay in file order.
            byArea = visible.shown.groupBy { it.monster.area },
            creationProgress = computeCreationProgress(all, counts),
            autoCaptures = autoCaptures,
            // Counted over everything, not the filtered view: searching narrows what you see, it
            // doesn't change how much you have caught. Arena creations are excluded because they
            // cannot be captured, so counting them would make the total unreachable.
            capturedCount = captures.count { it.monster.isCapturable && it.isComplete },
            totalCount = captures.count { it.monster.isCapturable },
            // An area of creations alone has nothing to capture, so it gets no count.
            areaProgress = captures
                .filter { it.monster.isCapturable }
                .groupBy { it.monster.area }
                .mapValues { (_, fiends) -> ProgressCount(fiends.count { it.isComplete }, fiends.size) },
            // Any partial count counts: resetting should be offered at 3 of 10, not only at 10.
            hasProgress = captures.any { it.count > 0 },
            favorites = favorites,
            hideFound = hide,
            hiddenCount = visible.hiddenCount
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MonsterArenaUiState()
    )

    val query = _query.asStateFlow()

    fun setQuery(value: String) {
        _query.update { value }
    }

    /** Null shows every fiend again. Kept apart from the search so each can be cleared alone. */
    fun setItemFilter(item: String?) {
        _itemFilter.update { item?.takeIf { it.isNotBlank() } }
    }

    /**
     * [delta] is +1 or -1; the repository clamps to 0..[MAX_CAPTURES]. Only the delta is passed, not
     * a new total worked out from [capture]'s count: that count is whatever the screen last drew, so
     * two quick taps would both compute the same total and one would be lost.
     */
    fun adjust(capture: MonsterCapture, delta: Int) {
        // Counting a fiend up keeps it in view for the rest of the visit, even once it reaches ten.
        if (delta > 0) keptVisible.update { it + capture.monster.id }
        viewModelScope.launch {
            repository.adjustCount(capture.monster.id, delta)
        }
    }

    private val fillEvents = Channel<FilledUp>(Channel.BUFFERED)

    /** One per long-press fill, for the screen's undo message. */
    val filledUp: Flow<FilledUp> = fillEvents.receiveAsFlow()

    /**
     * Raises a fiend straight to [MAX_CAPTURES], for a long-press: catching ten of something is often
     * done in one sitting, and ten taps on + is a lot of taps. Does nothing for a creation or a fiend
     * already at ten. Reports the count it had, so the screen can offer to put it back.
     */
    fun fillUp(capture: MonsterCapture) {
        if (!capture.monster.isCapturable || capture.isComplete) return
        keptVisible.update { it + capture.monster.id }
        viewModelScope.launch {
            repository.captureAtLeast(mapOf(capture.monster.id to MAX_CAPTURES))
            fillEvents.send(FilledUp(capture.monster.id, capture.monster.name, capture.count))
        }
    }

    /**
     * Puts a long-press fill back to the count the fiend had before it. Set outright rather than
     * stepped back by the amount filled, so a tap on - before Undo doesn't leave it one short.
     */
    fun undoFill(filled: FilledUp) {
        viewModelScope.launch {
            repository.setCount(filled.monsterId, filled.previous)
        }
    }

    /**
     * Fills in exactly the fiends a creation needs, raising each to its required count without
     * lowering any that are already higher. The lock then opens on the next state emission.
     */
    fun autoCapture(auto: CreationAutoCapture) {
        // The fiends it fills in stay in view, the same as ones counted up by hand.
        keptVisible.update { it + auto.targets.keys }
        viewModelScope.launch { repository.captureAtLeast(auto.targets) }
    }

    /**
     * Turning it either way starts afresh: switched on, it hides every fully captured fiend,
     * including ones counted up a moment ago.
     */
    fun setHideFound(hide: Boolean) {
        keptVisible.value = emptySet()
        viewModelScope.launch { settingsRepository.setHideFound(MONSTER_ARENA_ID, hide) }
    }

    /** Keeps [monsterId] in view while fully captured fiends are hidden, for a favorite's link. */
    fun reveal(monsterId: String) {
        keptVisible.update { it + monsterId }
    }

    /** Written straight through, same as a count: the Flow brings the new star back. */
    fun setFavorite(monsterId: String, favorite: Boolean) {
        viewModelScope.launch {
            favoritesRepository.setFavorite(MONSTER_ARENA_ID, monsterId, favorite)
        }
    }

    /**
     * Clears every capture count in this category only. Caller must confirm with the user first -
     * this cannot be undone. Stars are left alone: they are a shortlist, not progress.
     */
    fun resetCaptures() {
        viewModelScope.launch { repository.clearAll() }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                        as FfxApplication
                MonsterArenaViewModel(
                    app.container.monsterArenaRepository,
                    app.container.favoritesRepository,
                    app.container.settingsRepository
                )
            }
        }
    }
}
