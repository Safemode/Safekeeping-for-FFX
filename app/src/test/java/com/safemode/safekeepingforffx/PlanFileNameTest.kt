package com.safemode.safekeepingforffx

import com.safemode.safekeepingforffx.ui.screens.spheregrid.planFileName
import org.junit.Assert.assertEquals
import org.junit.Test

/** A shared plan file is named after the plan, in characters every file system and chat app keeps. */
class PlanFileNameTest {

    @Test
    fun nameBecomesASlug() {
        assertEquals("tidus-opener-ffx-plan.json", planFileName("Tidus opener"))
        assertEquals("yuna-s-route-2-ffx-plan.json", planFileName("  Yuna's route #2! "))
    }

    @Test
    fun noUsableNameFallsBack() {
        assertEquals("ffx-plan.json", planFileName(null))
        assertEquals("ffx-plan.json", planFileName("???"))
    }

    @Test
    fun longNamesAreCut() {
        val name = planFileName("a".repeat(39) + " b" + "c".repeat(30))
        assertEquals("a".repeat(39) + "-ffx-plan.json", name)
    }
}
