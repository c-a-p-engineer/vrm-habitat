package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandDevelopmentSandboxTest {
    private fun done(s:IslandSandbox.State,t:IslandSandbox.Task)=
        IslandSandbox.advance(s.copy(active=t,elapsed=t.ms-1),20,true,true,false,20750)

    @Test fun resourcesExhaustHaveAlternativeAndRegrowWithWorkOnly(){
        val init=IslandSandbox.start(21).copy(axe=true,forestStock=1,stoneStock=1)
        val empty=done(done(init,IslandSandbox.Task.CHOP),IslandSandbox.Task.STONE)
        assertEquals(0,empty.forestStock)
        assertEquals(0,empty.stoneStock)
        assertEquals(empty.logs,done(empty,IslandSandbox.Task.CHOP).logs)
        val found=done(done(empty,IslandSandbox.Task.DRIFTWOOD),IslandSandbox.Task.PEBBLES)
        assertEquals(0,found.logs)
        assertEquals(2,found.cutLogs)
        val rescued=done(done(found,IslandSandbox.Task.HAUL_LOGS),IslandSandbox.Task.HAUL_LOGS)
        assertEquals(2,rescued.logs)
        assertEquals(2,rescued.stone)
        val waiting=done(rescued,IslandSandbox.Task.PLANT)
        assertEquals(1,waiting.replanted)
        assertEquals(0,waiting.forestStock)
        val absent=IslandSandbox.advance(waiting,10000,false,true,false,20755)
        assertEquals(waiting,absent)
        var mature=waiting
        repeat(12){mature=done(mature,IslandSandbox.Task.WANDER)}
        assertEquals(2,mature.forestStock)
    }

    @Test fun wetFirePausesAndFishRequiresCooking(){
        val s=IslandSandbox.start(11).copy(site=IslandSandbox.Site.BEACH,branch=2,fiber=1,stone=1,sharpStone=1,dryLeaves=1)
        val cut=done(s,IslandSandbox.Task.MAKE_AXE)
        assertTrue(cut.axe)
        val fish=done(cut,IslandSandbox.Task.FISH)
        assertEquals(1,fish.rawFish)
        assertEquals(0,fish.food)
        val shelter=done(fish.copy(branch=2),IslandSandbox.Task.LEAF_SHELTER)
        val fire=shelter.copy(fireRing=true,active=IslandSandbox.Task.FIRST_FIRE,elapsed=4299)
        assertEquals(fire,IslandSandbox.advance(fire,200,true,true,true,20750))
        val wetFail=IslandSandbox.advance(fire,200,true,true,false,20750,wet=true)
        assertTrue(wetFail.fireFailed)
        assertFalse(wetFail.hearth)
        assertEquals(shelter.branch,wetFail.branch)
        val dry=IslandSandbox.advance(wetFail.copy(active=IslandSandbox.Task.FIRST_FIRE,elapsed=4299),200,true,true,false,20750,wet=true)
        assertTrue(dry.dryTinder)
        val cooked=done(dry,IslandSandbox.Task.COOK_FISH)
        assertEquals(1,cooked.food)
        assertEquals(0,cooked.rawFish)
        assertTrue(cooked.hearth)
        assertEquals(cooked,IslandSandbox.decode(IslandSandbox.encode(cooked)))
    }

    @Test fun roofIsNotAvailableAtLeafShelterOrBeforeVisibleTime(){
        val s=IslandSandbox.start(12).copy(site=IslandSandbox.Site.BEACH,shelter=true,logs=4,planks=4,stone=3)
        assertEquals(0,done(s,IslandSandbox.Task.FOUNDATION).houseStage)
        assertEquals(s,IslandSandbox.explore(s,200,false))
        assertEquals(200L,IslandSandbox.explore(s,200,true).islandMillis)
        val walls=s.copy(leanTo=true,framed=true,houseStage=2,islandMillis=IslandSandbox.ROOF_MIN_MS-1)
        assertEquals(2,done(walls,IslandSandbox.Task.ROOF).houseStage)
        val ready=done(IslandSandbox.explore(walls,1,true),IslandSandbox.Task.ROOF)
        assertEquals(3,ready.houseStage)
        assertEquals(2,ready.planks)
    }

    @Test fun haulingChangesDestinationBeforeMaterialsReachStockpile(){
        val s=IslandSandbox.start(44).copy(site=IslandSandbox.Site.BEACH,cutLogs=1,active=IslandSandbox.Task.HAUL_LOGS)
        assertEquals(HouseZone.FOREST,IslandSandbox.target(s).zone)
        assertEquals(IslandSandbox.stockpile(s),IslandSandbox.target(s.copy(elapsed=1800)))
        assertEquals(0,IslandSandbox.advance(s.copy(elapsed=3399),100,true,false,false,20750).logs)
        assertEquals(1,done(s,IslandSandbox.Task.HAUL_LOGS).logs)
    }

    @Test fun v1SaveLoadsAndExpandedStateRoundTrips(){
        val legacy=IslandSandbox.decode("1|42|BEACH|2|1|0|0|false|0|0|false|MAKE_AXE|5|0|")!!
        assertEquals(IslandSandbox.Task.MAKE_AXE,legacy.active)
        assertTrue(done(legacy,IslandSandbox.Task.MAKE_AXE).axe)
        val current=legacy.copy(caveStage=2,cleared=true,boat=true,dock=true,upgraded=true)
        assertEquals(current,IslandSandbox.decode(IslandSandbox.encode(current)))
    }
}
