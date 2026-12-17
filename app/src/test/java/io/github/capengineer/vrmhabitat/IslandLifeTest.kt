package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test
class IslandLifeTest {
    @Test fun hiddenOrOutsidePausesButGrowthIsPassive() {
        val s=IslandLife.State()
        assertEquals(s,IslandLife.advance(s,250,false,true))
        assertEquals(s,IslandLife.advance(s,250,true,false))
        val grow=IslandLife.State(IslandLife.Phase.GROW)
        assertEquals(250L,IslandLife.advance(grow,250,true,false).elapsedMs)
    }
    @Test fun progressesEveryPhaseInOrder() {
        var s=IslandLife.State()
        for(phase in IslandLife.Phase.entries) {
            assertEquals(phase,s.phase)
            repeat((phase.durationMs/250L).toInt()){s=IslandLife.advance(s,250,true,true)}
        }
        assertEquals(IslandLife.State(cycle=1),s)
    }
    @Test fun noCatchUpAfterWakeOrClockChange() {
        val s=IslandLife.State(IslandLife.Phase.GROW,19950,3)
        assertEquals(s,IslandLife.advance(s,Long.MAX_VALUE,false,true))
        assertEquals(IslandLife.State(IslandLife.Phase.HARVEST,0,3),IslandLife.advance(s,Long.MAX_VALUE,true,true))
    }
    @Test fun restoreAndRejectBadData() {
        val grow=IslandLife.State(IslandLife.Phase.GROW,2750,2)
        assertEquals(grow,IslandLife.decode(IslandLife.encode(grow)))
        assertEquals(IslandLife.State(),IslandLife.decode("1:GROW:999999:2"))
        assertEquals(IslandLife.State(),IslandLife.decode("2:GROW:999:2"))
    }
    @Test fun staleEngineCannotAdvanceStateTwice() {
        var raw:String?=null
        val s=IslandLife.State()
        val next=s.copy(elapsedMs=250)
        assertTrue(IslandLife.saveIfCurrent(s,next,{raw},{raw=it;true}))
        assertFalse(IslandLife.saveIfCurrent(s,next,{raw},{raw=it;true}))
        assertEquals(next,IslandLife.decode(raw))
    }
}
