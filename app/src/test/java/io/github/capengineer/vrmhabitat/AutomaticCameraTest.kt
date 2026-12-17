package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class AutomaticCameraTest {
    private val base=CameraFraming(panX=.10f,panY=.12f,yaw=8f,pitch=5f,zoom=1.10f)

    @Test fun disabledAlwaysUsesSavedCamera(){
        val d=AutomaticCamera(62)
        repeat(500){ assertEquals(AutomaticCamera.Frame(base),d.advance(.25f,false,true,base)) }
    }
    @Test fun movesOnlyOccasionallyAlternatesAndStaysBounded(){
        val d=AutomaticCamera(62)
        repeat(54){ assertEquals(AutomaticCamera.Frame(base),d.advance(.25f,true,true,base)) }
        var hasOrbit=false;var hasPortrait=false;var hasRest=false
        repeat(500){
            val frame=d.advance(.25f,true,true,base)
            val c=frame.camera
            hasOrbit=hasOrbit||c!=base
            hasPortrait=hasPortrait||frame.faceMix>.5f
            hasRest=hasRest||frame==AutomaticCamera.Frame(base)
            assertTrue(c.yaw in base.yaw-7f..base.yaw+7f)
            assertTrue(c.panY in base.panY..(base.panY+.0281f))
            assertEquals(base.zoom,c.zoom,.0001f)
        }
        assertTrue(hasOrbit&&hasPortrait&&hasRest)
    }
    @Test fun eligibilityLossCancelsUntilAFreshWait(){
        val d=AutomaticCamera(62)
        repeat(65){d.advance(.25f,true,true,base)}
        assertNotEquals(AutomaticCamera.Frame(base),d.advance(.25f,true,true,base))
        assertEquals(AutomaticCamera.Frame(base),d.advance(.25f,true,false,base))
        repeat(54){assertEquals(AutomaticCamera.Frame(base),d.advance(.25f,true,true,base))}
    }
    @Test fun manualOverrideIsImmediateAndCannotAlterSettings(){
        val d=AutomaticCamera(62)
        repeat(65){d.advance(.25f,true,true,base)}
        d.manual()
        val edit=base.copy(zoom=.9f)
        repeat(80){assertEquals(AutomaticCamera.Frame(edit),d.advance(.25f,true,true,edit))}
        assertEquals(AutomaticCamera.Frame(edit),d.advance(.25f,true,true,edit)) // enters eased-in shot
        assertNotEquals(AutomaticCamera.Frame(edit),d.advance(.25f,true,true,edit))
    }
    @Test fun incompatibilitiesDoNotStackWithAutoCamera(){
        for(action in listOf(Action.PRESS,Action.GLASS_CRASH,Action.SPIN,Action.PLAY,Action.ESCAPE)){
            assertFalse(AutomaticCamera.allows(action))
        }
    }
}
