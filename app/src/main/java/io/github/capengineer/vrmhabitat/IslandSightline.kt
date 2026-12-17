package io.github.capengineer.vrmhabitat

import kotlin.math.ceil
import kotlin.math.exp
import kotlin.math.hypot

/** Terrain-only sight-line from the actual camera eye to the resident's torso. */
internal class IslandSightline {
    data class Point(val x:Float,val y:Float,val d:Float) {
        fun finite()=x.isFinite()&&y.isFinite()&&d.isFinite()
    }
    private var lift=0f
    private var last=Float.NaN
    fun reset(){lift=0f;last=Float.NaN}
    fun advance(time:Float,eye:Point,torso:Point,height:(Float,Float)->Float):Float {
        val needed=requiredLift(eye,torso,height)
        val dt=if(time.isFinite()&&last.isFinite()&&time>=last)(time-last).coerceAtMost(.12f) else 0f
        last=time
        if(needed>lift)lift=needed // Never ease into an obstruction. Let go softly instead.
        else lift=needed+(lift-needed)*exp(-2.9f*dt)
        if(lift<.004f)lift=0f
        return lift
    }
    companion object {
        const val MAX_LIFT=1.30f
        private const val MARGIN=.088f
        fun requiredLift(eye:Point,torso:Point,height:(Float,Float)->Float):Float {
            if(!eye.finite()||!torso.finite())return 0f
            val distance=hypot(eye.x-torso.x,eye.d-torso.d)
            if(distance<.001f)return 0f
            val n=ceil(distance/.117f).toInt().coerceIn(16,200)
            var raise=0f
            for(i in 1 until n){
                val q=i.toFloat()/n
                if(q>.96f)break
                val x=eye.x+(torso.x-eye.x)*q
                val d=eye.d+(torso.d-eye.d)*q
                val y=eye.y+(torso.y-eye.y)*q
                val h=height(x,d)
                if(h.isFinite()&&h>.002f)raise=maxOf(raise,(h+MARGIN-y)/(1f-q))
            }
            return raise.coerceIn(0f,MAX_LIFT)
        }
    }
}
