package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandRoutesTest {
    @Test fun allSixRegionsAreDistinctAndReachable() {
        val stops=IslandRoutes.markers.map{it.zone}
        assertEquals(6,stops.distinct().size)
        for(a in stops)for(b in stops){
            val road=IslandRoutes.between(a,b)
            assertEquals(a,road.first())
            assertEquals(b,road.last())
            assertTrue(road.zipWithNext().all{(x,y)->y in IslandRoutes.neighbors(x)})
        }
    }
    @Test fun patrolGivesConnectedNonrepeatingStops() {
        for(m in IslandRoutes.markers)for(lap in -20..20){
            val stops=IslandRoutes.patrol(m.zone,lap)
            assertEquals(m.zone,stops.first())
            assertEquals(3,stops.distinct().size)
            assertTrue(stops.zipWithNext().all{(x,y)->y in IslandRoutes.neighbors(x)})
        }
    }
    @Test fun roomIsNotAnIslandStop(){
        assertTrue(IslandRoutes.between(HouseZone.LIVING,HouseZone.SEA).isEmpty())
        assertEquals(HouseZone.GARDEN,IslandRoutes.patrol(HouseZone.LIVING,0).first())
    }
}
