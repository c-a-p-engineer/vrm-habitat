package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class HomeGreetingTest {
    @Test fun progressesOnlyWhenPresentedThenNeverReplays() {
        val state=HomeGreeting(false)
        assertEquals(0f,state.phase(true)!!,0f)
        assertNull(state.phase(false))
        repeat(100){assertFalse(state.didPresent(false,.12f))}
        repeat(22){assertFalse(state.didPresent(true,.1f))}
        assertEquals(2.2f,state.phase(true)!!,.001f)
        repeat(3){assertFalse(state.didPresent(true,.1f))}
        assertTrue(state.didPresent(true,.12f))
        assertNull(state.phase(true))
        assertFalse(state.didPresent(true,1f))
    }
    @Test fun respectsSeenFlagAndIgnoresClockJumps() {
        assertNull(HomeGreeting(true).phase(true))
        val state=HomeGreeting(false)
        assertFalse(state.didPresent(true,50f))
        assertFalse(state.didPresent(true,Float.NaN))
        assertEquals(.12f,state.phase(true)!!,0f)
    }
}
