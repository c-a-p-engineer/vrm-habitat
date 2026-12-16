package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class LockScreenActionsTest {
    @Test fun onlyLegacyDefaultMigrates() {
        val front=CameraFraming()
        val custom=CameraFraming(panX=.11f,yaw=10f)
        assertEquals(CameraFraming.lockScreenSafe, CameraFraming.initial(front,false))
        assertEquals(front, CameraFraming.initial(front,true))
        assertEquals(custom, CameraFraming.initial(custom,false))
        assertEquals(custom, CameraFraming.initial(custom,true))
    }
    @Test fun anchorProjectsUpByTwentyPercent() {
        val p=CameraFraming.lockScreenSafe.projection(1f,2048f/922f,.12f)
        assertEquals(.70f,-p.bottom/(p.top-p.bottom),.0001f)
    }
    @Test fun facePressAndImpactAreTemporary() {
        fun pose(a:Action,q:Float)=HabitatDirector.clip(a,q,q*5.2f,1f)
        assertEquals(0f,pose(Action.PRESS,.12f).contact,.0001f)
        assertTrue(pose(Action.PRESS,.47f).contact>.8f)
        assertEquals(0f,pose(Action.PRESS,.92f).contact,.0001f)
        assertTrue(pose(Action.GLASS_CRASH,.32f).depth>.80f)
        assertEquals(0f,pose(Action.GLASS_CRASH,.32f).contact,.0001f)
        assertTrue(pose(Action.GLASS_CRASH,.44f).contact>.8f)
        assertEquals(0f,pose(Action.GLASS_CRASH,.85f).contact,.0001f)
    }
    @Test fun manualDashRunsOnceAndDoesNotEnterAutomaticRotation() {
        val d=HabitatDirector(7L)
        d.select(Action.GLASS_CRASH)
        assertEquals(Action.GLASS_CRASH,d.advance(.1f).action)
        repeat(24){ d.advance(.25f) }
        assertTrue(d.isAutomatic())
        repeat(900){ assertNotEquals(Action.GLASS_CRASH,d.advance(.25f).action) }
    }
}
