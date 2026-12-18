package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test

class IslandShelterTest {
    private val start=IslandSandbox.start(17L)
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
