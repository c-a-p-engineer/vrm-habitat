package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandDurabilityTest {
    private fun complete(s:IslandSandbox.State, task:IslandSandbox.Task):IslandSandbox.State =
        IslandSandbox.advance(s.copy(active=task,elapsed=task.ms-100),100,true,true,false,1)

    @Test fun wetWearIsGradualAndOnlyForBuiltStructures() {
        val fresh=IslandDurability.Wear()
        assertEquals(fresh,fresh.weather(5_000,true,false,false))
        assertEquals(600,fresh.weather(500,true,true,true).roof)
        assertFalse(fresh.weather(20,true,true,true).roofLeaking)
    }

    @Test fun stormCannotCloseBridgeUnderAnActiveCrossing() {
        val limit=IslandDurability.BRIDGE_WEAR_MAX
        val wear=IslandDurability.Wear(bridge=limit-10)
        val occupied=wear.weather(200,true,false,true,bridgeOccupied=true)
        assertEquals(limit-1,occupied.bridge)
        assertFalse(occupied.bridgeClosed)
        val closed=occupied.weather(200,true,false,true,bridgeOccupied=false)
        assertTrue(closed.bridgeClosed)
        assertEquals(closed,closed.weather(200,true,false,true,bridgeOccupied=true))
    }

    @Test fun wornBridgeDetoursAndCanBeRepaired() {
        val old=IslandSandbox.State(seed=42,bridgeStage=2,logs=1,wear=
            IslandDurability.Wear(bridge=IslandDurability.BRIDGE_WEAR_MAX))
        assertTrue(old.bridgeBuilt)
        assertFalse(old.bridgeReady)
        assertEquals(HouseZone.MOUNTAIN,IslandSandbox.target(old.copy(active=IslandSandbox.Task.DETOUR)).zone)
        val fixed=complete(old,IslandSandbox.Task.REPAIR_BRIDGE)
        assertTrue(fixed.bridgeReady)
        assertEquals(0,fixed.logs)
        assertEquals(IslandSandbox.Task.REPAIR_BRIDGE,fixed.journal.last().task)
        assertTrue(complete(fixed,IslandSandbox.Task.CROSS).wear.bridge>0)
    }

    @Test fun successfulChopConsumesOneHitAndStoneCanMend() {
        val s=IslandSandbox.State(seed=19,axe=true,stone=1,wear=
            IslandDurability.Wear(axe=IslandDurability.AXE_HITS_MAX-1))
        assertEquals(s.wear,complete(s.copy(forestStock=0),IslandSandbox.Task.CHOP).wear)
        val worn=complete(s,IslandSandbox.Task.CHOP)
        assertFalse(worn.axeUsable)
        assertEquals(1,worn.cutLogs)
        assertEquals(1,complete(worn,IslandSandbox.Task.CHOP).cutLogs)
        val fixed=complete(worn,IslandSandbox.Task.MEND_AXE)
        assertTrue(fixed.axeUsable)
        assertEquals(0,fixed.stone)
    }

    @Test fun wearRoundTripsAndV3DefaultsToFresh() {
        val s=IslandSandbox.State(seed=24,branch=1,site=IslandSandbox.Site.BEACH,
            houseStage=3,wear=IslandDurability.Wear(roof=IslandDurability.ROOF_WEAR_MAX,bridge=27,axe=2))
        assertEquals(s,IslandSandbox.decode(IslandSandbox.encode(s)))
        val legacy=IslandSandbox.encode(s).split('|').take(41).joinToString("|").replaceBefore("|","3")
        assertEquals(IslandDurability.Wear(),IslandSandbox.decode(legacy)?.wear)
        assertFalse(complete(s,IslandSandbox.Task.REPAIR_HUT).roofLeaks)
    }
    @Test fun v4SaveKeepsDwellingAndProvisions(){
        val s=IslandSandbox.decode("4|42|BEACH|2|1|3|1|true|3|2|false|WANDER|13|120|20750,ROOF,SEA,600|1|true|false|4|4|0|false|0|true|false|0|true|true|1|true|false|true|true|0|1|0|0|1|0|864000|0|true|1|false|1|2")!!
        assertEquals(3,s.houseStage)
        assertTrue(s.bridgeReady)
        assertEquals(2,s.hay)
        assertEquals(600,s.journal.single().minute)
        assertEquals(13L,s.elapsed)
        assertEquals(IslandDurability.Wear(),s.wear)
        assertEquals(s,IslandSandbox.decode(IslandSandbox.encode(s)))
    }
}
