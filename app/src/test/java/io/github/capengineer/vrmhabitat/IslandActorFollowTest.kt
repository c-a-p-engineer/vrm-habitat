package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class IslandActorFollowTest {
    @Test fun keepsResidentInFrameWalkingLeftFromStockpileAndThenRight(){
        val f=IslandActorFollow()
        var cap=0f
        for(i in 0..240){
            val t=i/60f
            val x=if(i<=120).25f-i*.031f else -3.47f+(i-120)*.052f
            val depth=7.2f+i*.013f
            val sx=5.4f
            val shift=f.advance(t,x*sx,depth,sx)
            val actual=(x*sx+sx*shift)/depth
            assertTrue("resident leaves safe area at $i: $actual",abs(actual)<=.501f)
            cap=maxOf(cap,abs(shift))
        }
        assertTrue("follow must go beyond the legacy pan range",cap>1f)
    }
    @Test fun stableSettlesAndResetsAtSceneCut(){
        val f=IslandActorFollow()
        var shift=0f
        for(i in 0..120) shift=f.advance(i/60f,-8f,8f,5.4f)
        assertEquals(-.15f,(-8f+shift*5.4f)/8f,.005f)
        assertEquals(0f,f.advance(2.1f,Float.NaN,8f,5.4f),.0001f)
        assertEquals(0f,f.advance(2.2f,0f,6f,5.4f),.0001f)
    }
}
