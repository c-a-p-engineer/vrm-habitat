package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test
class IslandIntegrationTest {
    @Test fun islandTourFollowsTheMap() {
        val t=IslandPlanner.route(false)
        for((a,b) in t.zipWithNext())if(a!=b)assertTrue(IslandRoutes.neighbors(a).contains(b))
        assertTrue(t.containsAll(IslandRoutes.markers.map{it.zone}))
        assertEquals(t,IslandPlanner.route(true))
    }
    @Test fun farmingFindsACookingSpotWithOrWithoutAHouse() {
        for(phase in listOf(IslandLife.Phase.COOK,IslandLife.Phase.EAT)){
            assertEquals(HouseZone.KITCHEN,IslandPlanner.farmZone(phase,false))
            assertEquals(HouseZone.GARDEN,IslandPlanner.farmZone(phase,true))
        }
        assertEquals(HouseZone.RIVER,IslandPlanner.farmZone(IslandLife.Phase.SEED,true))
        assertEquals(HouseZone.CAVE,FieldTravel.selection("cave"))
        assertFalse(FieldTravel.isOutdoor(HouseZone.CAVE))
    }
}
