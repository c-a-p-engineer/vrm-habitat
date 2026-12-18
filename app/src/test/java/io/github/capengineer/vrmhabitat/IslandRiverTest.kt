package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandRiverTest {
    @Test fun surfaceIsContinuousAtSeamsAndEndsInCoastAndMassif(){
        val mouth=IslandRiver.toSea.first().start
        assertMouthInBay(mouth)
        assertTrue(CrescentCoast.land(-9.75f,21.72f))
        assertEquals(IslandRiver.creek.first().start,IslandRiver.toSea.last().end)
        assertEquals(IslandRiver.creek.last().end,IslandRiver.toSource.first().start)
        for(ribbon in listOf(IslandRiver.toSea,IslandRiver.toSource))
            assertTrue(ribbon.zipWithNext().all{(a,b)->a.end==b.start})
        val source=IslandRiver.toSource.last().end
        assertTrue(source.d>54f&&source.elevation>.6f)
        assertTrue(CrescentCoast.land(center(source),source.d))
    }
    @Test fun waterFootprintsAreNotWalkableAndOnlyABuiltBridgeOpens(){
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
        assertFalse(without.safe(local(IslandNavigation.FORD_D)))
        assertFalse(with.safe(local(IslandNavigation.FORD_D)))
        assertFalse(without.safe(local(IslandNavigation.BRIDGE_D)))
        assertTrue(with.safe(local(IslandNavigation.BRIDGE_D)))
    }
    private fun center(row:IslandRiver.Row)=(row.bank.left+row.bank.right)*.5f
    private fun assertMouthInBay(row:IslandRiver.Row){
        assertFalse(CrescentCoast.land(center(row),row.d))
        assertTrue(CrescentCoast.sheltered(center(row),row.d))
        assertTrue(row.elevation<0f)
    }
    @Test fun gardenWatershedMeetsBothPondAndSea(){
        val r=IslandRiver.gardenStream
        assertTrue(r.zipWithNext().all{(a,b)->a.end==b.start})
        assertMouthInBay(r.first().start)
        assertTrue(CrescentCoast.land(-9.85f,19.80f))
        val g=IslandSurface.origin(HouseZone.GARDEN)
        assertTrue(IslandRiver.isExtensionWater(RoomPoint(g.x+IslandNavigation.POND_X,g.d+IslandNavigation.POND_D),0f))
    }
}
