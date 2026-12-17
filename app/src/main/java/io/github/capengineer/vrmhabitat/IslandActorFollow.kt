package io.github.capengineer.vrmhabitat

import kotlin.math.exp

/** Automatic outdoor follow, performed in view-space after the terrain sight line.
 * Unlike manual pan, this is governed by the resident's projected position, not an arbitrary world X limit. */
internal class IslandActorFollow {
    private var shift=0f
    private var previous=Float.NaN
    fun reset(){shift=0f;previous=Float.NaN}
    fun advance(time:Float,clipX:Float,clipW:Float,projectionX:Float):Float {
        if(!clipX.isFinite()||!clipW.isFinite()||!projectionX.isFinite()||clipW<.15f||projectionX<.01f){
            reset();return 0f
        }
        val step=if(time.isFinite()&&previous.isFinite()&&time>=previous)(time-previous).coerceAtMost(.12f) else .033f
        previous=time
        val original=clipX/clipW
        val viewUnits=clipW/projectionX
        val wanted=(original.coerceIn(-.15f,.15f)-original)*viewUnits
        shift+=(wanted-shift)*(1f-exp(-5.7f*step))
        // Preserve a large portrait-safe margin even on camera cuts, a world recenter or skipped frames.
        shift=shift.coerceIn((-.50f-original)*viewUnits,(.50f-original)*viewUnits)
        return shift
    }
}
