package io.github.capengineer.vrmhabitat

import org.junit.Assert.assertEquals
import org.junit.Test

class WallpaperViewportTest {
    @Test fun realDisplayCenteredInsideWiderAndTallerBuffer() {
        val v = WallpaperViewport.centered(2201, 2601, 1080, 2400)
        assertEquals(560, v.left)
        assertEquals(100, v.top)
        assertEquals(101, v.glBottom)
        assertEquals(0.5f, v.touchX(540f), .001f)
        assertEquals(0.5f, v.touchY(1200f), .001f)
    }

    @Test fun rotationRecomputesAndNeverGoesOutsideBuffer() {
        val v = WallpaperViewport.centered(2000, 1000, 2400, 900)
        assertEquals(0, v.left)
        assertEquals(2000, v.width)
        assertEquals(900, v.height)
        assertEquals(50, v.glBottom)
        assertEquals(1f, v.touchY(1001f), .001f)
    }

    @Test fun unknownDisplayFallsBackToBuffer() {
        val v = WallpaperViewport.centered(1080, 2400, 0, 0)
        assertEquals(WallpaperViewport(0, 0, 1080, 2400, 2400), v)
    }
}
