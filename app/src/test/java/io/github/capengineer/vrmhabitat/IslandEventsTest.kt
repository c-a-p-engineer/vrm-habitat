package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test
class IslandEventsTest {
    private val sea=IslandEvents.Context("SEA","CLEAR",7)
    @Test fun hiddenOrPreviewDoesNotQueueAndReturnWaits() {
        val e=IslandEvents()
        assertNull(e.sample(0,false,sea))
        assertNull(e.sample(60000,true,sea))
        assertNull(e.sample(62500,true,sea))
        assertNotNull(e.sample(64000,true,sea))
        assertNull(e.sample(65000,false,sea))
        assertNull(e.sample(125000,true,sea))
    }
    @Test fun sleepSuppressesEvenTapAndDoesNotConsumeWelcome() {
        val e=IslandEvents()
        val sleeping=sea.copy(zone="GARDEN",sleeping=true)
        assertNull(e.sample(1800,true,sleeping))
        assertNull(e.tap(7000,true,sleeping))
        assertNull(e.sample(7000,true,sleeping.copy(sleeping=false)))
        assertEquals(IslandEvents.Moment.WELCOME,e.sample(11000,true,sleeping.copy(sleeping=false))?.id)
    }
    @Test fun contextAndCooldownAndRecentText() {
        val e=IslandEvents()
        val wet=sea.copy(zone="CAVE",weather="STORM")
        assertNull(e.sample(0,true,wet))
        assertEquals(IslandEvents.Moment.SHELTER,e.sample(3900,true,wet)?.id)
        assertNull(e.tap(4500,true,wet))
        val lines=(1..6).mapNotNull { e.tap(it*25000L,true,wet) }
        assertTrue(lines.size>=4)
        assertEquals(lines.size,lines.distinct().size)
    }
    @Test fun noSpeechSettingStillAllowsSilentMoment() {
        val e=IslandEvents()
        assertNull(e.sample(0,true,sea.copy(speaks=false)))
        val cue=e.sample(4500,true,sea.copy(speaks=false))
        assertEquals(IslandEvents.Moment.COAST,cue?.id)
        assertNull(cue?.line)
        assertNull(e.tap(30000,true,sea.copy(speaks=false)))
    }
}

