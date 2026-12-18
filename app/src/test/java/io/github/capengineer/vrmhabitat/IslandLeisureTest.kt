package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test
class IslandLeisureTest {
    @Test fun pursuitStaysOnDrySideAndCameraStopsShort(){
        val crab=IslandLeisure.choose(HouseZone.SEA,RoomPoint(.2f,11.8f),31,4,false,false,false)!!
        val camera=IslandLeisure.choose(HouseZone.FOREST,RoomPoint(.2f,7.7f),31,4,false,false,false)!!
        assertEquals(IslandLeisure.Kind.CRAB,crab.kind)
        assertEquals(IslandLeisure.Kind.CAMERA,camera.kind)
        val land=IslandNavigation.Terrain(IslandSandbox.start(31))
        for(i in 0..60){
            val f=IslandLeisure.frame(crab,i/10f)
            assertTrue(land.safe(IslandNavigation.world(HouseZone.SEA,f.point)))
            assertTrue(land.safe(IslandNavigation.world(HouseZone.SEA,RoomPoint(f.crab!!.x,f.crab.d))))
        }
        assertTrue(IslandLeisure.frame(camera,4f).point.d in 5.85f..6.45f)
    }
    @Test fun wetPlayRequiresCoverAndThunderNeverRunsOut(){
        val q=RoomPoint(.2f,9.5f)
        assertNull(IslandLeisure.choose(HouseZone.FOREST,q,31,4,true,false,false))
        val rain=IslandLeisure.choose(HouseZone.GARDEN,q,31,4,true,false,true)!!
        val storm=IslandLeisure.choose(HouseZone.GARDEN,q,31,4,true,true,true)!!
        assertEquals(IslandLeisure.Kind.RAIN,rain.kind)
        assertEquals(IslandLeisure.Kind.THUNDER,storm.kind)
        assertEquals(q,IslandLeisure.frame(storm,1f).point)
        assertEquals("⚡",IslandLeisure.frame(storm,0f).cue)
    }
    @Test fun shallowDippingStaysOnTheShoreAndFinishesAtTheStart(){
        val start=RoomPoint(.15f,11.82f)
        val runs=(0L..120L).mapNotNull{IslandLeisure.choose(HouseZone.SEA,start,it,12L,false,false,false)}
        val run=runs.first{it.kind==IslandLeisure.Kind.SHALLOWS}
        val frames=(0..126).map{IslandLeisure.frame(run,it/20f)}
        assertTrue(frames.any{it.dip>.8f&&it.cue=="💦"})
        assertTrue(frames.all{it.point.d<IslandNavigation.SHORE_D})
        assertEquals(start,frames.last().point)
        assertTrue((0L..60L).all{IslandLeisure.choose(HouseZone.SEA,start,it,12L,true,true,false)==null})
    }
}
