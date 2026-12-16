package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class LockScreenFramingTest {
    @Test fun photographedBoundsMoveAboveFingerprintWithoutSquash(){
        val lo=1f-2f*.80f
        val hi=1f-2f*.615f
        val fit=LockScreenFraming.fit(lo,hi)
        assertEquals(1f,fit.scale,.001f)
        assertEquals(.62f,(1f-(lo*fit.scale+fit.ndcY))/2f,.001f)
        assertTrue(fit.ndcY>0f)
    }
    @Test fun nearFarAndExtremeCustomViewsFit(){
        for((lo,hi) in listOf(-3f to -1.7f,-1.8f to 1.7f,.85f to 1.4f,-.12f to .10f)){
            val fit=LockScreenFraming.fit(lo,hi)
            assertTrue(fit.scale>0f && fit.scale<=1f)
            assertTrue((1f-(hi*fit.scale+fit.ndcY))/2f >= .2699f)
            assertTrue((1f-(lo*fit.scale+fit.ndcY))/2f <= .6201f)
        }
    }
    @Test fun alreadySafeDoesNotChange(){
        assertEquals(LockScreenFraming.Fit(1f,0f),LockScreenFraming.fit(-.1f,.4f))
    }
    @Test fun integerScissorNeverPaintsIntoReservedRows(){
        for(h in listOf(1,540,1080,1920,2048,3120)){
            val bottom=LockScreenFraming.scissorBottom(h)
            val rows=LockScreenFraming.scissorHeight(h)
            assertTrue(1.0-bottom.toDouble()/h<=LockScreenFraming.CLIP_BOTTOM+1e-7)
            if(rows>0)assertTrue(1.0-(bottom+rows).toDouble()/h>=LockScreenFraming.CLIP_TOP-1e-7)
            assertTrue(1.0-bottom.toDouble()/h<.69)
        }
    }
    @Test fun invalidBoundsKeepProjectionAndRelyOnClip(){
        assertEquals(LockScreenFraming.Fit(1f,0f),LockScreenFraming.fit(Float.NEGATIVE_INFINITY,Float.NaN))
    }
}
