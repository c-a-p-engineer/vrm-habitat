package io.github.capengineer.vrmhabitat

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** One neutral world coordinate system (+d north); the approved crescent opens east.
 * Signed plan distances drive the top mesh, static water and walker checks. */
internal object CrescentCoast {
    const val minX = -43f
    const val maxX = 42f
    const val minD = -9f
    const val maxD = 64f

    val fishingGround = RoomPoint(2.10f, 16.20f)
    val seaCaveLanding = RoomPoint(4.20f, 12.50f)
    val seaCaveMouth = RoomPoint(4.20f, 11.35f)
    val highCamp = RoomPoint(-3.30f, 8.30f)
    val reefCenters = listOf(RoomPoint(34.7f,15.8f),RoomPoint(36.4f,18.3f),RoomPoint(35.9f,21.4f),
        RoomPoint(37.5f,24.6f),RoomPoint(36.7f,27.5f),RoomPoint(35.2f,30.6f))

    fun outer(x: Float, d: Float): Float {
        val u=(x+2f)/39f; val v=(d-27f)/35.7f
        return 1f-u*u-v*v+.037f*sin(x*.25f+d*.16f)+.023f*cos(d*.31f-x*.16f)
    }
    fun inner(x: Float, d: Float): Float {
        val u=(x-24f)/33f; val v=(d-23f)/14.75f
        return u*u+v*v-1f+.019f*sin(x*.54f+d*.36f)
    }
    fun signed(x: Float,d: Float): Float =
        if(!x.isFinite()||!d.isFinite()) -1f else min(outer(x,d),inner(x,d))
    fun land(x: Float,d: Float): Boolean = signed(x,d)>=0f
    fun sheltered(x: Float,d: Float): Boolean = !land(x,d)&&inner(x,d)<0f&&x<32.0f&&d in 9f..39f

    /** Narrow access off the dock, then a strictly finite bay area. No movement across the outer ring. */
    fun boatWater(x: Float,d: Float): Boolean =
        (x in -.78f..-.02f&&d in 12.10f..16.30f) ||
        (sheltered(x,d)&&x in -.78f..27f&&d in 11.2f..34f)
    // Keep coastal play on the dry side, including at lateral bends in the crescent.
    fun dryBeachDepth(x:Float,desired:Float):Float {
        var d=desired
        repeat(80){if(signed(x,d)>=.006f)return d;d-=.035f}
        return desired
    }
    fun groundTint(x:Float,d:Float):Int {
        if(inner(x,d)<.15f&&d<30f)return if(inner(x,d)<.065f)0xd6b991 else 0xe7cb9d
        if(outer(x,d)<.11f)return if(sin(d*.68f+x*.3f)>.27f)0x819397 else 0x77888a
        if(d>37f&&x>-15f&&x<12f)return if(cos(x*.31f+d*.51f)>.22f)0xb2bf85 else 0xa2b97e
        return if(sin(x*.40f)+cos(d*.34f)>.1f)0x93ae79 else 0x8daf81
    }
    fun waterTint(x:Float,d:Float):Int {
        val i=inner(x,d)
        if(i>=.035f||x>36f)return 0x4c91b1
        val bay=max(0f,1f-max(0f,x-17f)/20f)
        return if(i>-.10f&&bay>.26f)0x82bcbb else if(bay>.36f)0x62a7b2 else 0x579caf
    }
}
