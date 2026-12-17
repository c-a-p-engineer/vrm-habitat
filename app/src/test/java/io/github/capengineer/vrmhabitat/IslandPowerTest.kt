package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandPowerTest {
    @Test fun saverWithoutOptInPreservesNightSkyAndDimsNothing() {
        val state=IslandPower()
        val night=DaySky.at(1f)
        repeat(50){assertEquals(night,state.advance(night,true,false,.1f))}
        assertEquals(1f,state.lightingScale,0f)
    }

    @Test fun enabledDuskMorphsMoonWithoutChangingNightClassification() {
        val state=IslandPower()
        val night=DaySky.at(1f)
        var previous=1f
        repeat(27) {
            val f=state.advance(night,true,true,.1f)
            assertTrue(f.moon)
            assertTrue(f.moonMix in 0f..previous)
            assertTrue(previous-f.moonMix<.06f)
            previous=f.moonMix
        }
        val end=state.advance(night,true,true,.25f)
        val sunset=DaySky.at(17.65f)
        assertEquals(sunset.copy(moon=true),end)
        assertEquals(.83f,state.lightingScale,.001f)
    }

    @Test fun recoveryReturnsToLatestClockNotOldSnapshot() {
        val state=IslandPower()
        val night=DaySky.at(1f)
        val noon=DaySky.at(12f)
        repeat(32){state.advance(night,true,true,.1f)}
        val intermediate=state.advance(noon,false,true,.15f)
        assertFalse(intermediate.moon)
        assertNotEquals(noon,intermediate)
        assertNotEquals(DaySky.at(17.65f),intermediate)
        repeat(30){state.advance(noon,false,true,.1f)}
        assertEquals(noon,state.advance(noon,false,true,.1f))
        assertEquals(1f,state.lightingScale,0f)
    }

    @Test fun delayIsIncreasedOnlyForLowPower() {
        assertEquals(33L,IslandPower.frameDelayMs(false,33L))
        assertEquals(67L,IslandPower.frameDelayMs(true,33L))
        assertEquals(90L,IslandPower.frameDelayMs(true,90L))
    }
}
