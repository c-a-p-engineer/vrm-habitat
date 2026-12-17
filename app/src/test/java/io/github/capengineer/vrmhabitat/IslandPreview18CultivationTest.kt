package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandPreview18CultivationTest {
    private fun done(s:IslandSandbox.State,t:IslandSandbox.Task,index:Int?=null)=
        IslandSandbox.advance(s.copy(active=t,elapsed=t.ms-1,
            cultivation=s.cultivation.copy(activePlot=index)),1,true,true,false,1)

    @Test fun fromWildToTilledToRipeAndBackToTilled(){
        val wild=IslandSandbox.start(3).copy(site=IslandSandbox.Site.GARDEN,count=12)
        assertEquals(0,IslandSandbox.cropIndex(wild,IslandSandbox.Task.TILL_PLOT))
        val tilled=done(wild,IslandSandbox.Task.TILL_PLOT,0)
        assertEquals(IslandCultivation.Stage.TILLED,tilled.cultivation.plots[0].stage(tilled.islandMillis))
        assertNull(IslandSandbox.cropIndex(tilled,IslandSandbox.Task.TILL_PLOT))
        assertNull(IslandSandbox.cropIndex(tilled,IslandSandbox.Task.SOW_PLOT))
        val gathered=done(tilled,IslandSandbox.Task.FORAGE).copy(food=0)
        assertEquals(1,gathered.cultivation.seeds)
        val planted=done(gathered,IslandSandbox.Task.SOW_PLOT,0)
        assertEquals(0,planted.cultivation.seeds)
        assertEquals(IslandCultivation.Stage.GROWING,planted.cultivation.plots[0].stage(planted.islandMillis))
        assertEquals(planted,IslandSandbox.decode(IslandSandbox.encode(planted)))
        assertEquals(planted,IslandSandbox.explore(planted,200L,false))
        assertEquals(0,done(planted,IslandSandbox.Task.HARVEST_PLOT,0).food)
        val ready=planted.copy(islandMillis=IslandCultivation.GROW_MS)
        assertEquals(0,IslandSandbox.cropIndex(ready,IslandSandbox.Task.HARVEST_PLOT))
        val harvested=done(ready,IslandSandbox.Task.HARVEST_PLOT,0)
        assertEquals(2,harvested.food)
        assertEquals(IslandCultivation.Stage.TILLED,harvested.cultivation.plots[0].stage(harvested.islandMillis))
        assertEquals(1,IslandSandbox.cropIndex(harvested.copy(cleared=true),IslandSandbox.Task.TILL_PLOT))
    }

    @Test fun legacyWorldDoesNotAcquirePlotsWithoutWork(){
        val prev=IslandSandbox.start(12).copy(site=IslandSandbox.Site.BEACH,count=42,food=2)
        val parts=IslandSandbox.encode(prev).split('|').take(49).toMutableList()
        parts[0]="5"
        assertEquals(prev,IslandSandbox.decode(parts.joinToString("|")))
        assertEquals(2,done(prev,IslandSandbox.Task.FARM).food)
    }

    @Test fun legacyRewardsStayOwnedButNewExchangesOnlyAllowSupplies(){
        val funds=IslandGifts.State(points=4,gifts=setOf(IslandGifts.Gift.BALL))
        assertEquals(funds,IslandGifts.redeem(funds,IslandGifts.Gift.LANTERN))
        val paid=IslandGifts.redeem(funds,IslandGifts.Gift.MATERIAL_PACK)
        assertEquals(2,paid.points)
        assertTrue(IslandGifts.Gift.BALL in paid.gifts)
        assertEquals(paid,IslandGifts.redeem(paid,IslandGifts.Gift.MATERIAL_PACK))
        val start=IslandSandbox.start(2)
        val full=start.copy(stone=3)
        assertEquals(full,IslandSandbox.claimGifts(full,paid.gifts))
        val claimed=IslandSandbox.claimGifts(start,paid.gifts)
        assertEquals(2,claimed.branch)
        assertEquals(2,claimed.stone)
        assertEquals(setOf(IslandGifts.Gift.MATERIAL_PACK),claimed.claimedGifts)
        val reload=requireNotNull(IslandSandbox.decode(IslandSandbox.encode(claimed))).copy(branch=0,stone=0)
        assertEquals(reload,IslandSandbox.claimGifts(reload,paid.gifts))
    }
}
