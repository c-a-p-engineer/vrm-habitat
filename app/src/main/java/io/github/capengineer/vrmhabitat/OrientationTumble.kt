package io.github.capengineer.vrmhabitat

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

/** One roll when display rotation, resizing and optional physical tilt report the same turn. */
internal class OrientationTumble {
    data class Frame(val radians:Float=0f,val slide:Float=0f,val hop:Float=0f)
    private var previous:Int?=null
    private var previousWide:Boolean?=null
    private var reactedAt=Long.MIN_VALUE
    private var source=Source.DISPLAY
    private enum class Source{DISPLAY,SURFACE,PHYSICAL}
    private var started:Long?=null
    private var direction=1
    fun observe(quarterTurns:Int,now:Long,visible:Boolean){
        if(quarterTurns !in 0..3)return
        val old=previous
        previous=quarterTurns
        if(!visible){started=null;return}
        if(old==null||old==quarterTurns)return
        val delta=(quarterTurns-old+4)%4
        turn(if(delta==3||(delta==2&&quarterTurns<old)) -1 else 1,now,Source.DISPLAY)
    }
    fun surface(width:Int,height:Int,now:Long,visible:Boolean){
        // Avoid false triggers when resize notifications pass through roughly square sizes.
        val wide=when{
            width<=0||height<=0->return
            width.toFloat()/height>1.12f->true
            height.toFloat()/width>1.12f->false
            else->return
        }
        val old=previousWide;previousWide=wide
        if(visible&&old!=null&&old!=wide)turn(if(wide)1 else -1,now,Source.SURFACE)
    }
    fun physical(direction:Int,now:Long,visible:Boolean){
        if(visible&&(direction==-1||direction==1))turn(direction,now,Source.PHYSICAL)
    }
    private fun turn(side:Int,now:Long,origin:Source){
        if(reactedAt!=Long.MIN_VALUE){
            val age=now-reactedAt
            if(age<820L || (source!=origin&&age<1150L)){
                // The directional report from the actual display beats a resize
                // guess, but only while the motion is still nearly at rest.
                if(origin==Source.DISPLAY&&source==Source.SURFACE&&age<=110L){
                    direction=side;source=origin
                }
                return
            }
        }
        direction=side;started=now;reactedAt=now;source=origin
    }
    fun clear(){started=null;reactedAt=Long.MIN_VALUE}
    fun at(now:Long,subtle:Boolean=false):Frame{
        val start=started?:return Frame()
        val t=((now-start)/820f).coerceIn(0f,1f)
        if(t>=1f){started=null;return Frame()}
        val ease=t*t*(3f-2f*t)
        val arc=sin(PI.toFloat()*t)
        if(subtle)return Frame(radians=direction*.16f*arc)
        val roll=ease*(2*PI.toFloat())
        return Frame(direction*roll,-direction*.18f*arc,.05f*arc+.49f*abs(sin(roll*.5f)))
    }
}
