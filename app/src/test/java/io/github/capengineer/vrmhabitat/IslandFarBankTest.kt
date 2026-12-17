package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandFarBankTest {
    private val bank = IslandFarBank
    private val home = world(RoomPoint(-.30f,7.40f))
    private fun world(p:RoomPoint)= IslandNavigation.world(HouseZone.RIVER,p)
    @Test fun bothStopsNeedRealWaterCrossingsEvenOnReturn() {
        val s=IslandSandbox.start(17L).copy(bridgeStage=2,active=IslandSandbox.Task.EXPLORE_FARBANK)
        val open=IslandNavigation.Terrain(s)
        val damaged=IslandNavigation.Terrain(s.copy(wear=s.wear.copy(bridge=IslandDurability.BRIDGE_WEAR_MAX)))
        assertFalse(bank.contains(IslandNavigation.FAR_BANK_LOOKOUT))
        assertTrue(open.clear(world(IslandNavigation.FAR_BANK_LOOKOUT),world(bank.GATE)))
        assertTrue(open.clear(world(bank.GATE),world(bank.MEADOW)))
        assertTrue(open.clear(world(bank.MEADOW),world(bank.GROVE)))
        assertFalse(open.safe(world(bank.TREE)))
        for((index,point) in listOf(bank.MEADOW,bank.GROVE).withIndex()){
            val stop=IslandSandbox.target(s.copy(farBankVisited=index>0,count=39L))
            assertEquals(HouseZone.RIVER,stop.zone)
            assertEquals(point,stop.point)
            assertTrue(bank.contains(point))
            for(t in listOf(open,damaged)){
                val d=if(t===open)IslandNavigation.BRIDGE_D else IslandNavigation.FORD_D
                val crossing=world(RoomPoint(1.20f,d))
                for((a,b) in listOf(home to world(point),world(point) to home)){
                    val route=t.route(a,b)
                    assertTrue(route.size>=3)
                    assertEquals(a,route.first())
                    assertEquals(b,route.last())
                    assertTrue(route.zipWithNext().all{(p,q)->t.clear(p,q)})
                    assertTrue(route.zipWithNext().any{(p,q)->
                        p.d==crossing.d&&q.d==crossing.d&&crossing.x in minOf(p.x,q.x)..maxOf(p.x,q.x)
                    })
                }
            }
        }
    }
    @Test fun sharedSurfaceHasBlossomsAndSolidRockBoundaries() {
        val t=IslandNavigation.Terrain(IslandSandbox.start(17L))
        for(b in bank.blocks.filter{it.solid})assertFalse(t.safe(world(RoomPoint(b.x,b.d))))
        val g=BlockIslandMeshes.surface(false,null,null)
        val trunk=world(bank.TREE)
        val glow=requireNotNull(g.emissive)
        val blossom=g.colors.indices.filter{glow[it]==0x582a0b}
        assertTrue(blossom.size in 12..200)
        for(i in blossom){
            assertEquals(trunk.x,g.xyz[i*9],1.2f)
            assertEquals(-trunk.d,g.xyz[i*9+2],1f)
            assertTrue(g.xyz[i*9+1] in 1.9f..2.4f)
        }
    }
    @Test fun wildlifeOnlyAppearsOnApproachAndStaysInClearing() {
        assertTrue(bank.wildlife(IslandNavigation.FAR_BANK_LOOKOUT,3f,false).isEmpty())
        for(night in listOf(false,true))for(i in 0..120){
            val group=bank.wildlife(bank.MEADOW,i*.125f,night)
            assertEquals(if(night)4 else 2,group.size)
            for(item in group){
                assertTrue(bank.contains(RoomPoint(item.x,item.d)))
                assertEquals(if(night)FieldLife.Species.FIREFLY else FieldLife.Species.BUTTERFLY,item.species)
                assertTrue(item.y in .3f..1.25f && item.scale in .5f..1.8f && item.flutter in .26f..1.01f)
            }
        }
        assertNotEquals(bank.wildlife(bank.GROVE,0f,false),bank.wildlife(bank.GROVE,1f,false))
    }
}
