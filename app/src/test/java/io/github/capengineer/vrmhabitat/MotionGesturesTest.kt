package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class MotionGesturesTest {
    @Test fun stableTiltOnlyOnceAndNoShakeOnGravityStep(){
        val g=MotionGestures()
        for(ms in 0L..1000L step 50L) assertEquals(MotionGestures.Result(),g.sample(0f,9.81f,0f,ms))
        val events=(1050L..3200L step 50L).map{g.sample(9.81f,0f,0f,it)}
        assertEquals(listOf(1),events.map{it.turn}.filter{it!=0})
        assertFalse(events.any{it.shake})
        val flat=(3250L..4500L step 50L).map{g.sample(0f,0f,9.81f,it)}
        assertFalse(flat.any{it.shake||it.turn!=0})
    }
    @Test fun startleNeedsOppositeImpulsesAndCooldown(){
        val g=MotionGestures()
        for(ms in 0L..400L step 50L)g.sample(0f,9.81f,0f,ms)
        assertFalse(g.sample(18f,9.81f,0f,450L).shake)
        assertFalse(g.sample(19f,9.81f,0f,510L).shake)
        assertTrue(g.sample(-18f,9.81f,0f,580L).shake)
        assertFalse(g.sample(18f,9.81f,0f,650L).shake)
        assertFalse(g.sample(-18f,9.81f,0f,720L).shake)
        for(ms in 770L..4850L step 50L)g.sample(0f,9.81f,0f,ms)
        assertFalse(g.sample(18f,9.81f,0f,4900L).shake)
        assertTrue(g.sample(-18f,9.81f,0f,4990L).shake)
    }
    @Test fun realDisplayWinsAspectGuessAndPhysicalReportDoesNotRestart(){
        val t=OrientationTumble()
        t.observe(0,0,true);t.surface(1080,2400,0,true)
        t.surface(2400,1080,600,true)
        t.observe(3,640,true)
        t.physical(-1,850,true)
        assertTrue(t.at(1010).radians < -3f)
        assertEquals(OrientationTumble.Frame(),t.at(1420))
        t.observe(0,1500,true)
        assertTrue(t.at(1910).radians > 3f)
    }
}
