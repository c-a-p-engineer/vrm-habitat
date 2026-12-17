package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class CowWildAndPaverTest {
    @Test fun wildCowStaysSingleAndSafeAcrossReloadUntilFeed() {
        val out=IslandCow.State(IslandCow.Phase.OUTSIDE,IslandCow.Phase.OUTSIDE.ms-1,1)
        val wild=IslandCow.advance(out,16,true)
        assertEquals(IslandCow.Phase.WILD_WAIT,wild.phase)
        assertTrue(IslandCow.canRescue(wild))
        assertFalse(IslandCow.blocks(IslandCow.frame(wild).position,IslandCow.Fence.HOLE))
        val reopened=IslandCow.decode(IslandCow.encode(wild))
        assertEquals(wild,reopened)
        assertEquals(wild,IslandCow.advance(reopened,100_000,true))
        assertEquals(wild,IslandCow.advance(reopened,16,false,offerFeed=true))
        val returning=IslandCow.advance(reopened,16,true,offerFeed=true)
        assertEquals(IslandCow.Phase.RETURN,returning.phase)
        assertEquals(IslandCow.frame(wild).position,IslandCow.frame(returning).position)
        assertEquals(1,returning.completed)
    }
    @Test fun autoCareRemainsAndTheWaitingBranchCanBeDisabled(){
        val out=IslandCow.State(IslandCow.Phase.OUTSIDE,IslandCow.Phase.OUTSIDE.ms-1)
        assertEquals(IslandCow.Phase.RETURN,IslandCow.advance(out,16,true).phase)
        assertEquals(IslandCow.Phase.RETURN,IslandCow.advance(out.copy(completed=1),16,true,letStray=false).phase)
    }
    @Test fun paversAreLowAndBridgeSupportsOnlyOnceBuilt(){
        assertEquals(.008f,RoomMeshes.paverSupport(HouseZone.GARDEN,0f,3.65f),.0001f)
        assertEquals(0f,RoomMeshes.paverSupport(HouseZone.GARDEN,3f,7.0f),.0001f)
        val x=FieldLife.riverX(2.7f)
        assertEquals(.273f,FieldLife.surfaceHeight(HouseZone.RIVER,x,7.9f,true),.0001f)
        assertTrue(FieldLife.surfaceHeight(HouseZone.RIVER,x,7.9f,false)<.01f)
        val before=RoomMeshes.outdoor(HouseZone.RIVER,false)
        val after=RoomMeshes.outdoor(HouseZone.RIVER,true)
        assertEquals(CppLife.bridge().triangleCount,after.triangleCount-before.triangleCount)
    }
}
