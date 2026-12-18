package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandAccessTest {
    private val start=IslandSandbox.start(17L)
    private fun finish(s:IslandSandbox.State,task:IslandSandbox.Task,wet:Boolean=false)=
        IslandSandbox.advance(s.copy(active=task,elapsed=task.ms-1L),1L,true,true,false,1,wet=wet)

    @Test fun staleCrossingsDoNotUnlockTheFarBankOrCreateAJournalEntry() {
        val task=IslandSandbox.Task.EXPLORE_FARBANK
        for (s in listOf(start,start.copy(bridgeStage=1),
            start.copy(bridgeStage=2,wear=start.wear.copy(bridge=IslandDurability.BRIDGE_WEAR_MAX)))) {
            assertEquals(s,finish(s,task))
            assertEquals(s,finish(s,IslandSandbox.Task.CROSS))
        }
        val open=start.copy(bridgeStage=2)
        assertEquals(task,IslandSandbox.plan(open,1).active)
        assertTrue(finish(open,task).farBankVisited)
    }

    @Test fun seaCaveRequiresBothBoatAndDockAndDoesNotInventFish() {
        val task=IslandSandbox.Task.EXPLORE_SEA_CAVE
        for(s in listOf(start,start.copy(boat=true),start.copy(dock=true))){
            assertEquals(s,finish(s,task))
            assertEquals(s,finish(s,IslandSandbox.Task.BOAT_FISH))
        }
        val ready=start.copy(boat=true,dock=true)
        assertEquals(task,IslandSandbox.plan(ready,1).active)
        assertNotEquals(task,IslandSandbox.plan(ready,1,wet=true).active)
        assertEquals(ready.copy(active=task,elapsed=task.ms-1L),finish(ready,task,wet=true))
        val visited=finish(ready,task)
        assertEquals(task,visited.journal.single().task)
        assertEquals(HouseZone.SEA,visited.journal.single().zone)
        assertEquals(ready.rawFish,visited.rawFish)
        assertEquals(visited,IslandSandbox.decode(IslandSandbox.encode(visited)))
    }

    @Test fun coastNeedsABoatToReachTheCaveAndHasAValidReturn() {
        val terrain=IslandNavigation.Terrain(start.copy(dock=true,boat=true))
        val pier=IslandNavigation.world(HouseZone.SEA,RoomPoint(-.40f,12.18f))
        val cave=IslandNavigation.world(HouseZone.SEA,CrescentCoast.seaCaveLanding)
        assertTrue(terrain.safe(pier))
        assertFalse(terrain.safe(cave))
        assertTrue(terrain.safe(cave,boat=true))
        for((from,to) in listOf(pier to cave,cave to pier)){
            val route=terrain.route(from,to,boat=true)
            assertTrue(route.size>=2)
            assertEquals(from,route.first())
            assertEquals(to,route.last())
            assertTrue(route.zipWithNext().all{(a,b)->terrain.clear(a,b,boat=true)})
        }
    }

    @Test fun beachHighCampHasExactlyOneRenderedTerrainPeak() {
        val p=CrescentCoast.highCamp
        val mesh=BlockIslandMeshes.surface(false,null,null)
        val height=IslandTerrain.worldHeight(p.x,p.d)
        val vertices=mesh.xyz.indices.step(3).count { i ->
            kotlin.math.abs(mesh.xyz[i]-p.x)<.0001f&&
                kotlin.math.abs(mesh.xyz[i+1]-height)<.0001f&&
                kotlin.math.abs(mesh.xyz[i+2]+p.d)<.0001f
        }
        assertEquals("four triangles meet at the one coastal hill peak",4,vertices)
    }

    @Test fun stormRelocatesTheBeachSleeperNotTheirBedOrHome() {
        val beach=start.copy(site=IslandSandbox.Site.BEACH,shelter=true,leanTo=true,
            dryLeaves=1,houseStage=2)
        val temporary=IslandShelter.temporary(beach)
        assertNotNull(temporary)
        assertEquals(IslandShelter.Cover.TEMPORARY,
            IslandShelter.choose(IslandWeather.Kind.RAIN,HouseZone.SEA,beach)?.cover)
        val refuge=requireNotNull(IslandShelter.choose(IslandWeather.Kind.STORM,HouseZone.SEA,beach))
        assertEquals(IslandShelter.Cover.HIGH_GROUND,refuge.cover)
        assertEquals(HouseZone.SEA,refuge.zone)
        assertEquals(CrescentCoast.highCamp,refuge.point)
        assertEquals(.56f,IslandTerrain.worldHeight(refuge.point.x,refuge.point.d),.001f)
        assertTrue(IslandNavigation.Terrain(beach).safe(IslandNavigation.world(refuge.zone,refuge.point)))
        assertEquals(temporary,IslandShelter.temporary(beach))
        val home=beach.copy(houseStage=3)
        assertEquals(IslandShelter.Cover.ROOF,IslandShelter.choose(IslandWeather.Kind.STORM,HouseZone.SEA,home)?.cover)
    }
}
