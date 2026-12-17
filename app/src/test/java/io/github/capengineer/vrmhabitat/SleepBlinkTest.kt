package io.github.capengineer.vrmhabitat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SleepBlinkTest {
    @Test fun closesSmoothlyThenStaysClosed() {
        val lids=SleepBlink()
        var previous=0f
        repeat(10){
            val current=lids.advance(true,.06f)
            assertTrue(current>=previous && current<=1f)
            if(it in 1..7)assertTrue(current in .01f..0.999f)
            previous=current
        }
        repeat(90){assertEquals(1f,lids.advance(true,.03f),0f)}
    }

    @Test fun wakeIsSlowAndEndsOpen() {
        val lids=SleepBlink()
        repeat(20){lids.advance(true,.06f)}
        assertTrue(lids.advance(false,.06f) in .8f..<1f)
        var previous=1f
        repeat(12){
            val current=lids.advance(false,.06f)
            assertTrue(current<=previous && current>=0f)
            previous=current
        }
        assertEquals(0f,lids.advance(false,.03f),0f)
    }

    @Test fun finiteClampAndReset() {
        val lids=SleepBlink()
        assertEquals(0f,lids.advance(true,Float.NaN),0f)
        assertEquals(0f,lids.advance(true,-1f),0f)
        assertTrue(lids.advance(true,10f) in .01f..0.999f)
        lids.reset()
        assertEquals(0f,lids.advance(false,.5f),0f)
    }
}
