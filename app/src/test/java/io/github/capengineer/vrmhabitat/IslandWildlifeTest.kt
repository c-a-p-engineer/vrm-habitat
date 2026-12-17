package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test
class IslandWildlifeTest {
 @Test fun wildlifeHasLocalWeatherAndTimeRulesAndDrawableModels(){
  fun sample(z:HouseZone,m:Int,w:Boolean=false)=IslandWildlife.frame(z,12f,m,7L,w)
  assertEquals(setOf("wild_trout","wild_kingfisher"),sample(HouseZone.RIVER,600).map{it.key}.toSet())
  assertEquals(setOf("wild_sardine"),sample(HouseZone.SEA,600,true).map{it.key}.toSet())
  assertTrue(sample(HouseZone.FOREST,380).any{it.key=="wild_deer"})
  assertTrue(sample(HouseZone.FOREST,1300).isEmpty())
  for(z in HouseZone.entries)for(a in sample(z,380))assertTrue(IslandWildlife.mesh(a.key)!!.triangleCount>0)
 }
 @Test fun rareBoarLeavesAndCannotStartInRiver(){
  val at=RoomPoint(.4f,7.2f)
  assertEquals(IslandBoar.Phase.RUSTLE,IslandBoar.frame(at,1f).phase)
  assertEquals(IslandBoar.Phase.RETREAT,IslandBoar.frame(at,3f).phase)
  assertEquals(IslandBoar.Phase.PEEK,IslandBoar.frame(at,5f).phase)
  assertNull(IslandBoar.frame(at,IslandBoar.DURATION).animal)
  assertTrue((18L..300L).any{IslandBoar.shouldStart(HouseZone.FOREST,it,9L,at)})
  assertTrue((18L..300L).none{IslandBoar.shouldStart(HouseZone.RIVER,it,9L,at)})
 }
}
