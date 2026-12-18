package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandBambooTest {
    private fun complete(s:IslandSandbox.State,t:IslandSandbox.Task)=
        IslandSandbox.advance(s.copy(active=t,elapsed=t.ms-1),100,true,true,false,1)

    @Test fun gatherNeedsUsableAxeAndStopsAtStockCap() {
        val t=IslandSandbox.Task.GATHER_BAMBOO
        val plain=IslandSandbox.start(42)
        assertEquals(0,complete(plain,t).bamboo)
        val one=complete(plain.copy(axe=true),t)
        assertEquals(1,one.bamboo)
        assertEquals(1,one.wear.axe)
        assertEquals(HouseZone.FOREST,one.journal.last().zone)
        assertEquals(IslandBamboo.STOCK_CAP,complete(one.copy(bamboo=IslandBamboo.STOCK_CAP),t).bamboo)
        val queued=one.copy(active=t,elapsed=t.ms-1)
        val wet=IslandSandbox.advance(queued,100,true,true,true,1)
        assertNull(wet.active)
        assertEquals(one.bamboo,wet.bamboo)
    }

    @Test fun bambooCanReplaceBranchesAndPersistsAcrossLegacyUpgrade() {
        val start=IslandSandbox.start(42).copy(axe=true,branch=1,bamboo=2)
        val stakes=complete(start,IslandSandbox.Task.CUT_STAKES)
        assertEquals(1,stakes.stakes)
        assertEquals(1,stakes.branch)
        assertEquals(1,stakes.bamboo)
        val cabin=start.copy(site=IslandSandbox.Site.GARDEN,houseStage=3,
            wear=IslandDurability.Wear(roof=IslandDurability.ROOF_WEAR_MAX))
        val fixed=complete(cabin,IslandSandbox.Task.REPAIR_HUT)
        assertFalse(fixed.roofLeaks)
        assertEquals(1,fixed.branch)
        assertEquals(1,fixed.bamboo)
        val saved=stakes.copy(bow=true,rawCrab=1,farBankVisited=true)
        val parts=IslandSandbox.encode(saved).split('|')
        assertEquals(saved,IslandSandbox.decode(parts.joinToString("|")))
        val legacy=(listOf("8")+parts.drop(1).dropLast(1)).joinToString("|")
        assertEquals(saved.copy(bamboo=0),IslandSandbox.decode(legacy))
        assertNull(IslandSandbox.decode((parts.dropLast(1)+"4").joinToString("|")))
    }

    @Test fun approachIsReachableButStemsAreSolid() {
        val t=IslandNavigation.Terrain(IslandSandbox.start(42))
        fun forest(p:RoomPoint)=IslandNavigation.world(HouseZone.FOREST,p)
        assertTrue(t.safe(forest(IslandBamboo.approach)))
        assertTrue(IslandBamboo.stems.none { t.safe(forest(RoomPoint(it.x,it.d))) })
        assertTrue(t.route(forest(RoomPoint(.38f,7.62f)),forest(IslandBamboo.approach)).isNotEmpty())
    }
}
