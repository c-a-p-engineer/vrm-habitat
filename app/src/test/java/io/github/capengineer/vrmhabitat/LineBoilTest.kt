package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class LineBoilTest {
    @Test fun timelineIsSteppedBoundedAndDeterministic() {
        assertEquals(0,LineBoil.frame(0f))
        assertEquals(0,LineBoil.frame(.124f))
        assertEquals(1,LineBoil.frame(.125f))
        assertEquals(15,LineBoil.frame(1.999f))
        assertEquals(0,LineBoil.frame(2f))
        for(i in 0..31)assertEquals(i%16,LineBoil.frame(i*.125f))
        assertEquals(0,LineBoil.frame(Float.NaN))
        assertEquals(0,LineBoil.frame(-1f))
    }
    @Test fun surfaceAndSkyUseSameFinishingFunction(){
        val surface=WorldLookShader.surface.substringAfter("vec3 habitatFinish").substringBefore("vec3 habitatLook")
        val sky=WorldLookShader.sky.substringAfter("vec3 habitatFinish").substringBefore("vec3 habitatSkyLook")
        assertEquals(surface.trim().substringBefore("//").trim(),sky.trim())
        assertFalse(SceneSettings().lineBoil)
    }
}
