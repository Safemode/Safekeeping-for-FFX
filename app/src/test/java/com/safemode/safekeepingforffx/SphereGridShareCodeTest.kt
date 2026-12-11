package com.safemode.safekeepingforffx

import com.safemode.safekeepingforffx.data.reference.GridCharacter
import com.safemode.safekeepingforffx.data.reference.GridType
import com.safemode.safekeepingforffx.data.reference.NodeContent
import com.safemode.safekeepingforffx.data.reference.NodeType
import com.safemode.safekeepingforffx.data.reference.RouteEvent
import com.safemode.safekeepingforffx.data.reference.SphereGridBuild
import com.safemode.safekeepingforffx.data.reference.SphereGridBuildCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The short sharing code has to carry exactly what the JSON code does, timeline order included,
 * while being short enough to paste into a message. JSON codes from older versions must still
 * import, and a build the short form can't express must still be shareable.
 */
class SphereGridShareCodeTest {

    private fun share(build: SphereGridBuild): String = SphereGridBuildCodec.encodeForSharing(build)

    private fun roundTrip(build: SphereGridBuild): SphereGridBuild =
        SphereGridBuildCodec.decode(share(build)).getOrThrow()

    /** Every character walking 80 nodes, in the back-and-forth steps a real path takes. */
    private fun wholeParty(gridType: GridType): SphereGridBuild {
        val prefix = gridType.idPrefix
        val events = ArrayList<RouteEvent>()
        GridCharacter.entries.forEachIndexed { index, character ->
            var node = 100 + index * 90
            repeat(80) { step ->
                node += if (step % 5 == 4) -3 else 2
                events += RouteEvent.Activate(character, "$prefix$node")
            }
            events += RouteEvent.Edit("$prefix${node + 1}", NodeContent.Attribute(NodeType.STRENGTH, 4))
        }
        return SphereGridBuild(gridType, events, name = "Whole party")
    }

    @Test
    fun interleavedTimelineRoundTrips() {
        val build = SphereGridBuild(
            GridType.STANDARD,
            events = listOf(
                RouteEvent.Activate(GridCharacter.TIDUS, "n1"),
                RouteEvent.Edit("n7", NodeContent.Attribute(NodeType.MAGIC, 4)),
                RouteEvent.Activate(GridCharacter.TIDUS, "n7"),
                RouteEvent.Activate(GridCharacter.YUNA, "n3"),
                RouteEvent.Activate(GridCharacter.TIDUS, "n2"),
                RouteEvent.Edit("n30", NodeContent.Ability("Firaga", NodeType.BLACK_MAGIC)),
                RouteEvent.Edit("n31", NodeContent.Empty),
                RouteEvent.Activate(GridCharacter.YUNA, "n40")
            ),
            name = "Tidus opener"
        )
        val code = share(build)
        assertTrue(code, code.startsWith("FFX:"))
        assertEquals(build, roundTrip(build))
    }

    @Test
    fun wholePartyRoundTripsOnBothGrids() {
        for (gridType in GridType.entries) {
            val build = wholeParty(gridType)
            assertEquals(build, roundTrip(build))
        }
    }

    @Test
    fun noNameStaysNoName() {
        val build = SphereGridBuild(
            GridType.EXPERT,
            events = listOf(RouteEvent.Activate(GridCharacter.RIKKU, "x5"))
        )
        assertEquals(null, roundTrip(build).name)
        assertEquals("", roundTrip(build.copy(name = "")).name)
    }

    @Test
    fun isMuchShorterThanJson() {
        val build = wholeParty(GridType.STANDARD)
        val json = SphereGridBuildCodec.encode(build)
        val code = share(build)
        assertTrue("${code.length} vs ${json.length}", code.length * 8 < json.length)
    }

    @Test
    fun jsonCodesStillImport() {
        val build = wholeParty(GridType.EXPERT)
        assertEquals(build, SphereGridBuildCodec.decode(SphereGridBuildCodec.encode(build)).getOrThrow())
    }

    @Test
    fun idsWithoutANumberAreSharedAsJson() {
        val build = SphereGridBuild(
            GridType.STANDARD,
            events = listOf(
                RouteEvent.Activate(GridCharacter.TIDUS, "n1"),
                RouteEvent.Activate(GridCharacter.TIDUS, "n01"),
                RouteEvent.Activate(GridCharacter.TIDUS, "start")
            )
        )
        val code = share(build)
        assertTrue(code, code.startsWith("{"))
        assertEquals(build, SphereGridBuildCodec.decode(code).getOrThrow())
    }

    @Test
    fun spacesLineBreaksAndCaseInThePrefixAreTolerated() {
        val build = wholeParty(GridType.STANDARD)
        val code = share(build)
        val mangled = "  ffx:" + code.removePrefix("FFX:").chunked(40).joinToString("\n ") + "\n"
        assertEquals(build, SphereGridBuildCodec.decode(mangled).getOrThrow())
    }

    @Test
    fun brokenCodesAreRejected() {
        val code = share(wholeParty(GridType.STANDARD))
        assertTrue(SphereGridBuildCodec.decode("FFX:").isFailure)
        assertTrue(SphereGridBuildCodec.decode("FFX:not a code at all").isFailure)
        assertTrue(SphereGridBuildCodec.decode(code.dropLast(10)).isFailure)
        assertTrue(SphereGridBuildCodec.decode(code.take(30)).isFailure)
    }
}
