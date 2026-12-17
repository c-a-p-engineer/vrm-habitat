package io.github.capengineer.vrmhabitat

import kotlin.math.*

internal object IslandCow {
    const val LEFT=.72f
    const val RIGHT=2.18f
    const val FRONT=7.78f
    const val BACK=9.36f
    const val GATE=1.47f
    const val HALF_GAP=.38f
    const val COW_RADIUS=.235f
    const val FEED_D=8.68f
    enum class Fence { SOUND, CRACKED, HOLE, PATCHED }
    enum class Phase(val ms:Long,val fence:Fence) {
        GRAZE(6200,Fence.SOUND), BUMP(2400,Fence.SOUND), CRACK(2100,Fence.CRACKED), OPEN(1050,Fence.HOLE),
        EXIT(3400,Fence.HOLE), OUTSIDE(6500,Fence.HOLE), RETURN(3500,Fence.HOLE),
        EAT(3700,Fence.HOLE), REPAIR(2900,Fence.PATCHED), WILD_WAIT(1,Fence.HOLE)
    }
    data class Point(val x:Float,val d:Float)
    data class State(val phase:Phase=Phase.GRAZE,val elapsedMs:Long=0,val completed:Int=0,val feedQueued:Boolean=false)
    data class Frame(val position:Point,val yaw:Float,val walk:Float,val eat:Float,
                     val fence:Fence,val feed:Boolean,val phase:Phase,val bump:Float=0f)
    private val home=Point(GATE,FEED_D)
    private val near=Point(GATE,FRONT+.34f)
    private val out=Point(GATE,7.14f)
    fun advance(s:State,deltaMs:Long,visible:Boolean,offerFeed:Boolean=false,repair:Boolean=false,autoCare:Boolean=true,letStray:Boolean=true):State {
        if(!visible||deltaMs<=0)return s
        val phase=s.phase
        if(phase==Phase.WILD_WAIT)return if(offerFeed)State(Phase.RETURN,0,s.completed)else s
        val elapsed=s.elapsedMs.coerceIn(0,phase.ms-1)+deltaMs.coerceAtMost(180)
        if(phase==Phase.OUTSIDE){
            val queued=s.feedQueued||offerFeed
            if(queued&&elapsed>=4900)return State(Phase.RETURN,0,s.completed)
            if(autoCare&&elapsed>=phase.ms){
                // First visit demonstrates automatic care. Every third visit
                // thereafter, the same individual stays at the outside waypoint.
                val keepOutside=letStray&&s.completed%3==1
                return State(if(keepOutside)Phase.WILD_WAIT else Phase.RETURN,0,s.completed)
            }
            return s.copy(elapsedMs=elapsed.coerceAtMost(phase.ms-1),feedQueued=queued)
        }
        if(phase==Phase.EAT&&!autoCare&&!repair)return s.copy(elapsedMs=elapsed.coerceAtMost(phase.ms-1))
        if(elapsed<phase.ms)return s.copy(elapsedMs=elapsed)
        if(phase==Phase.REPAIR)return State(completed=if(s.completed<Int.MAX_VALUE)s.completed+1 else s.completed)
        return State(Phase.entries[phase.ordinal+1],0,s.completed)
    }
    fun canRescue(s:State)=s.phase==Phase.WILD_WAIT||s.phase==Phase.OUTSIDE
    private fun smooth(t:Float):Float{val x=t.coerceIn(0f,1f);return x*x*(3f-2f*x)}
    private fun move(a:Point,b:Point,t:Float)=smooth(t).let{Point(a.x+(b.x-a.x)*it,a.d+(b.d-a.d)*it)}
    private fun walk(t:Float)=min(smooth(t*8f),smooth((1f-t)*8f))
    fun frame(s:State):Frame {
        val t=(s.elapsedMs.toFloat()/s.phase.ms).coerceIn(0f,1f)
        val awake=if(s.phase==Phase.BUMP)(t/.66f).coerceAtMost(1f) else t
        val (p,y,w)=when(s.phase){
            Phase.GRAZE -> Triple(home.copy(x=home.x+sin(t*2f*PI.toFloat())*.065f),0f,0f)
            Phase.BUMP -> Triple(move(home,near,awake),0f,walk(awake))
            Phase.CRACK,Phase.OPEN -> Triple(near,0f,0f)
            Phase.EXIT -> Triple(move(near,out,t),0f,walk(t))
            Phase.OUTSIDE -> {
                val a=(s.elapsedMs/4900f).coerceIn(0f,1f)
                val x=.19f*sin(a*PI.toFloat()).pow(2)
                val d=.15f*sin(a*PI.toFloat()).pow(2)
                Triple(Point(out.x+x,out.d-d),if(a<.5f)36f*smooth(a*8f) else 36f+144f*smooth((a-.5f)*2f),walk(a)*.62f)
            }
            Phase.WILD_WAIT -> Triple(out,180f,0f)
            Phase.RETURN -> Triple(move(out,home,t),180f,walk(t))
            Phase.EAT -> Triple(home,180f,0f)
            Phase.REPAIR -> Triple(home,180f*(1f-smooth(t/.7f)),0f)
        }
        val eat=if(s.phase==Phase.EAT) smooth(t*7f)*(1f-smooth((t-.86f)*8f)) else 0f
        val bump=if(s.phase==Phase.BUMP)sin(((t-.66f)/.34f).coerceIn(0f,1f)*PI.toFloat()).coerceAtLeast(0f) else 0f
        return Frame(p,y,w,eat,s.phase.fence,s.phase==Phase.RETURN||s.phase==Phase.EAT,s.phase,bump)
    }
    private fun segmentHit(p:Point,ax:Float,ad:Float,bx:Float,bd:Float,r:Float):Boolean {
        val dx=bx-ax;val dd=bd-ad
        val t=(((p.x-ax)*dx+(p.d-ad)*dd)/(dx*dx+dd*dd)).coerceIn(0f,1f)
        val x=p.x-ax-dx*t;val d=p.d-ad-dd*t
        return x*x+d*d<r*r
    }
    fun blocks(p:Point,fence:Fence,radius:Float=COW_RADIUS):Boolean {
        if(!p.x.isFinite()||!p.d.isFinite()||!radius.isFinite()||radius<0f)return true
        val r=radius+.035f
        if(segmentHit(p,LEFT,FRONT,LEFT,BACK,r)||segmentHit(p,RIGHT,FRONT,RIGHT,BACK,r)||
           segmentHit(p,LEFT,BACK,RIGHT,BACK,r))return true
        if(fence!=Fence.HOLE)return segmentHit(p,LEFT,FRONT,RIGHT,FRONT,r)
        return segmentHit(p,LEFT,FRONT,GATE-HALF_GAP,FRONT,r)||segmentHit(p,GATE+HALF_GAP,FRONT,RIGHT,FRONT,r)
    }
    fun sweep(from:Point,toward:Point,fence:Fence,radius:Float,cow:Point?=null):Point {
        if(!from.x.isFinite()||!from.d.isFinite()||!toward.x.isFinite()||!toward.d.isFinite()||
           !radius.isFinite()||radius<0f)return from
        val dx=toward.x-from.x;val dd=toward.d-from.d;val dist=hypot(dx,dd)
        if(!dist.isFinite()||dist>8f)return from
        val steps=ceil(dist/.035f).toInt().coerceIn(1,229)
        fun denied(p:Point)=blocks(p,fence,radius)||(cow!=null&&hypot(p.x-cow.x,p.d-cow.d)<COW_RADIUS+radius)
        if(denied(from))return from
        var safe=from
        for(i in 1..steps){val t=i.toFloat()/steps;val p=Point(from.x+dx*t,from.d+dd*t)
            if(denied(p))break
            safe=p
        }
        return safe
    }
    fun encode(s:State)=listOf("1",s.phase.name,s.elapsedMs.toString(),s.completed.toString(),if(s.feedQueued)"Y" else "N").joinToString(":")
    fun decode(raw:String?):State {
        if(raw==null||raw.length>88)return State()
        val p=raw.split(':');if(p.size!=5||p[0]!="1")return State()
        val phase=Phase.entries.firstOrNull{it.name==p[1]}?:return State()
        val elapsed=p[2].toLongOrNull()?.takeIf{it in 0 until phase.ms}?:return State()
        val count=p[3].toIntOrNull()?.takeIf{it>=0}?:return State()
        val queued=when(p[4]){"Y"->true;"N"->false;else->return State()}
        if(queued&&phase!=Phase.OUTSIDE)return State()
        return State(phase,elapsed,count,queued)
    }
    @Synchronized fun saveIfCurrent(expected:State,next:State,read:()->String?,write:(String)->Boolean):Boolean =
        decode(read())==expected&&write(encode(next))
}

