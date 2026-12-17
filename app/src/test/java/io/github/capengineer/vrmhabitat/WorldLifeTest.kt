package io.github.capengineer.vrmhabitat

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class WorldLifeTest {
    @Test fun clockUsesLocalTimeOrAcceleratedHoursAndRollsOver() {
        val japan=ZoneId.of("Asia/Tokyo")
        assertEquals(540,HabitatClock(0L,1,japan).at(0L).minute)
        val c=HabitatClock(0L,24,japan)
        assertEquals(420,c.at(0L).minute);assertEquals(444,c.at(60000L).minute)
        assertEquals(420,c.at(3600000L).minute)
        assertEquals(c.at(0L).day+1,c.at(3600000L).day)
        assertEquals(0,HabitatClock(0L,60,japan).at(17*60000L).minute)
        assertEquals(480,HabitatClock(0L,6,japan).at(600000L).minute)
        assertEquals(420,c.at(-1L).minute)
    }
    @Test fun switchingSpeedPreservesTheScenePhase() {
        val previous=HabitatClock(79L,24)
        val now=62941L
        val q=previous.at(now).minute
        assertEquals(q,HabitatClock(now,60,origin=q).at(now).minute)
    }
    @Test fun cppGeometryFitsBothShoresAndTheDryRunway() {
        val mesh=CppLife.bridge()
        assertTrue(mesh.triangleCount>300)
        assertTrue(mesh.xyz.filterIndexed{i,_->i%3==0}.max()>2.27f)
        assertTrue(mesh.xyz.filterIndexed{i,_->i%3==0}.min()<0f)
        assertTrue(FieldLife.bridgeHeight(FieldLife.riverX(.91f),7.9f) in .08f.. .12f)
        assertEquals(.273f,FieldLife.bridgeHeight(FieldLife.riverX(2.7f),7.9f),.0001f)
        assertEquals(0f,FieldLife.bridgeHeight(FieldLife.riverX(.91f),8.7f),.0001f)
        for (g in listOf(CppLife.bird(),CppLife.butterfly(),CppLife.fish(),CppLife.firefly())){
            assertTrue(g.triangleCount>20);assertTrue(g.xyz.all{it.isFinite()});assertTrue(g.normals!!.all{it.isFinite()})
        }
    }
    @Test fun wildlifeIsTimeAndPlaceSpecificAndFishJumpsAtTheCue() {
        assertEquals(FieldLife.Species.BUTTERFLY,FieldLife.at(HouseZone.GARDEN,2f,false,true).single().species)
        assertTrue(FieldLife.at(HouseZone.GARDEN,2f,false,false).isEmpty())
        assertEquals(FieldLife.Species.BIRD,FieldLife.at(HouseZone.FOREST,2f,false,true).single().species)
        assertEquals(3,FieldLife.at(HouseZone.RIVER,2f,true,true).count{it.species==FieldLife.Species.FIREFLY})
        assertTrue(FieldLife.at(HouseZone.BEDROOM,2f,false,true).isEmpty())
        assertTrue(FieldLife.fishMoment(10.5f))
        assertTrue(FieldLife.at(HouseZone.RIVER,10.5f,false,true).single().y>.25f)
    }
}
