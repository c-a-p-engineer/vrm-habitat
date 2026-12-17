package io.github.capengineer.vrmhabitat

import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class IslandDebugLabTest {
    @Test fun fastTicksAndTomorrowAreSeparateFromAnOrdinaryIsland(){
        val normal=IslandSandbox.start(77)
        val pair=IslandDebugLab(77) to IslandDebugLab(77)
        repeat(6) { pair.first.tick(250,60); pair.second.tick(250,1) }
        assertTrue(pair.first.virtualMs>pair.second.virtualMs)
        assertTrue(pair.first.state.count>pair.second.state.count)
        assertEquals(normal,IslandSandbox.start(77))
        val before=pair.first.state
        val day=pair.first.day
        pair.first.tomorrow()
        assertEquals(day+1,pair.first.day)
        assertEquals(360,pair.first.minute)
        assertEquals(before,pair.first.state)
    }
    @Test fun normalModesIncludeOnlyRealTimeAndTwiceDaylight(){
        val zone=ZoneId.of("UTC")
        assertEquals(listOf(1,2),HabitatClock.normalRates)
        assertEquals(7*60+60,HabitatClock(0L,2,zone,420).at(30L*60*1000).minute)
        assertEquals(30,HabitatClock(0L,1,zone,420).at(30L*60*1000).minute)
    }
}
