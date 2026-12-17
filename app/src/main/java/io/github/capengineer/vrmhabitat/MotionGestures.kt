package io.github.capengineer.vrmhabitat

import kotlin.math.abs
import kotlin.math.sqrt

/** Pure accelerometer classifier. Timestamps use the sensor's monotonic clock. */
internal class MotionGestures {
    data class Result(val turn:Int=0,val shake:Boolean=false)
    private var gravity:FloatArray?=null
    private var last=Long.MIN_VALUE
    private var lastShake=Long.MIN_VALUE
    private var impulseAt=Long.MIN_VALUE
    private var impulse=FloatArray(3)
    private var candidate=-1
    private var candidateAt=0L
    private var stable=-1

    fun sample(x:Float,y:Float,z:Float,ms:Long):Result{
        if(!x.isFinite()||!y.isFinite()||!z.isFinite()||ms<0||ms<=last)return Result()
        val a=floatArrayOf(x,y,z)
        val g=gravity
        if(g==null||ms-last>450L){
            gravity=a;last=ms;candidate=-1;stable=-1;impulseAt=Long.MIN_VALUE
            return Result()
        }
        val alpha=((ms-last)/280f).coerceIn(.04f,.23f)
        last=ms
        val v=FloatArray(3){a[it]-g[it]}
        val force=sqrt(v[0]*v[0]+v[1]*v[1]+v[2]*v[2])
        val magnitude=sqrt(x*x+y*y+z*z)
        val steady=magnitude in 7f..12.5f
        var shake=false
        if(!steady&&force>=12.5f&&(lastShake==Long.MIN_VALUE||ms-lastShake>=4200L)){
            if(impulseAt==Long.MIN_VALUE||ms-impulseAt>330L){
                impulse=v;impulseAt=ms
            }else if(ms-impulseAt>=55L && (v[0]*impulse[0]+v[1]*impulse[1]+v[2]*impulse[2]) < -100f){
                shake=true;lastShake=ms;impulseAt=Long.MIN_VALUE
            }
        }
        // A strong impulse isn't gravity. Hold the filter during the shake so
        // that it can't also become a false landscape or portrait event.
        if(!steady){candidate=-1;return Result(shake=shake)}
        for(i in 0..2)g[i]+=alpha*v[i]
        val axis=if(abs(g[0])>=abs(g[1]))0 else 1
        val dominant=abs(g[axis]);val other=abs(g[1-axis])
        if(dominant<6.5f||abs(g[2])>7.5f||dominant-other<2.8f){
            candidate=-1
            return Result(shake=shake)
        }
        val next=if(axis==1){if(g[1]>=0)0 else 2}else{if(g[0]>=0)1 else 3}
        if(candidate!=next){candidate=next;candidateAt=ms;return Result(shake=shake)}
        if(stable!=next&&ms-candidateAt>=300L){
            val old=stable
            stable=next
            if(old>=0){
                val delta=(next-old+4)%4
                return Result(if(delta==3||(delta==2&&next<old))-1 else 1,shake)
            }
        }
        return Result(shake=shake)
    }
}
