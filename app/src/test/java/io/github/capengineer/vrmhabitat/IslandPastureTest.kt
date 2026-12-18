package io.github.capengineer.vrmhabitat

import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class IslandPastureTest {
    @Test fun oldEscapeSaveSurvivesAndCareBuildsAFixedSizeHerd() {
        val migrating=IslandCow.decode("1:WILD_WAIT:0:2:N")
        assertEquals(IslandCow.Phase.WILD_WAIT,migrating.phase)
        assertEquals(2,migrating.completed)
        assertEquals(0,migrating.feedVisits)
        var cow=migrating
        repeat(7){cow=IslandCow.journeyFeed(cow)}
        assertEquals(4,cow.feedVisits)
        assertEquals(migrating.phase,cow.phase)
        assertEquals(cow,IslandCow.decode(IslandCow.encode(cow)))
        assertEquals(IslandCow.State(),IslandCow.decode("2:GRAZE:0:0:N:5"))
        assertEquals(3,IslandCow.herdSize(cow.feedVisits))
        assertEquals(4,IslandCow.henCount(cow.feedVisits))
        assertEquals(2,IslandCow.henCount(1))
    }
    @Test fun cattleAndHensStayInTheirOwnPaddocksWithoutOverlaps() {
        val main=IslandCow.frame(IslandCow.State()).position
        for(t in 0..1000){
            val animals=IslandCow.animals(4,t*.121f)
            assertEquals(6,animals.size)
            for((i,a) in animals.withIndex()){
                val p=a.position
                assertTrue(p.x in IslandCow.LEFT+.16f..IslandCow.RIGHT-.16f)
                assertTrue(if(a.species=="hen")
                    p.d in IslandCow.PARTITION+.14f..IslandCow.BACK-.14f
                    else p.d in IslandCow.FRONT+.28f..IslandCow.PARTITION-.28f)
                assertTrue(hypot(main.x-p.x,main.d-p.d)>.57f)
                for(b in animals.take(i))assertTrue(hypot(p.x-b.position.x,p.d-b.position.d)>.39f)
            }
        }
        assertNotNull(IslandProps.mesh("hen"))
    }
    @Test fun approachDoesNotCutThroughPondFieldsOrClosedFence() {
        val zone=HouseZone.GARDEN
        val state=IslandSandbox.start(55).copy(site=IslandSandbox.Site.GARDEN,houseStage=3,
            cultivation=IslandCultivation.State(List(3){IslandCultivation.Plot(true)}))
        val nav=IslandNavigation.Terrain(state,IslandCow.Fence.SOUND)
        fun world(p:RoomPoint)=IslandNavigation.world(zone,p)
        val to=world(IslandCow.workerSpot)
        val from=world(RoomPoint(-.72f,6.30f))
        assertTrue(nav.safe(to))
        val path=nav.route(from,to)
        assertTrue("expected reachable gate with existing house and fully planted beds",path.size>=2)
        assertEquals(to,path.last())
        assertTrue(path.zipWithNext().all{(a,b)->nav.clear(a,b)})
        assertFalse(nav.safe(world(RoomPoint(IslandCow.GATE,IslandCow.FRONT))))
        assertFalse(nav.safe(world(RoomPoint(IslandCow.GATE,IslandCow.PARTITION))))
        assertFalse(nav.safe(world(RoomPoint(IslandNavigation.POND_X,IslandNavigation.POND_D))))
        val open=IslandNavigation.Terrain(state,IslandCow.Fence.HOLE)
        assertTrue(open.safe(world(RoomPoint(IslandCow.GATE,IslandCow.FRONT))))
    }
}
