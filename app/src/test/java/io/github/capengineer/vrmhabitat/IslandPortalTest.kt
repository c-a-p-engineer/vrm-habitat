package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandPortalTest {
    private val grove=IslandSandbox.Spot(HouseZone.HIDDEN_GROVE,IslandPortal.groveLookout)
    private val west=IslandSandbox.Spot(HouseZone.FOREST,RoomPoint(-.61f,7.6f))
    @Test fun requiresTheThirdDigAndBothGates(){
        assertTrue(IslandPortal.route(2,HouseZone.CAVE,IslandPortal.caveThreshold,grove,false).interim)
        assertNull(IslandPortal.route(2,HouseZone.CAVE,IslandPortal.caveThreshold,grove,false).transfer)
        assertEquals(HouseZone.MOUNTAIN,IslandPortal.route(3,HouseZone.SEA,RoomPoint(0f,6f),grove,false).waypoint.zone)
        assertEquals(HouseZone.CAVE,IslandPortal.route(3,HouseZone.MOUNTAIN,IslandPortal.mountainThreshold,grove,false).transfer?.zone)
        assertNull(IslandPortal.route(3,HouseZone.CAVE,IslandPortal.caveReturn,grove,false).transfer)
        val enter=IslandPortal.route(3,HouseZone.CAVE,IslandPortal.caveThreshold,grove,false)
        assertEquals(HouseZone.HIDDEN_GROVE,enter.transfer?.zone)
        assertTrue(enter.interim)
        assertNull(IslandPortal.route(3,HouseZone.HIDDEN_GROVE,IslandPortal.groveLookout,west,false).transfer)
        assertEquals(IslandPortal.caveReturn,IslandPortal.route(3,HouseZone.HIDDEN_GROVE,IslandPortal.groveThreshold,west,false).transfer?.point)
        assertTrue(IslandPortal.route(3,HouseZone.CAVE,IslandPortal.caveReturn,west,true).interim)
        assertEquals(HouseZone.MOUNTAIN,IslandPortal.route(3,HouseZone.CAVE,IslandPortal.front,west,true).transfer?.zone)
        assertFalse(IslandSurface.isSurface(HouseZone.HIDDEN_GROVE))
    }
    @Test fun discoveryPersistsWithoutRefillingFoodOnLaterVisits(){
        fun finish(s:IslandSandbox.State,task:IslandSandbox.Task)=IslandSandbox.advance(s.copy(active=task,elapsed=task.ms-1),1,true,true,false,1)
        val s=IslandSandbox.start(17L).copy(axe=true,caveStage=2,bridgeStage=2,count=125)
        assertEquals(2,IslandSandbox.decode(IslandSandbox.encode(s).split('|').take(53).joinToString("|").replaceBefore("|","6"))?.caveStage)
        val dug=finish(s,IslandSandbox.Task.CAVE_DIG)
        assertEquals(3,dug.caveStage)
        val far=finish(dug,IslandSandbox.Task.EXPLORE_FARBANK)
        val hidden=finish(far,IslandSandbox.Task.EXPLORE_GROVE)
        assertTrue(hidden.farBankVisited&&hidden.hiddenGroveVisited)
        assertEquals(2,hidden.food)
        assertEquals(2,finish(hidden,IslandSandbox.Task.EXPLORE_GROVE).food)
        assertEquals(hidden,IslandSandbox.decode(IslandSandbox.encode(hidden)))
        assertEquals(HouseZone.HIDDEN_GROVE,hidden.journal.last().zone)
    }
    @Test fun routineCaveEntryIsNeverTransferredFromAnUnrelatedZone(){
        val work=IslandSandbox.Spot(HouseZone.CAVE,IslandPortal.excavation.first())
        assertNull(IslandPortal.route(3,HouseZone.SEA,RoomPoint(0f,7f),work,false).transfer)
        assertEquals(HouseZone.MOUNTAIN,IslandPortal.route(3,HouseZone.SEA,RoomPoint(0f,7f),work,false).waypoint.zone)
        assertNull(IslandPortal.route(3,HouseZone.MOUNTAIN,RoomPoint(0f,7f),work,false).transfer)
        assertEquals(IslandPortal.front,IslandPortal.route(3,HouseZone.MOUNTAIN,IslandPortal.mountainThreshold,work,false).transfer?.point)
    }
}
