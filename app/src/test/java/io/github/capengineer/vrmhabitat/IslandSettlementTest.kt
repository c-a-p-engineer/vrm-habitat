package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandSettlementTest {
 @Test fun followsSeasideForestRiverAndStakesAndStartsBare() {
    var s=IslandSettlement.initial(false)
    val seen=linkedSetOf<HouseZone>()
    repeat(120){
        if(s.surveying) seen+=IslandSettlement.target(s,false).zone
        assertEquals(s,IslandSettlement.decode(IslandSettlement.encode(s),true))
        s=IslandSettlement.advance(s,100,true,true,false)
    }
    assertEquals(listOf(HouseZone.SEA,HouseZone.FOREST,HouseZone.RIVER,HouseZone.GARDEN),seen.toList())
    assertEquals(IslandSettlement.Phase.READY,s.phase)
 }
 @Test fun rainCannotSpendMaterialsOrAdvanceSurveyAndLegacyStaysLegacy(){
    val first=IslandSettlement.initial(false)
    assertEquals(first,IslandSettlement.advance(first,999,false,true,false))
    assertEquals(first,IslandSettlement.advance(first,999,true,false,false))
    assertEquals(first,IslandSettlement.advance(first,999,true,true,true))
    assertEquals(HouseZone.CAVE,IslandSettlement.target(first,true).zone)
    val legacy=IslandSettlement.initial(true)
    assertEquals(legacy,IslandSettlement.advance(legacy,999,true,true,false))
 }
 @Test fun newCampCanBuildHouseFirstButLegacyStillStartsWithToy(){
    var s=CraftWorld.start(CraftWorld.Mode.EMPTY).copy(project=CraftWorld.Project.FLOOR,act=CraftWorld.Act.CRAFT,wood=true,stone=true)
    repeat(48){s=CraftWorld.advance(s,200L)}
    assertEquals(1,s.stage)
    assertFalse(s.top)
    assertEquals(CraftWorld.Project.TOP,CraftWorld.start(CraftWorld.Mode.EMPTY).project)
 }
}
