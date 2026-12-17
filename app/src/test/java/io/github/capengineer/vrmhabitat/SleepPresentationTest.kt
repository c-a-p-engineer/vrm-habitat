package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test

class SleepPresentationTest {
    @Test fun eyelidsStayClosedUntilWake(){
        val eyelids=SleepBlink()
        var weight=0f
        repeat(35){weight=eyelids.advance(true,.03f)}
        assertEquals(1f,weight,0f)
        repeat(1000){weight=eyelids.advance(true,.03f)}
        assertEquals(1f,weight,0f)
        weight=eyelids.advance(false,.03f)
        assertTrue(weight in .9f..<1f)
        repeat(35){weight=eyelids.advance(false,.03f)}
        assertEquals(0f,weight,0f)
    }
    @Test fun unsupportedSleepDoesNotGetCloseUp(){
        assertFalse(SleepPresentation.closeup(true,false,1f))
        assertFalse(SleepPresentation.closeup(true,true,.6f))
        assertTrue(SleepPresentation.closeup(true,true,1f))
    }
}
