package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandResidentStatusTest {
    @Test fun travelDoesNotLookLikeAlreadyWorking(){
        val task=IslandSandbox.Task.TILL_PLOT
        val moving=IslandResidentStatus.picture(task,moving=true,working=true)
        assertEquals(IslandResidentStatus.Phase.MOVING,moving.phase)
        assertNull(moving.task)
        val actual=IslandResidentStatus.picture(task,working=true)
        assertEquals(IslandResidentStatus.Phase.WORKING,actual.phase)
        assertEquals(task,actual.task)
        assertEquals(IslandResidentStatus.Phase.SHELTERING,
            IslandResidentStatus.picture(task,working=true,sheltering=true).phase)
    }
    @Test fun lastSeenSnapshotIsScopedToTheWorldAndDestinationIsTravelOnly(){
        val move=IslandResidentStatus.Snapshot(104L,HouseZone.RIVER,IslandResidentStatus.Phase.MOVING,null,HouseZone.FOREST)
        val raw=IslandResidentStatus.encode(move)
        assertEquals(move,IslandResidentStatus.decode(raw,104L))
        assertNull(IslandResidentStatus.decode(raw,105L))
        assertNull(IslandResidentStatus.decode(raw.replace("RIVER","NO_SUCH_ZONE"),104L))
        assertNull(move.copy(destination=HouseZone.RIVER).headingTo)
        val work=move.copy(phase=IslandResidentStatus.Phase.WORKING,task=IslandSandbox.Task.CUT_STAKES)
        assertEquals(work.copy(destination=null),IslandResidentStatus.decode(IslandResidentStatus.encode(work),104L))
    }
    @Test fun pastureIsDeterminedFromPositionNotFromPlannedFeeding(){
        val garden=IslandSurface.origin(HouseZone.GARDEN)
        val gate=RoomPoint(garden.x+IslandCow.GATE,garden.d+IslandCow.FRONT-.82f)
        val inside=RoomPoint(garden.x+IslandCow.GATE,garden.d+(IslandCow.FRONT+IslandCow.BACK)*.5f)
        assertFalse(IslandResidentStatus.isPasture(HouseZone.GARDEN,gate))
        assertTrue(IslandResidentStatus.isPasture(HouseZone.GARDEN,gate,feeding=true))
        assertTrue(IslandResidentStatus.isPasture(HouseZone.GARDEN,inside))
        assertFalse(IslandResidentStatus.isPasture(HouseZone.FOREST,inside))
    }
    @Test fun wallpaperLocationPlusActionFitsEmojiOnlyPolicy(){
        val cue=IslandActionEmoji()
        val moving=cue.sample(100L,IslandSandbox.Task.GATHER_BAMBOO,IslandActionEmoji.Mode.TRAVEL,HouseZone.FOREST)
        assertEquals("👣🌲",moving?.text)
        val work=cue.sample(500L,IslandSandbox.Task.GATHER_BAMBOO,IslandActionEmoji.Mode.WORK,HouseZone.FOREST)
        assertEquals("🌲🎋🪓",work?.text)
        assertEquals(3,IslandActionEmoji.glyphCount(work!!.text))
        assertNull(cue.sample(3000L,IslandSandbox.Task.GATHER_BAMBOO,IslandActionEmoji.Mode.WORK,HouseZone.FOREST))
    }
}
