package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandPreview16Test {
    @Test fun theDebugIslandAdvancesWorkTimeButNotWhenOnlyJumpingTheClock(){
        val lab=IslandDebugLab(23)
        assertEquals(0L,lab.state.islandMillis)
        lab.tick(500L,60)
        assertEquals(30_000L,lab.state.islandMillis)
        lab.tomorrow()
        assertEquals(30_000L,lab.state.islandMillis)
    }
    @Test fun roomHasClearanceFromRestAnchorAndASeparateCutaway(){
        assertTrue(IslandCabin.REST_D>IslandCabin.FRONT_D+.35f)
        assertTrue(IslandCabin.REST_D+1.30f<IslandCabin.BACK_D)
        val standing=requireNotNull(IslandCabin.mesh("cabin_walls"))
        val sleeping=requireNotNull(IslandCabin.mesh("cabin_walls_cut"))
        assertTrue(sleeping.triangleCount<standing.triangleCount)
        assertTrue(IslandCabin.LEAF_TOP<IslandCabin.BED_TOP)
    }
}
