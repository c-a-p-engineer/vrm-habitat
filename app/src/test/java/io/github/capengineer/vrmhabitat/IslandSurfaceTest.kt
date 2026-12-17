package io.github.capengineer.vrmhabitat

import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class IslandSurfaceTest {
    @Test fun eachOutdoorPairGlidesWithoutJump() {
        for(from in FieldTravel.regions)for(to in FieldTravel.regions){
            val g=IslandSurface.Glide()
            val start=g.snap(from).center
            var p=start
            for(i in 0..400){
                val f=g.advance(from,to,.016f)
                assertTrue(hypot(f.center.x-p.x,f.center.d-p.d)<.25f)
                p=f.center
            }
            assertEquals(IslandSurface.origin(to),p)
        }
    }
    @Test fun caveSwitchesToSeparateMeshAndRetargetNeverJumps() {
        val g=IslandSurface.Glide()
        g.snap(HouseZone.SEA)
        repeat(50){g.advance(HouseZone.SEA,HouseZone.MOUNTAIN,.016f)}
        val before=g.advance(HouseZone.SEA,HouseZone.MOUNTAIN,0f).center
        assertEquals(before,g.advance(HouseZone.SEA,HouseZone.GARDEN,0f).center)
        assertFalse(g.advance(HouseZone.GARDEN,HouseZone.CAVE,.016f).moving)
    }
    @Test fun freshMapsNeverShowCompletedHouseOrBridgeAndSeedsKeepCorrectPin() {
        val sites=mutableSetOf<IslandSandbox.Site>()
        for(i in 0L..127L){
            val fresh=IslandSandbox.start(i)
            val a=IslandSurface.map(fresh,null)
            assertNull(a.site);assertFalse(a.shelter);assertEquals(0,a.crossing)
            val site=IslandSandbox.siteCandidate(fresh);sites+=site
            val claimed=IslandSurface.map(fresh.copy(site=site,shelter=true,bridgeStage=2),HouseZone.CAVE)
            assertEquals(HouseZone.CAVE,claimed.current);assertTrue(claimed.shelter)
            assertEquals(site.zone,claimed.site);assertEquals(2,claimed.crossing)
        }
        assertEquals(3,sites.size)
    }
}
