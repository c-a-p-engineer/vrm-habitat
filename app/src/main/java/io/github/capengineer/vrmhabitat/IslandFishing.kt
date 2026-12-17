package io.github.capengineer.vrmhabitat

import kotlin.math.PI
import kotlin.math.sin

/** Timeline in normalized task time. All positions are in renderer-world axes (+Y is up). */
internal object IslandFishing {
    enum class Phase { WAIT, BITE, LIFT, HOLD, STOW, DONE, ESCAPE }

    data class Point(val x:Float,val y:Float,val z:Float) {
        fun mix(to:Point,t:Float)=Point(x+(to.x-x)*t,y+(to.y-y)*t,z+(to.z-z)*t)
        fun lift(dy:Float)=copy(y=y+dy)
    }

    data class Frame(val phase:Phase,val progress:Float,val rodPull:Float,val rodBend:Float,
        val floatDepth:Float,val ripple:Float) {
        val showBobber get()=phase==Phase.WAIT||phase==Phase.BITE
        val showRod get()=phase!=Phase.DONE
        fun bobber(water:Point)=water.lift(-floatDepth)
        /** rodPull goes toward/above the grip; rodBend deflects the top toward water. */
        fun rodTip(grip:Point,stillTip:Point):Point =
            stillTip.mix(grip,.18f*rodPull).lift(.16f*rodPull-.20f*rodBend)
        fun fishPosition(water:Point,hand:Point,basket:Point):Point?=when(phase){
            Phase.LIFT->arc(water.lift(-.04f),hand,progress,.48f)
            Phase.HOLD->hand
            Phase.STOW->arc(hand,basket,progress,.08f)
            Phase.ESCAPE->arc(water.lift(-.04f),water,progress,.42f)
            else->null
        }
        fun lineEnd(water:Point,hand:Point,basket:Point):Point?=when(phase){
            Phase.WAIT,Phase.BITE->bobber(water)
            Phase.DONE->null
            else->fishPosition(water,hand,basket)
        }
        fun linePoint(tip:Point,end:Point,t:Float):Point {
            val u=t.coerceIn(0f,1f)
            val slack=if(phase==Phase.WAIT).09f else if(phase==Phase.BITE).025f else .012f
            return tip.mix(end,u).lift(-sin(u*PI.toFloat())*slack)
        }
    }

    fun frame(elapsedMs:Long,durationMs:Long,escaped:Boolean=false):Frame {
        val t=(elapsedMs.coerceAtLeast(0).toDouble()/durationMs.coerceAtLeast(1)).coerceIn(0.0,1.0).toFloat()
        fun between(from:Float,to:Float)=((t-from)/(to-from)).coerceIn(0f,1f)
        return when{
            t<.36f->Frame(Phase.WAIT,between(0f,.36f),0f,0f,
                -.014f-.012f*sin(t*24f),.14f)
            t<.49f->{
                val p=smooth(between(.36f,.49f))
                Frame(Phase.BITE,p,0f,p,-.012f+.052f*p,p)
            }
            escaped&&t<.80f->{
                val p=between(.49f,.80f)
                val pull=sin(PI.toFloat()*p).coerceAtLeast(0f)
                Frame(Phase.ESCAPE,p,pull,1f-p,.04f*(1f-p),.85f*pull)
            }
            escaped->Frame(Phase.DONE,between(.80f,1f),0f,0f,0f,1f-between(.80f,1f))
            t<.72f->{
                val p=smooth(between(.49f,.72f))
                Frame(Phase.LIFT,p,p,1f-p,.04f*(1f-p),1f-p)
            }
            t<.89f->Frame(Phase.HOLD,between(.72f,.89f),1f,0f,0f,0f)
            t<.98f->{
                val p=smooth(between(.89f,.98f))
                Frame(Phase.STOW,p,1f-p,0f,0f,0f)
            }
            else->Frame(Phase.DONE,between(.98f,1f),0f,0f,0f,0f)
        }
    }

    private fun smooth(t:Float)=t*t*(3f-2f*t)
    private fun arc(from:Point,to:Point,t:Float,height:Float)=
        from.mix(to,t).lift(4f*t*(1f-t)*height)
}
