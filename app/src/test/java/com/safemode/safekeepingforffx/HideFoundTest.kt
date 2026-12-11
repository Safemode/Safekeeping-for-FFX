package com.safemode.safekeepingforffx

import com.safemode.safekeepingforffx.data.reference.Caution
import com.safemode.safekeepingforffx.domain.ChecklistItem
import com.safemode.safekeepingforffx.domain.hidingFound
import com.safemode.safekeepingforffx.ui.screens.missables.TimelineItem
import com.safemode.safekeepingforffx.ui.screens.missables.TimelineStage
import com.safemode.safekeepingforffx.ui.screens.missables.withoutCollected
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * "Hide found" takes found entries out of view without touching what is counted, keeps in view the
 * ones the player is still working with, and says how many it held back.
 */
class HideFoundTest {

    private data class Entry(val id: String, val found: Boolean)

    private val entries = listOf(
        Entry("a", found = true),
        Entry("b", found = false),
        Entry("c", found = true),
        Entry("d", found = false)
    )

    private fun List<Entry>.hiding(hide: Boolean, kept: Set<String> = emptySet()) =
        hidingFound(hide, kept, id = { it.id }, isFound = { it.found })

    @Test
    fun `with hiding off everything shows and nothing is held back`() {
        val result = entries.hiding(hide = false)
        assertEquals(entries, result.shown)
        assertEquals(0, result.hiddenCount)
    }

    @Test
    fun `with hiding on found entries drop out and are counted`() {
        val result = entries.hiding(hide = true)
        assertEquals(listOf("b", "d"), result.shown.map { it.id })
        assertEquals(2, result.hiddenCount)
    }

    @Test
    fun `a kept entry stays in view although found, in its place`() {
        val result = entries.hiding(hide = true, kept = setOf("c"))
        assertEquals(listOf("b", "c", "d"), result.shown.map { it.id })
        assertEquals(1, result.hiddenCount)
    }

    @Test
    fun `keeping an unfound entry changes nothing`() {
        val result = entries.hiding(hide = true, kept = setOf("b"))
        assertEquals(listOf("b", "d"), result.shown.map { it.id })
        assertEquals(2, result.hiddenCount)
    }

    private fun timelineItem(id: String, collected: Boolean) = TimelineItem(
        categoryId = "cat",
        categoryLabel = "Cat",
        item = ChecklistItem(
            id = id,
            title = id,
            location = "",
            detail = "",
            caution = Caution.Missable,
            isChecked = collected
        )
    )

    @Test
    fun `the timeline drops collected items and the stages they empty`() {
        val stages = listOf(
            TimelineStage("Besaid", listOf(timelineItem("b1", collected = true))),
            TimelineStage(
                "Luca",
                listOf(timelineItem("l1", collected = true), timelineItem("l2", collected = false))
            ),
            TimelineStage("Home", listOf(timelineItem("h1", collected = false)))
        )

        val hidden = stages.withoutCollected()

        assertEquals(listOf("Luca", "Home"), hidden.map { it.label })
        assertEquals(listOf("l2"), hidden.first().items.map { it.item.id })
    }

    @Test
    fun `an item ticked on the timeline stays in view while collected ones are hidden`() {
        val ticked = timelineItem("b1", collected = true)
        val stages = listOf(
            TimelineStage("Besaid", listOf(ticked)),
            TimelineStage("Luca", listOf(timelineItem("l1", collected = true)))
        )

        val hidden = stages.withoutCollected(kept = setOf(ticked.key))

        assertEquals(listOf("Besaid"), hidden.map { it.label })
        assertEquals(listOf("b1"), hidden.single().items.map { it.item.id })
    }
}
