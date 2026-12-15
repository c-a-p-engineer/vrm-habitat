package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test
class JointMotionTest{
    @Test fun walkOppositeLimbs(){
        val t=.25f
        val l=JointMotion.rotation("leftUpperLeg",t,Action.WANDER)[0]
        val r=JointMotion.rotation("rightUpperLeg",t,Action.WANDER)[0]
        assertTrue(kotlin.math.abs(l)>10f);assertEquals(l,-r,.001f)
        assertTrue(l*JointMotion.rotation("leftUpperArm",t,Action.WANDER)[0]<0)
    }
    @Test fun cheerRaisesArms(){assertTrue(JointMotion.rotation("leftUpperArm",.5f,Action.CHEER)[2]>45f);assertTrue(JointMotion.rotation("rightUpperArm",.5f,Action.CHEER)[2]<-45f)}
    @Test fun paletteFitsGles2Minimum(){assertEquals(HumanoidRig.NAMES.size,HumanoidRig.COUNT);assertTrue(HumanoidRig.COUNT*4+8<=128)}
}
