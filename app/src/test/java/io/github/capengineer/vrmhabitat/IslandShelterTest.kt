package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test

class IslandShelterTest {
    private val start=IslandSandbox.start(17L)
    @Test fun neverLeavesShelterDuringRainAndReleasesOnClear(){
        val visit=IslandShelter.RainSession()
        val rain=IslandWeather.Kind.RAIN
        val original=visit.update(rain,true,HouseZone.SEA,start)
        assertNotNull(original)
        repeat(60 * 30){
            assertEquals(original,visit.update(rain,true,HouseZone.FOREST,start))
        }
        assertNull(visit.update(IslandWeather.Kind.CLEAR,true,HouseZone.FOREST,start))
        assertEquals(IslandShelter.Cover.CANOPY,visit.update(rain,true,HouseZone.FOREST,start)?.cover)
        assertEquals(IslandShelter.Cover.HIGH_GROUND,visit.update(IslandWeather.Kind.STORM,true,HouseZone.SEA,start)?.cover)
        assertNull(visit.update(rain,false,HouseZone.SEA,start))
    }
    @Test fun forestCanopyOnlyInOrdinaryRain(){
        assertNull(IslandShelter.choose(IslandWeather.Kind.CLEAR,HouseZone.FOREST,start))
        assertEquals(IslandShelter.Cover.CANOPY,IslandShelter.choose(IslandWeather.Kind.RAIN,HouseZone.FOREST,start)?.cover)
        assertEquals(IslandShelter.Cover.ROCK,IslandShelter.choose(IslandWeather.Kind.RAIN,HouseZone.SEA,start)?.cover)
        assertEquals(IslandShelter.Cover.ROCK,IslandShelter.choose(IslandWeather.Kind.STORM,HouseZone.FOREST,start)?.cover)
    }
    @Test fun properRoofIsSafeInStormButAnUnfinishedCabinIsNot(){
        val hut=start.copy(site=IslandSandbox.Site.BEACH,houseStage=3)
        assertEquals(RoomPoint(IslandSandbox.siteX(hut),IslandCabin.REST_D),IslandShelter.choose(IslandWeather.Kind.STORM,HouseZone.FOREST,hut)?.point)
        for(refuge in listOf(
            IslandShelter.choose(IslandWeather.Kind.STORM,HouseZone.FOREST,hut,false),
            IslandShelter.choose(IslandWeather.Kind.STORM,HouseZone.FOREST,hut.copy(houseStage=2)))){
            assertEquals(IslandShelter.Cover.HIGH_GROUND,refuge?.cover)
            assertEquals(CrescentCoast.highCamp,refuge?.point)
        }
    }
}
