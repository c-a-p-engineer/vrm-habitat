package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class BehaviorTest{
    @Test fun staysOnScreen(){for(a in Action.entries)for(i in 0..800){val p=Behavior.pose(i/100f,10f,a);assertTrue(abs(p.x)<=.26f);assertTrue(p.jump in 0f..0.18f);assertTrue(p.squash>0f);assertTrue(p.yaw.isFinite())}}
    @Test fun touchJumps(){assertTrue(Behavior.pose(15f,.6f,Action.IDLE).jump>.15f)}
    @Test fun idleStaysStill(){val p=Behavior.pose(15f,10f,Action.IDLE);assertEquals(0f,p.x,0f);assertEquals(0f,p.jump,0f)}
    @Test fun deterministic(){assertEquals(Behavior.pose(3f,10f),Behavior.pose(3f,10f))}
    @Test fun distinctActions(){val poses=Action.entries.filter{it!=Action.AUTO}.map{Behavior.pose(2f,10f,it)};assertTrue(poses.toSet().size>=7)}
    @Test fun sleepUsesJointsRatherThanSevereSquash(){
        val p=Behavior.pose(2f,10f,Action.SLEEP)
        assertTrue(p.squash in .90f..1f)
        assertEquals(0f,p.jump,0f)
        assertEquals(0f,p.x,0f)
        assertTrue(JointMotion.rotation("leftLowerLeg",2f,Action.SLEEP)[0]>=30f)
        assertTrue(JointMotion.rotation("head",2f,Action.SLEEP)[0]>=10f)
    }
}
