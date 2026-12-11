package com.safemode.safekeepingforffx

import com.safemode.safekeepingforffx.data.reference.GridType
import com.safemode.safekeepingforffx.data.reference.PathMode
import com.safemode.safekeepingforffx.ui.screens.spheregrid.PathPlan
import com.safemode.safekeepingforffx.ui.screens.spheregrid.PathRequest
import com.safemode.safekeepingforffx.ui.screens.spheregrid.openNodeGesture
import com.safemode.safekeepingforffx.ui.screens.spheregrid.summary
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The planner's hints name the gesture that opens a node, which depends on the tap setting: with
 * tap-to-activate on, a tap would activate the node rather than open it.
 */
class PathHintWordingTest {

    /** A plan with nowhere to start: the character has no position on the grid yet. */
    private val noStart = PathPlan(
        request = PathRequest(GridType.STANDARD, fromId = null, toId = null, mode = PathMode.SHORTEST),
        fromId = null,
        path = null
    )

    @Test
    fun `with tap to activate on, the hint says to long-press`() {
        assertEquals("Long-press a node", openNodeGesture(tapActivates = true))
        assertEquals(
            "Pick a start: long-press a node and choose \"Path from here\".",
            noStart.summary(tapActivates = true)
        )
    }

    @Test
    fun `with tap to activate off, the hint says to tap`() {
        assertEquals("Tap a node", openNodeGesture(tapActivates = false))
        assertEquals(
            "Pick a start: tap a node and choose \"Path from here\".",
            noStart.summary(tapActivates = false)
        )
    }
}
