package com.safemode.safekeepingforffx.ui.screens.mix

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.safemode.safekeepingforffx.FfxApplication
import com.safemode.safekeepingforffx.data.reference.MixCombination
import com.safemode.safekeepingforffx.data.reference.MixIngredient
import com.safemode.safekeepingforffx.data.reference.MixResult
import com.safemode.safekeepingforffx.data.reference.MixTable
import com.safemode.safekeepingforffx.data.repository.MixRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Which of the two slots a pick is for. */
enum class MixSlot { FIRST, SECOND }

/**
 * The calculator's two questions, one at a time: what do these two items make, or how do I make this
 * result. Each keeps its own answer, so switching back and forth loses nothing.
 */
enum class MixMode(val label: String) {
    COMBINE("Combine"),
    FIND_RECIPE("Find recipe")
}

data class MixUiState(
    val isLoading: Boolean = true,
    val mode: MixMode = MixMode.COMBINE,
    val ingredients: List<MixIngredient> = emptyList(),
    val results: List<MixResult> = emptyList(),
    val first: MixIngredient? = null,
    val second: MixIngredient? = null,
    val result: MixResult? = null,
    /** The result being looked up in reverse, independent of the two slots. */
    val browsedResult: MixResult? = null,
    val combinations: List<MixCombination> = emptyList()
) {
    val bothChosen: Boolean get() = first != null && second != null

    /** Both picked but the table has no row - say so rather than showing nothing. */
    val isUnknownCombination: Boolean get() = bothChosen && result == null

    /** The import produced nothing, so the screen has nothing to offer. */
    val failedToLoad: Boolean get() = !isLoading && ingredients.isEmpty()
}

/**
 * Pure lookup over the imported table: nothing here is stored or tracked, which is the whole point
 * of this category.
 */
class MixViewModel(private val repository: MixRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(MixUiState())
    val uiState = _uiState.asStateFlow()

    private var table: MixTable = MixTable.EMPTY

    /** The reverse lookup in flight, cancelled when another starts so an older one can't land last. */
    private var browseJob: Job? = null

    init {
        viewModelScope.launch {
            table = runCatching { repository.load() }.getOrDefault(MixTable.EMPTY)
            _uiState.update {
                it.copy(
                    isLoading = false,
                    ingredients = table.ingredients,
                    results = table.results
                )
            }
        }
    }

    /**
     * Reverse lookup. Grouping runs off the main thread: the busiest result covers several hundred
     * pairs, which is quick but not free. A new lookup cancels the one before it, so two quick taps
     * always end on the result tapped last rather than whichever grouping happened to finish last.
     */
    fun browse(result: MixResult) {
        browseJob?.cancel()
        browseJob = viewModelScope.launch {
            val combinations = withContext(Dispatchers.Default) {
                table.combinationsFor(result.id)
            }
            _uiState.update { it.copy(browsedResult = result, combinations = combinations) }
        }
    }

    fun stopBrowsing() {
        browseJob?.cancel()
        _uiState.update { it.copy(browsedResult = null, combinations = emptyList()) }
    }

    fun setMode(mode: MixMode) {
        _uiState.update { it.copy(mode = mode) }
    }

    /**
     * Fills one slot. The reverse lookup is left alone: the two modes show one at a time, so a pair
     * that makes something else can no longer appear under a lookup it contradicts.
     */
    fun choose(slot: MixSlot, ingredient: MixIngredient) {
        _uiState.update { current ->
            val updated = when (slot) {
                MixSlot.FIRST -> current.copy(first = ingredient)
                MixSlot.SECOND -> current.copy(second = ingredient)
            }
            updated.copy(result = resultFor(updated.first, updated.second))
        }
    }

    /**
     * Loads one pair from a reverse lookup into the slots and switches to Combine, so the player
     * sees the pair they picked and what it makes, the way they would have entered it by hand.
     */
    fun useCombination(anchor: MixIngredient, partner: MixIngredient) {
        _uiState.update { current ->
            current.copy(
                mode = MixMode.COMBINE,
                first = anchor,
                second = partner,
                result = resultFor(anchor, partner)
            )
        }
    }

    fun clear() {
        _uiState.update { it.copy(first = null, second = null, result = null) }
    }

    private fun resultFor(first: MixIngredient?, second: MixIngredient?): MixResult? =
        if (first == null || second == null) null else table.resultFor(first.id, second.id)

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY]
                        as FfxApplication
                MixViewModel(app.container.mixRepository)
            }
        }
    }
}
