package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandNavigationTest {
    private val blank=IslandSandbox.start(123L)
    @Test fun riverDryWithoutBridgeUsesFordOrBankEnd() {
        val t=IslandNavigation.Terrain(blank)
        fun at(x:Float,d:Float)=IslandNavigation.world(HouseZone.RIVER,RoomPoint(x,d))
        assertFalse(t.safe(at(1.05f,7.90f)))
        assertTrue(t.safe(at(1.05f,6f)))
        val path=t.route(at(.10f,8f),at(2.3f,8f))
        assertTrue(path.size>=3)
        assertTrue(path.zipWithNext().all{(a,b)->t.clear(a,b)})
        val hasCrossing=path.zipWithNext().any{(a,b)->
            (a.x-at(1.03f,0f).x)*(b.x-at(1.03f,0f).x)<=0f&&
                (a.d-at(0f,6f).d)*(b.d-at(0f,6f).d)<=.015f
        }
        assertTrue("missing dry ford passage: $path",hasCrossing)
    }
    @Test fun bridgeEnablesStraightWalkAndSeaOnlyAllowsSkiffLane() {
        val t=IslandNavigation.Terrain(blank.copy(bridgeStage=2))
        fun r(x:Float)=IslandNavigation.world(HouseZone.RIVER,RoomPoint(x,7.90f))
        assertTrue(t.clear(r(-.15f),r(2.29f)))
        val sea=IslandNavigation.world(HouseZone.SEA,RoomPoint(-.40f,13.40f))
        assertFalse(t.safe(sea))
        assertTrue(t.safe(sea,boat=true))
        assertFalse(t.safe(IslandNavigation.world(HouseZone.SEA,RoomPoint(1.2f,13.4f)),boat=true))
    }
    @Test fun trunksBlockButOverhangingCanopyDoesNot() {
        val t=IslandNavigation.Terrain(blank)
        fun f(x:Float)=IslandNavigation.world(HouseZone.FOREST,RoomPoint(x,4.83f))
        assertFalse(t.safe(f(2.23f)))
        assertTrue(t.safe(f(2.57f)))
        assertFalse(t.clear(f(1.6f),f(2.8f)))
        val path=t.route(f(1.6f),f(2.8f))
        assertTrue(path.size>=3)
        assertTrue(path.zipWithNext().all{(a,b)->t.clear(a,b)})
    }
    @Test fun builtHutUsesDoorAndSampledDestinationsStayWalkable() {
        val built=blank.copy(site=IslandSandbox.Site.GARDEN,houseStage=3)
        val t=IslandNavigation.Terrain(built,IslandCow.Fence.SOUND)
        val x=IslandSandbox.siteX(built)
        fun g(x:Float,d:Float)=IslandNavigation.world(HouseZone.GARDEN,RoomPoint(x,d))
        val door=t.route(g(x,7.7f),g(x,IslandCabin.REST_D))
        assertTrue(door.size>=2)
        assertTrue(door.zipWithNext().all{(a,b)->t.clear(a,b)})
        assertFalse(t.safe(g(x+IslandCabin.WALL_X,10f)))
        assertFalse(t.safe(g(IslandCow.RIGHT,8.45f)))
        val from=g(-1.1f,6.5f)
        val goals=(1L..128).map{t.randomNearby(from,it*73856093L)}
        assertTrue(goals.toSet().size>20)
        assertTrue(goals.all{t.safe(it)&&t.clear(from,it)})
    }
    @Test fun continuousJourneyStaysOnWalkableSurface() {
        val t=IslandNavigation.Terrain(blank)
        val actor=RoomPoint(0f,6.2f)
        val journey=IslandJourney()
        journey.snap(HouseZone.FOREST,actor)
        for(i in 0..900){
            val frame=journey.advance(t,HouseZone.FOREST,HouseZone.RIVER,actor,.04f)
            assertFalse("journey blocked at step $i",frame.blocked)
            assertTrue(t.safe(RoomPoint(frame.center.x+frame.actor.x,frame.center.d+frame.actor.d)))
            if(!frame.moving){
                assertEquals(IslandSurface.origin(HouseZone.RIVER),frame.center)
                return
            }
        }
        fail("journey never arrived")
    }

}
