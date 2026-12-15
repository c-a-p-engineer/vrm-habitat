package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class HabitatDirectorTest{
    @Test fun depthChangesSizeAndFloor(){
        assertTrue(HabitatSpace.perspectiveScale(-1f)<1f)
        assertEquals(1f,HabitatSpace.perspectiveScale(0f),.001f)
        assertTrue(HabitatSpace.perspectiveScale(1f)>1.9f)
        assertTrue(HabitatSpace.footY(.86f,-1f,0f)<.86f)
        assertTrue(HabitatSpace.footY(.86f,1f,0f)>.86f)
        assertTrue(HabitatDirector.clip(Action.EXPLORE,.5f,4f,1f).depth<-.7f)
        assertTrue(HabitatDirector.clip(Action.APPROACH,.5f,3f,1f).depth>.8f)
    }
    @Test fun peekExitsAndReturnsBothDirections(){
        for(side in listOf(-1f,1f)){
            val out=HabitatDirector.clip(Action.PEEK,.24f,2f,side)
            val peek=HabitatDirector.clip(Action.PEEK,.5f,4f,side)
            val end=HabitatDirector.clip(Action.PEEK,1f,8f,side)
            assertTrue(abs(HabitatSpace.centerX(0f,out.edge,.3f))>.7f)
            assertTrue(abs(peek.edge)<abs(out.edge))
            assertEquals(0f,end.edge,.001f)
        }
    }
    @Test fun contactAndEscape(){
        assertTrue(HabitatDirector.clip(Action.PRESS,.5f,3f,1f).contact>.5f)
        assertTrue(HabitatDirector.clip(Action.ESCAPE,.5f,4f,1f).lift>.2f)
        assertTrue(abs(JointMotion.rotation("leftUpperArm",.4f,Action.PRESS)[0])>30f)
        assertTrue(abs(JointMotion.rotation("leftUpperLeg",.25f,Action.ESCAPE)[0])>10f)
    }
    @Test fun touchTracksAndAutoResponds(){
        val d=HabitatDirector(1L);d.tap(.95f,.1f)
        var f=d.advance(.1f);repeat(6){f=d.advance(.1f)}
        assertEquals(Action.LOOK,f.action)
        assertTrue(f.pose.gazeYaw>20f);assertTrue(f.pose.gazePitch< -10f)
        d.select(Action.PRESS);d.tap(.1f,.8f)
        repeat(10){f=d.advance(.1f)}
        assertEquals(Action.PRESS,f.action)
        assertTrue(f.pose.gazeYaw< -15f)
    }
    @Test fun clipsFiniteAndBounded(){
        for(a in Action.entries)for(i in 0..100){
            val p=HabitatDirector.clip(a,i/100f,i/10f,-1f)
            assertTrue(p.depth in -1f..1f);assertTrue(p.edge in -1f..1f)
            assertTrue(p.contact in 0f..1f);assertTrue(p.blend in 0f..1f)
            assertTrue(p.yaw.isFinite()&&p.squash>0f)
        }
    }
    @Test fun autoVariesWithoutConsecutiveRepeats(){
        val d=HabitatDirector(99L)
        val visited=mutableListOf<Action>()
        repeat(20000){
            val f=d.advance(.1f)
            if(visited.lastOrNull()!=f.action)visited.add(f.action)
            else if(f.time<.0001f)fail("Repeated automatic action")
        }
        assertTrue(visited.toSet().size>=12)
        assertTrue(visited.contains(Action.PEEK)&&visited.contains(Action.ESCAPE))
    }
}
