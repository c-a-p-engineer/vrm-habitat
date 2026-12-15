package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class BehaviorTest {
    @Test fun staysOnScreen(){
        for(i in 0..2400){val p=Behavior.pose(i/100f,10f);assertTrue(abs(p.x)<=.261f);assertTrue(p.jump in 0f..0.18f)}
    }
    @Test fun touchJumps(){assertTrue(Behavior.pose(15f,.6f).jump>.15f)}
    @Test fun idleStaysStill(){val p=Behavior.pose(15f,10f);assertEquals(0f,p.x,0f);assertEquals(0f,p.jump,0f)}
    @Test fun deterministic(){assertEquals(Behavior.pose(3f,10f),Behavior.pose(3f,10f))}
}
