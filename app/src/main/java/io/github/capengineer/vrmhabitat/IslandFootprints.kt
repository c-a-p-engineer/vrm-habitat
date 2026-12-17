package io.github.capengineer.vrmhabitat

import kotlin.math.*

/** Transient, motion-driven footfalls. No writes to game state. */
internal object IslandFootprints {
    const val MAX_MARKS=16
    private val pi=PI.toFloat()
    private val cycle=2f*pi
    data class Mark(val x:Float,val d:Float,val yaw:Float,val color:Int,val left:Boolean,val alpha:Float)
    class Trail {
        private data class Stamp(val x:Float,val d:Float,val yaw:Float,val color:Int,val left:Boolean,var life:Float=1f)
        private val stamps=ArrayDeque<Stamp>(MAX_MARKS)
        private var previousPhase:Float?=null
        fun clear(){stamps.clear();previousPhase=null}
        fun update(dt:Float,rain:Float,from:RoomPoint,to:RoomPoint,phase:Float,
                   walking:Boolean,terrainTone:Int):List<Mark> {
            val time=dt.takeIf{it.isFinite()}?.coerceIn(0f,.22f)?:0f
            val wet=rain.takeIf{it.isFinite()}?.coerceIn(0f,1f)?:0f
            for(s in stamps)s.life-=time*(1f+wet*2.4f)/11f
            while(stamps.firstOrNull()?.life?.let{it<=0f}==true)stamps.removeFirst()
            if(walking&&phase.isFinite()){
                val p=(phase%cycle+cycle)%cycle
                val old=previousPhase
                val dx=to.x-from.x;val dd=to.d-from.d
                val distance=hypot(dx,dd)
                if(old!=null&&distance in .002f..0.8f){
                    val delta=(p-old+cycle)%cycle
                    if(delta>0f&&delta<=pi){
                        val left=old<pi&&old+delta>=pi
                        val right=old+delta>=cycle
                        if(left||right){
                            val q=(((if(left)pi else cycle)-old)/delta).coerceIn(0f,1f)
                            val sign=if(left)-1f else 1f
                            val yaw=atan2(dx,-dd)
                            val x=from.x+dx*q+cos(yaw)*.081f*sign+sin(yaw)*.13f
                            val d=from.d+dd*q+sin(yaw)*.081f*sign-cos(yaw)*.13f
                            if(stamps.size==MAX_MARKS)stamps.removeFirst()
                            stamps.addLast(Stamp(x,d,yaw,terrainTone,left))
                        }
                    }
                }
                previousPhase=p
            }else previousPhase=null
            return stamps.map{s->Mark(s.x,s.d,s.yaw,s.color,s.left,.47f*s.life*s.life)}
        }
    }
}
