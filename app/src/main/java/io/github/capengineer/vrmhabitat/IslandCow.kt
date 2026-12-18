package io.github.capengineer.vrmhabitat

import kotlin.math.*

internal object IslandCow {
    // Garden's west meadow: stay west of the fields, pond and both waterways.
    // Local bounds are shared by rendering, navigation and location indicators.
    const val LEFT=-9.40f
    const val RIGHT=-3.75f
    const val FRONT=8.65f
    const val BACK=13.65f
    const val GATE=-6.05f
    const val HALF_GAP=.43f
    const val PARTITION=11.63f
    const val TROUGH_X=-5.05f
    const val TROUGH_D=9.14f
    const val TROUGH_WIDTH=.48f
    const val TROUGH_DEPTH=.27f
    const val MAX_VISITS=4
    val workerSpot get()=RoomPoint(GATE,FRONT-.84f)
    data class Animal(val species:String,val position:Point,val yaw:Float,val walk:Float)
    fun journeyFeed(s:State)=s.copy(feedVisits=(s.feedVisits+1).coerceAtMost(MAX_VISITS))
    fun herdSize(visits:Int)=1+(if(visits>=2)1 else 0)+(if(visits>=4)1 else 0)
    fun henCount(visits:Int)=when{visits>=4->4;visits>=2->3;visits>=1->2;else->0}
    private val cattlePads=listOf(Point(-8.20f,10.21f),Point(-4.56f,10.52f))
    private val chickenPads=listOf(Point(-8.19f,12.30f),Point(-6.88f,13.06f),
        Point(-5.68f,12.35f),Point(-4.61f,13.01f))
    /** Stable identity + bounded roaming per slot; no random walk can cross a divider or an open gate. */
    fun animals(visits:Int,time:Float):List<Animal>{
        val seconds=if(time.isFinite())time.toDouble() else 0.0
        fun roam(slot:Point,i:Int,hen:Boolean):Animal{
            val step=if(hen)4.1 else 8.3
            val phase=((seconds/step)+i*.37).rem(2.0)*PI
            val at=Point(slot.x+sin(phase).toFloat()*(if(hen).30f else .36f),
                slot.d+cos(phase).toFloat()*(if(hen).26f else .31f))
            val yaw=(atan2(cos(phase),-sin(phase))*180.0/PI).toFloat()
            return Animal(if(hen)"hen" else "block_cow",at,yaw,(.22f+.78f*abs(cos(phase).toFloat())).coerceAtMost(1f))
        }
        return cattlePads.take(herdSize(visits)-1).mapIndexed{i,p->roam(p,i,false)}+
            chickenPads.take(henCount(visits)).mapIndexed{i,p->roam(p,i+2,true)}
    }
    const val COW_RADIUS=.235f
    const val FEED_D=FRONT+.86f
    enum class Fence { SOUND, CRACKED, HOLE, PATCHED }
    enum class Phase(val ms:Long,val fence:Fence) {
        GRAZE(6200,Fence.SOUND), BUMP(2400,Fence.SOUND), CRACK(2100,Fence.CRACKED), OPEN(1050,Fence.HOLE),
        EXIT(3400,Fence.HOLE), OUTSIDE(6500,Fence.HOLE), RETURN(3500,Fence.HOLE),
        EAT(3700,Fence.HOLE), REPAIR(2900,Fence.PATCHED), WILD_WAIT(1,Fence.HOLE)
    }
    data class Point(val x:Float,val d:Float)
    data class State(val phase:Phase=Phase.GRAZE,val elapsedMs:Long=0,val completed:Int=0,val feedQueued:Boolean=false,val feedVisits:Int=0)
    data class Frame(val position:Point,val yaw:Float,val walk:Float,val eat:Float,
                     val fence:Fence,val feed:Boolean,val phase:Phase,val bump:Float=0f,val feedVisits:Int=0)
    private val home=Point(GATE,FEED_D)
    private val near=Point(GATE,FRONT+.34f)
    private val out=Point(GATE,FRONT-.64f)
    fun advance(s:State,deltaMs:Long,visible:Boolean,offerFeed:Boolean=false,repair:Boolean=false,autoCare:Boolean=true,letStray:Boolean=true):State {
        if(!visible||deltaMs<=0)return s
        val phase=s.phase
        if(phase==Phase.WILD_WAIT)return if(offerFeed)s.copy(phase=Phase.RETURN,elapsedMs=0,feedQueued=false)else s
        val elapsed=s.elapsedMs.coerceIn(0,phase.ms-1)+deltaMs.coerceAtMost(180)
        if(phase==Phase.OUTSIDE){
            val queued=s.feedQueued||offerFeed
            if(queued&&elapsed>=4900)return s.copy(phase=Phase.RETURN,elapsedMs=0,feedQueued=false)
            if(autoCare&&elapsed>=phase.ms){
                // First visit demonstrates automatic care. Every third visit
                // thereafter, the same individual stays at the outside waypoint.
                val keepOutside=letStray&&s.completed%3==1
                return s.copy(phase=if(keepOutside)Phase.WILD_WAIT else Phase.RETURN,elapsedMs=0,feedQueued=false)
            }
            return s.copy(elapsedMs=elapsed.coerceAtMost(phase.ms-1),feedQueued=queued)
        }
        if(phase==Phase.EAT&&!autoCare&&!repair)return s.copy(elapsedMs=elapsed.coerceAtMost(phase.ms-1))
        if(elapsed<phase.ms)return s.copy(elapsedMs=elapsed)
        if(phase==Phase.REPAIR)return State(completed=if(s.completed<Int.MAX_VALUE)s.completed+1 else s.completed,feedVisits=s.feedVisits)
        return s.copy(phase=Phase.entries[phase.ordinal+1],elapsedMs=0,feedQueued=false)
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
        return Frame(p,y,w,eat,s.phase.fence,s.phase==Phase.RETURN||s.phase==Phase.EAT,s.phase,bump,s.feedVisits)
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
           segmentHit(p,LEFT,BACK,RIGHT,BACK,r)||
           segmentHit(p,LEFT,PARTITION,RIGHT,PARTITION,r))return true
        if(abs(p.x-TROUGH_X)<TROUGH_WIDTH*.5f+r&&abs(p.d-TROUGH_D)<TROUGH_DEPTH*.5f+r)return true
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
    fun encode(s:State)=listOf("2",s.phase.name,s.elapsedMs.toString(),s.completed.toString(),if(s.feedQueued)"Y" else "N",s.feedVisits.toString()).joinToString(":")
    fun decode(raw:String?):State {
        if(raw==null||raw.length>88)return State()
        val p=raw.split(':');if(!((p.size==5&&p[0]=="1")||(p.size==6&&p[0]=="2")))return State()
        val phase=Phase.entries.firstOrNull{it.name==p[1]}?:return State()
        val elapsed=p[2].toLongOrNull()?.takeIf{it in 0 until phase.ms}?:return State()
        val count=p[3].toIntOrNull()?.takeIf{it>=0}?:return State()
        val queued=when(p[4]){"Y"->true;"N"->false;else->return State()}
        if(queued&&phase!=Phase.OUTSIDE)return State()
        val visits=if(p[0]=="1")0 else p[5].toIntOrNull()?.takeIf{it in 0..MAX_VISITS}?:return State()
        return State(phase,elapsed,count,queued,visits)
    }
    @Synchronized fun saveIfCurrent(expected:State,next:State,read:()->String?,write:(String)->Boolean):Boolean =
        decode(read())==expected&&write(encode(next))
}

