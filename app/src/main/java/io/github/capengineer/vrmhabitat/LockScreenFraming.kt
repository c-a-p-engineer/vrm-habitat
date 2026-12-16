package io.github.capengineer.vrmhabitat

import kotlin.math.ceil
import kotlin.math.floor

/** Conservative lock-screen composition. Normalized positions use a top-left origin. */
internal object LockScreenFraming {
    // Observed fingerprint center near .735 with lower text; leave margin above both.
    const val CLIP_TOP=.245f
    const val CLIP_BOTTOM=.645f
    private const val FIT_TOP=.270f
    private const val FIT_BOTTOM=.620f
    data class Fit(val scale:Float,val ndcY:Float)
    fun fit(minNdcY:Float,maxNdcY:Float):Fit{
        if(!minNdcY.isFinite()||!maxNdcY.isFinite()||maxNdcY<minNdcY)return Fit(1f,0f)
        val bottom=1f-2f*FIT_BOTTOM
        val top=1f-2f*FIT_TOP
        val span=maxNdcY-minNdcY
        val scale=if(span>top-bottom)(top-bottom)/span else 1f
        val center=(minNdcY+maxNdcY)*.5f
        val half=span*scale*.5f
        val low=bottom+half
        val high=top-half
        val desired=if(low<=high)center.coerceIn(low,high)else(bottom+top)*.5f
        return Fit(scale,desired-scale*center)
    }
    /** Pixel rows completely inside the protected band; OpenGL uses bottom origin. */
    fun scissorBottom(height:Int)=ceil((1.0-CLIP_BOTTOM.toDouble())*height).toInt()
    fun scissorHeight(height:Int)=(floor((1.0-CLIP_TOP.toDouble())*height).toInt()-scissorBottom(height)).coerceAtLeast(0)
}
