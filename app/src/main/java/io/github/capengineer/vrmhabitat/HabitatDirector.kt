package io.github.capengineer.vrmhabitat

import kotlin.math.*
import kotlin.random.Random

/** A single local, bounded action scheduler. Time advances only while rendering. */
data class HabitatFrame(val action:Action,val time:Float,val pose:Pose)
class HabitatDirector(seed:Long=0L){
    private val random=Random(seed)
    private val choices=listOf(Action.IDLE,Action.WANDER,Action.EXPLORE,Action.EXPLORE,Action.APPROACH,
        Action.PEEK,Action.KNOCK,Action.PRESS,Action.ESCAPE,Action.DANCE,Action.JUMP,Action.SLEEP,Action.STRETCH,Action.CHEER,Action.SPIN)
    private val quietChoices=listOf(Action.IDLE,Action.WANDER,Action.LOOK,Action.SLEEP)
    private var wasQuiet=false
    private var chosen=Action.IDLE
    private var forced=Action.AUTO
    private var elapsed=0f
    private var duration=2f
    private var direction=1f
    private var targetX=.5f
    private var targetY=.5f
    private var attention=0f
    private var pendingLook=false
    private var touchAge=10f
    private var previous=Pose(0f,0f,0f,1f)
    private var last=previous
    fun isAutomatic()=forced==Action.AUTO
    fun select(action:Action){
        if(forced==action && action!=Action.GLASS_CRASH)return
        forced=action
        pendingLook=false
        start(if(action==Action.AUTO)Action.IDLE else action)
    }
    fun point(x:Float,y:Float){
        targetX=ModelLayout.safe(x,0f,1f,.5f);targetY=ModelLayout.safe(y,0f,1f,.5f)
        attention=3.5f
    }
    fun tap(x:Float,y:Float){
        point(x,y);touchAge=0f
        // Never interrupt an intentional off-screen exit; finish returning first.
        if(forced==Action.AUTO){
            if(chosen==Action.PEEK||chosen==Action.ESCAPE)pendingLook=true
            else start(Action.LOOK)
        }
    }
    private fun start(a:Action){
        previous=last;chosen=a;elapsed=0f
        direction=if(random.nextBoolean())1f else -1f
        duration=when(a){
            Action.EXPLORE->9f
            Action.APPROACH->7f
            Action.PEEK->8f
            Action.ESCAPE->8f
            Action.PRESS,Action.KNOCK->6f
            Action.GLASS_CRASH->5.2f
            Action.LOOK->4f
            Action.SLEEP->10f
            else->5f+random.nextFloat()*3f
        }
    }
    fun advance(seconds:Float,quiet:Boolean=false):HabitatFrame{
        if(quiet&&!wasQuiet&&forced==Action.AUTO)start(Action.IDLE)
        wasQuiet=quiet
        val dt=ModelLayout.safe(seconds,0f,.25f,0f)
        elapsed+=dt;attention=(attention-dt).coerceAtLeast(0f);touchAge+=dt
        if(elapsed>=duration){
            val next=if(forced==Action.GLASS_CRASH){forced=Action.AUTO;Action.IDLE}
                else if(forced!=Action.AUTO)forced else if(pendingLook){pendingLook=false;Action.LOOK}
                else (if(quiet)quietChoices else choices).filter{it!=chosen}.let{it[random.nextInt(it.size)]}
            start(next)
        }
        val q=elapsed/duration
        val p=clip(chosen,q,elapsed,direction)
        val blend=smooth((elapsed/.45f).coerceIn(0f,1f))
        val look=smooth((attention/.65f).coerceIn(0f,1f))
        val toward=(targetX-.5f)*2f
        val desired=p.copy(
            gazeYaw=(p.gazeYaw+toward*30f*look).coerceIn(-38f,38f),
            gazePitch=(p.gazePitch+(targetY-.5f)*44f*look).coerceIn(-28f,28f),
            yaw=if(chosen==Action.LOOK) toward*.45f else p.yaw,
            jump=max(p.jump,if(touchAge<1.2f&&forced!=Action.AUTO&&forced!=Action.GLASS_CRASH&&forced!=Action.PRESS)sin(touchAge*PI.toFloat()/1.2f)*.14f else 0f))
        // Blend spatial transforms rather than teleporting at action changes.
        last=mix(previous,desired,blend)
        return HabitatFrame(chosen,elapsed,last)
    }
    companion object{
        private fun smooth(x:Float):Float{val t=x.coerceIn(0f,1f);return t*t*(3f-2f*t)}
        private fun window(q:Float,start:Float,end:Float)=smooth((q-start)/(end-start))
        private fun bump(q:Float,inEnd:Float,outStart:Float)=window(q,0f,inEnd)*(1f-window(q,outStart,1f))
        private fun lerp(a:Float,b:Float,t:Float)=a+(b-a)*t
        private fun mix(a:Pose,b:Pose,t:Float)=Pose(
            lerp(a.x,b.x,t),lerp(a.yaw,b.yaw,t),lerp(a.jump,b.jump,t),lerp(a.squash,b.squash,t),
            lerp(a.roll,b.roll,t),lerp(a.wide,b.wide,t),lerp(a.depth,b.depth,t),lerp(a.edge,b.edge,t),
            lerp(a.lift,b.lift,t),lerp(a.gazeYaw,b.gazeYaw,t),lerp(a.gazePitch,b.gazePitch,t),
            lerp(a.contact,b.contact,t),lerp(a.blend,b.blend,t))
        /** Positive depth approaches the camera; negative depth recedes. */
        fun clip(a:Action,progress:Float,t:Float,side:Float):Pose{
            val q=progress.coerceIn(0f,1f)
            val s=if(side<0f)-1f else 1f
            val e=bump(q,.19f,.79f)
            val walk=abs(sin(t*6f))*.022f*e
            val p=when(a){
                Action.EXPLORE->Pose(s*.24f*sin(q*PI.toFloat())*e, s*1.15f*e,walk,1f,depth=-.86f*bump(q,.36f,.67f))
                Action.APPROACH->Pose(0f,0f,walk,1f,roll=.08f*sin(t*1.5f)*e,depth=.95f*bump(q,.32f,.70f),gazePitch=-7f*e)
                Action.PEEK->{
                    val leave=window(q,0f,.24f)
                    val peek=.34f*bump((q-.23f)/.50f,.34f,.68f)
                    val back=1f-window(q,.77f,1f)
                    Pose(0f,-s*.45f*e,walk,1f,roll=-s*.16f*e,depth=.12f*e,edge=s*(leave-peek).coerceIn(0f,1f)*back,gazeYaw=-s*12f*e)
                }
                Action.ESCAPE->Pose(0f,s*.65f*e,walk,1f,roll=-s*.10f*e,edge=s*.68f*e,
                    lift=.30f*bump(q,.45f,.65f),contact=.30f*e*abs(sin(t*8f)))
                Action.KNOCK->Pose(0f,0f,0f,1f,depth=.72f*bump(q,.25f,.75f),
                    contact=bump(q,.30f,.67f)*max(0f,sin(t*8f)).pow(5))
                Action.PRESS->{
                    val press=window(q,.29f,.40f)*(1f-window(q,.65f,.82f))
                    val approach=window(q,.04f,.32f)*(1f-window(q,.72f,.97f))
                    Pose(0f,0f,walk*(1f-press),1f-.065f*press,depth=.86f*approach,wide=1f+.10f*press,
                        contact=.94f*press,gazePitch=-3f*press)
                }
                Action.GLASS_CRASH->{
                    val run=window(q,0f,.08f)*(1f-window(q,.30f,.37f))
                    val approach=window(q,.025f,.32f)*(1f-window(q,.39f,.78f))
                    val impact=window(q,.35f,.38f)*(1f-window(q,.53f,.78f))
                    val recoil=window(q,.36f,.44f)*(1f-window(q,.45f,.72f))
                    val flash=window(q,.35f,.377f)*(1f-window(q,.39f,.45f))
                    Pose(0f,0f,abs(sin(t*22f))*.048f*run+.055f*recoil,
                        1f-.10f*flash,roll=s*.11f*recoil,wide=1f+.12f*flash,
                        depth=.90f*approach-.20f*recoil,contact=impact)
                }
                Action.LOOK->Pose(0f,0f,0f,1f,roll=.12f*sin(t*1.8f)*e,depth=.27f*e)
                else->{
                    val b=Behavior.pose(t,10f,a)
                    b.copy(x=b.x*e,yaw=if(a==Action.SPIN)2f*PI.toFloat()*smooth(q) else b.yaw*e,
                        jump=b.jump*e,squash=lerp(1f,b.squash,e),roll=b.roll*e,wide=lerp(1f,b.wide,e))
                }
            }
            return p.copy(blend=e)
        }
    }
}

/** The camera uses a perspective projection at a neutral distance of 6 units. */
object HabitatSpace{
    fun perspectiveScale(depth:Float):Float{
        val d=ModelLayout.safe(depth,-1f,1f,0f)
        return if(d>=0f)1f+1.05f*d else 1f+.55f*d
    }
    fun footY(base:Float,depth:Float,lift:Float):Float{
        val d=ModelLayout.safe(depth,-1f,1f,0f)
        val neutral=ModelLayout.safe(base,.55f,.97f,.83f)
        val projected=if(d>=0f)neutral+.31f*d else neutral+(neutral-.49f)*d*.85f
        return projected-ModelLayout.safe(lift,0f,.4f,0f)
    }
    fun centerX(base:Float,edge:Float,projectedRadius:Float):Float{
        val e=ModelLayout.safe(edge,-1f,1f,0f)
        val r=ModelLayout.safe(projectedRadius,0f,3f,.3f)
        return base*(1f-abs(e))+sign(e)*abs(e)*(.58f+r)
    }
}
