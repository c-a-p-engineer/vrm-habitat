package io.github.capengineer.vrmhabitat

import org.junit.Test
import org.junit.Assert.*

class IslandFoundingAndForageTest {
 @Test fun eachIslandKeepsItsPlotAndCrossingOpensOnlyAfterBridge() {
    val starts=(1L..200).map{IslandFounding.start(it,false)}
    assertEquals(setOf(HouseZone.GARDEN,HouseZone.SEA),starts.map(IslandFounding::plotZone).toSet())
    assertEquals(3,starts.map(IslandFounding::beach).toSet().size)
    for(home in listOf(false,true)){
        var s=IslandFounding.start(21L,home)
        val seq=linkedSetOf<IslandFounding.Phase>()
        repeat(170){
            seq+=s.phase
            assertEquals(s,IslandFounding.decode(IslandFounding.encode(s)))
            assertEquals(s,IslandFounding.advance(s,200,false,true,false))
            assertEquals(s,IslandFounding.advance(s,200,true,true,true))
            assertEquals(s.phase in setOf(IslandFounding.Phase.CROSS,IslandFounding.Phase.FREE),s.bridgeReady)
            s=IslandFounding.advance(s,200,true,true,false,houseBuilt=true)
        }
        assertEquals(!home,IslandFounding.Phase.BEACH in seq)
        assertTrue(IslandFounding.Phase.MAKE_AXE in seq)
        assertEquals(IslandFounding.Phase.FREE,s.phase)
    }
 }
 @Test fun eachFoodHasGatherPrepareEatAndNoHiddenConsumption(){
    for(food in IslandForage.Food.entries){
        var s=IslandForage.State(food)
        val seen=linkedSetOf<IslandForage.Stage>()
        repeat(130){
            seen+=s.phase
            assertEquals(s,IslandForage.advance(s,150,false,true))
            assertEquals(s,IslandForage.advance(s,150,true,false))
            s=IslandForage.advance(s,150,true,true)
        }
        assertEquals(IslandForage.Stage.entries.toSet(),seen)
    }
 }
}
