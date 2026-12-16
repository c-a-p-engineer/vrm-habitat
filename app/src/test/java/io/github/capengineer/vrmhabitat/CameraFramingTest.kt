package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class CameraFramingTest {
    @Test fun frontPreservesSymmetricPerspective() {
        val p=CameraFraming().projection(1f,1.8f,.12f)
        assertEquals(-.020f,p.left,.0001f)
        assertEquals(.020f,p.right,.0001f)
        assertEquals(-p.bottom,p.top,.0001f)
    }
    @Test fun liftedLeavesMoreSpaceBelowActor() {
        val p=CameraFraming.presets[1].projection(1f,1.8f,.12f)
        val screenY=(0f-p.bottom)/(p.top-p.bottom)
        assertEquals(.66f,screenY,.0001f)
    }
    @Test fun panAndZoomRemainIndependentOfAspect() {
        for (height in listOf(1f,1.8f,2.2f)) {
            val p=CameraFraming(panX=.2f,zoom=1.2f).projection(1f,height,.12f)
            assertEquals(.7f,(0f-p.left)/(p.right-p.left),.0001f)
            assertEquals(.040f/1.2f,p.right-p.left,.0001f)
        }
    }
    @Test fun persistedValuesStayWithinSafeBounds() {
        val p=CameraFraming.clamped(Float.NaN,2f,-80f,45f,Float.POSITIVE_INFINITY)
        assertEquals(CameraFraming(0f,.30f,-18f,12f,1f),p)
    }
}
