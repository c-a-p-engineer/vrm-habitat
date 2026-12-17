package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI

class BedsideCameraTest {
    @Test fun noAutomaticReframeInFixedManualOrLock() {
        assertFalse(BedsideCamera.enabled(false,false,true))
        assertFalse(BedsideCamera.enabled(true,true,true))
        assertFalse(BedsideCamera.enabled(true,false,false))
        assertTrue(BedsideCamera.enabled(true,false,true))
    }
    @Test fun followsSideOfHeadRatherThanFeet() {
        val root=BedsideCamera.Position(0f,0f,-6f)
        val left=BedsideCamera.shot(root,1f,(PI/2).toFloat(),.5f)
        val right=BedsideCamera.shot(root,1f,(-PI/2).toFloat(),.5f)
        assertTrue(left.target.x < -.5f)
        assertTrue(right.target.x>.5f)
        assertTrue(left.eye.y>left.target.y)
        assertTrue(left.eye.z>left.target.z)
    }
    @Test fun reclinedShotFramesHeadboardAndLooksDownOntoFace() {
        val root=BedsideCamera.Position(-1.3f,0f,-9.25f)
        for(aspect in listOf(.5f,1.75f)) {
            val shot=BedsideCamera.reclinedShot(root,1f,aspect)
            assertTrue(shot.target.z < root.z-.6f)
            assertTrue(shot.eye.y-shot.target.y > 2f)
            assertTrue(shot.eye.y-shot.target.y > 2f*(shot.eye.z-shot.target.z))
        }
    }
    @Test fun highCameraIsActuallyAboveAndLooksIntoRoom() {
        val shot=BedsideCamera.highAngle()
        assertTrue(shot.eye.y-shot.target.y>3f)
        assertTrue(shot.eye.z-shot.target.z>6f)
        assertNotEquals(shot.eye.x,shot.target.x)
    }
    @Test fun rigidViewEndpointsRemainFiniteAndExact() {
        val view=floatArrayOf(1f,0f,0f,0f,0f,1f,0f,0f,0f,0f,1f,0f,-1f,-2f,-3f,1f)
        val shot=BedsideCamera.highAngle()
        assertEquals(BedsideCamera.Position(1f,2f,3f),BedsideCamera.blendView(view,shot,0f).eye)
        assertEquals(shot,BedsideCamera.blendView(view,shot,1f))
    }
    @Test fun transitionsWithNoOvershoot() {
        var b=0f
        repeat(250) { val next=BedsideCamera.advance(b,true,1f/30);assertTrue(next>=b && next<=1f);b=next }
        assertEquals(1f,b,0f)
        repeat(250) { val next=BedsideCamera.advance(b,false,1f/30);assertTrue(next<=b && next>=0f);b=next }
        assertEquals(0f,b,0f)
    }
}
