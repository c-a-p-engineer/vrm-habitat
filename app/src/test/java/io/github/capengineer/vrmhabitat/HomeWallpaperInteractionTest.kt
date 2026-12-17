package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test
class HomeWallpaperInteractionTest {
    @Test fun stationedTapOnlyAndNeverAtDock(){
        val g=HomeTapGesture(7f)
        g.down(50f,50f,1000);assertEquals(.50f to .50f,g.up(50f,50f,1100,100,100))
        assertNull(g.up(50f,50f,1101,100,100))
        g.down(50f,50f,2000);g.move(70f,50f);assertNull(g.up(50f,50f,2100,100,100))
        g.down(50f,50f,3000);assertNull(g.up(50f,50f,3440,100,100))
        g.down(50f,88f,4000);assertNull(g.up(50f,88f,4100,100,100))
        g.down(50f,50f,5000);assertNull(g.up(50f,50f,5100,100,100,2))
    }
    @Test fun sparseSleepMotionAndHandlessFallback(){
        assertEquals(SleepPose(),SleepMotion.sample(Float.NaN,true))
        assertEquals(SleepPose(),SleepMotion.sample(7f,true))
        assertTrue(SleepMotion.sample(5.98f,true).foot>7f)
        assertTrue(SleepMotion.sample(13.2f,true).turn>5f)
        assertTrue(SleepMotion.sample(42.2f,true).turn < -5f)
        assertEquals(0f,SleepMotion.sample(5.98f,false).foot,0f)
        assertTrue(SleepMotion.sample(5.98f,false).wobble>.015f)
    }
}
