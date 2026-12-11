package com.safemode.safekeepingforffx.data.repository

import com.safemode.safekeepingforffx.data.local.ChecklistProgressDao
import com.safemode.safekeepingforffx.data.local.ChecklistProgressEntity
import com.safemode.safekeepingforffx.data.reference.ChecklistCategory
import com.safemode.safekeepingforffx.data.reference.ReferenceItem
import com.safemode.safekeepingforffx.domain.ChecklistItem
import com.safemode.safekeepingforffx.domain.ProgressCount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/**
 * Joins compiled-in reference data with stored progress. The join happens in Kotlin rather than
 * SQL because the two halves deliberately live in different places - see [ChecklistProgressEntity].
 */
class ChecklistRepository(private val dao: ChecklistProgressDao) {

    fun observeCategory(
        categoryId: String,
        reference: List<ReferenceItem>
    ): Flow<List<ChecklistItem>> =
        dao.observeCategory(categoryId).map { rows ->
            val checked = rows.filter { it.isChecked }.mapTo(HashSet()) { it.itemId }
            reference.map { item ->
                ChecklistItem(
                    id = item.id,
                    title = item.title,
                    location = item.location,
                    detail = item.detail,
                    caution = item.caution,
                    isChecked = item.id in checked,
                    section = item.section,
                    tag = item.tag,
                    imageRes = item.imageRes,
                    storyStage = item.storyStage,
                    stageNote = item.stageNote
                )
            }
        }

    /**
     * The list with an item ticked only when it is ticked under every one of the list's progress
     * keys. For a per-character list that means every character has it; any other list has one key,
     * so this is just its own ticks. For views that show a list once rather than per character, such
     * as the Missables Timeline - the same rule Favorites uses for a starred entry.
     */
    fun observeCategoryEverywhere(category: ChecklistCategory): Flow<List<ChecklistItem>> =
        combine(category.progressKeys.map { key -> observeCategory(key, category.items) }) { perKey ->
            // Every key's list is built from the same reference items, in the same order.
            perKey.first().mapIndexed { index, item ->
                item.copy(isChecked = perKey.all { it[index].isChecked })
            }
        }

    /**
     * Found and total for a whole list, across every key its progress is spread over - so a
     * per-character list counts each character's ticks against each character's copy of it, and
     * Overdrive Modes reads out of 7 x 17. Shared by Home and the drawer so the two can't drift.
     */
    fun observeProgress(category: ChecklistCategory): Flow<ProgressCount> =
        combine(category.progressKeys.map { key -> observeCategory(key, category.items) }) { perKey ->
            ProgressCount(
                found = perKey.sumOf { items -> items.count { it.isChecked } },
                total = perKey.sumOf { it.size }
            )
        }

    /**
     * Which items are ticked, in every category at once, as category id to item ids. Unticking
     * deletes nothing - a row can exist with `isChecked = false` - so absence from this map means
     * "not ticked" whether or not the item was ever touched.
     */
    fun observeCheckedByCategory(): Flow<Map<String, Set<String>>> =
        dao.observeChecked().map { rows ->
            rows.groupBy({ it.categoryId }, { it.itemId }).mapValues { (_, ids) -> ids.toSet() }
        }

    suspend fun setChecked(categoryId: String, itemId: String, checked: Boolean) {
        dao.upsert(
            ChecklistProgressEntity(
                categoryId = categoryId,
                itemId = itemId,
                isChecked = checked,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    /**
     * Ticks or unticks [itemId] in [category], stored under progress [key], and keeps the list's
     * completion item in step - the one entry that counts as found once every other entry is. Every
     * screen that ticks an item goes through here, so a tick made from the Missables Timeline or
     * Favorites completes a list exactly as one made in the list itself does.
     *
     * The completion check reads back from storage after the write rather than from what a screen
     * last drew, so two quick taps can't each see a list missing the other's tick.
     */
    suspend fun setChecked(
        category: ChecklistCategory,
        key: String,
        itemId: String,
        checked: Boolean
    ) {
        setChecked(key, itemId, checked)
        val completionId = category.completionItemId ?: return
        val checkedIds = observeCategory(key, category.items).first()
            .filter { it.isChecked }
            .mapTo(HashSet()) { it.id }
        category.completionUpdate(checkedIds, itemId)?.let { complete ->
            setChecked(key, completionId, complete)
        }
    }

    suspend fun clearCategory(categoryId: String) = dao.clearCategory(categoryId)
}
