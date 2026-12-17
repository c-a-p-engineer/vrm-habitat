package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class OrientationTumbleTest {
    @Test fun lockedTiltDoesNotSlideOrHop(){
        val tumble=OrientationTumble()
        tumble.physical(1,100L,true)
        val pose=tumble.at(510L,subtle=true)
        assertEquals(0.16f,pose.radians,0.001f)
        assertEquals(0f,pose.slide,0f)
        assertEquals(0f,pose.hop,0f)
    }

    @Test fun rotatesOnceInEachDirectionAndSettles() {
        val a=OrientationTumble()
        a.observe(0,0,true)
        assertEquals(0f,a.at(300).radians,0f)
        a.observe(1,500,true)
        val mid=a.at(910)
        assertTrue(mid.radians>3f && mid.hop>0f && mid.slide<0f)
        a.observe(1,920,true)
        assertEquals(0f,a.at(1320).radians,0f)
        a.observe(0,1400,true)
        assertTrue(a.at(1810).radians< -3f)
    }
    @Test fun ignoresBackgroundRotationAndInvalidEvents() {
        val a=OrientationTumble()
        a.observe(3,0,false)
        a.observe(0,100,false)
        a.observe(0,200,true)
        a.observe(4,300,true)
        assertEquals(OrientationTumble.Frame(),a.at(450))
        a.observe(1,500,true)
        assertNotEquals(OrientationTumble.Frame(),a.at(700))
        a.clear()
        assertEquals(OrientationTumble.Frame(),a.at(710))
    }
}
