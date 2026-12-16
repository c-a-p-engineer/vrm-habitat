package io.github.capengineer.vrmhabitat

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** Visual reaction to Android display rotation, never to accelerometer readings. */
internal class OrientationTumble {
    data class Frame(val radians:Float=0f,val slide:Float=0f,val hop:Float=0f)
    private var previous:Int?=null
    private var started:Long?=null
    private var direction=1
    fun observe(quarterTurns:Int,now:Long,visible:Boolean){
        if(quarterTurns !in 0..3)return
        val old=previous
        previous=quarterTurns
        if(!visible){started=null;return}
        if(old==null||old==quarterTurns)return
        val delta=(quarterTurns-old+4)%4
        direction=if(delta==3||(delta==2&&quarterTurns<old)) -1 else 1
        started=now
    }
    fun clear(){started=null}
    fun at(now:Long):Frame{
        val start=started?:return Frame()
        val t=((now-start)/820f).coerceIn(0f,1f)
        if(t>=1f){started=null;return Frame()}
        val ease=t*t*(3f-2f*t)
        val arc=sin(PI.toFloat()*t)
        val roll=ease*(2*PI.toFloat())
        return Frame(direction*roll,-direction*.18f*arc,.05f*arc+.49f*abs(sin(roll*.5f)))
    }
}
