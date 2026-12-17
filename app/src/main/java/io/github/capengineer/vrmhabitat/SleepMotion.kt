package io.github.capengineer.vrmhabitat

import kotlin.math.PI
import kotlin.math.sin
internal data class SleepPose(val turn:Float=0f,val foot:Float=0f,val wobble:Float=0f)
internal object SleepMotion {
    fun sample(seconds:Float,hasLegs:Boolean):SleepPose {
        if(!seconds.isFinite()||seconds<3f)return SleepPose()
        val t=seconds%29f
        val twitch=if(t in 5.8f..6.16f)sin(PI.toFloat()*(t-5.8f)/.36f) else 0f
        val roll=if(t in 11.8f..14.6f)sin(PI.toFloat()*(t-11.8f)/2.8f) else 0f
        val sign=if((seconds/29f).toInt()%2==0)1f else -1f
        return if(hasLegs)SleepPose(sign*roll*5.5f,twitch*8f)
        else SleepPose(sign*roll*2f,0f,.018f*twitch+.008f*roll)
    }
}
