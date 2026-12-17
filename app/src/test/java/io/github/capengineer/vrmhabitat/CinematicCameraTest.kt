package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class CinematicCameraTest {
    private val base=CameraFraming()
    private val center=RoomPoint(0f,6f)
    @Test fun orbitStartsImmediatelyAndDoesNotOvershoot() {
        val c=CinematicCamera()
        var p=base
        var maxYaw=0f
        repeat(600) {
            val next=c.advance(1f/30f,base,center,HouseZone.GARDEN,CinematicCamera.Intent.OBSERVE,true).camera
            if(it==10)assertNotEquals(base,next)
            assertTrue(abs(p.yaw-next.yaw)<.13f)
            maxYaw=maxOf(maxYaw,abs(next.yaw))
            p=next
        }
        assertTrue(maxYaw in 4f..5.5f)
    }
    @Test fun locksAndContactDoNotInheritCameraOffsets() {
        val c=CinematicCamera()
        c.advance(.1f,base,center,HouseZone.GARDEN,CinematicCamera.Intent.OBSERVE,true)
        assertEquals(base,c.advance(.1f,base,center,HouseZone.GARDEN,CinematicCamera.Intent.OBSERVE,false).camera)
    }
    @Test fun riverFavorsTheWaterAndTravelFollowsResident() {
        val c=CinematicCamera()
        var p=base
        repeat(20){p=c.advance(.20f,base,RoomPoint(.67f,6f),HouseZone.RIVER,CinematicCamera.Intent.TRAVEL,true).camera}
        assertTrue(p.panX<-.08f)
        assertTrue(p.pitch< -3f)
        assertTrue(p.zoom<.9f)
    }
    @Test fun reactionHoldsSubjectCompositionBrieflyThenMoves() {
        val c=CinematicCamera()
        var p=base
        repeat(30){p=c.advance(.1f,base,center,HouseZone.GARDEN,CinematicCamera.Intent.OBSERVE,true).camera}
        repeat(5){assertEquals(p,c.advance(.1f,base,center,HouseZone.GARDEN,CinematicCamera.Intent.REACTION,true).camera)}
        repeat(2){c.advance(.1f,base,center,HouseZone.GARDEN,CinematicCamera.Intent.REACTION,true)}
        val next=c.advance(.1f,base,center,HouseZone.GARDEN,CinematicCamera.Intent.REACTION,true).camera
        assertNotEquals(p,next)
    }
    @Test fun workPushesInWithoutPortraitCrop() {
        val c=CinematicCamera()
        var f=AutomaticCamera.Frame(base)
        repeat(20){f=c.advance(.2f,base,center,HouseZone.LIVING,CinematicCamera.Intent.WORK,true)}
        assertTrue(f.camera.zoom>1.08f)
        assertEquals(0f,f.faceMix,0f)
    }
}
