package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandRiverTest {
    @Test fun surfaceIsContinuousAtSeamsAndEndsInCoastAndMassif(){
        val mouth=IslandRiver.toSea.first().start
        assertTrue(mouth.d in IslandNavigation.SHORE_D..17.0f)
        assertTrue(mouth.bank.right<6f)
        assertEquals(IslandRiver.creek.first().start,IslandRiver.toSea.last().end)
        assertEquals(IslandRiver.creek.last().end,IslandRiver.toSource.first().start)
        for(ribbon in listOf(IslandRiver.toSea,IslandRiver.toSource))
            assertTrue(ribbon.zipWithNext().all{(a,b)->a.end==b.start})
        val source=IslandRiver.toSource.last().end
        assertTrue(source.d>60f&&source.elevation>1f)
    }
    @Test fun newBankFootprintsAreNeverWalkableButBridgeAndFordRemain(){
        val without=IslandNavigation.Terrain(IslandSandbox.start(19L))
        val with=IslandNavigation.Terrain(IslandSandbox.start(19L).copy(bridgeStage=2))
        for(r in IslandRiver.extensions){
            val d=(r.start.d+r.end.d)*.5f
            val b=requireNotNull(r.bank(d))
            val p=RoomPoint((b.left+b.right)*.5f,d)
            assertTrue(IslandRiver.isExtensionWater(p,0f))
            assertFalse(without.safe(p))
        }
        fun local(d:Float)=IslandNavigation.world(HouseZone.RIVER,RoomPoint(1.05f,d))
        assertTrue(without.safe(local(IslandNavigation.FORD_D)))
        assertFalse(without.safe(local(IslandNavigation.BRIDGE_D)))
        assertTrue(with.safe(local(IslandNavigation.BRIDGE_D)))
    }
}
