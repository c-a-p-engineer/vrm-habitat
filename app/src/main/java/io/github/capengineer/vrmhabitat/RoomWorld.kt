package io.github.capengineer.vrmhabitat
import kotlin.math.*
import kotlin.random.Random

enum class ToyKind(val size:Float){BLOCK(.24f),BALL(.28f),PLUSH(.38f),IMPORTED(.36f),CUPCAKE(.36f),DUCK(.34f),STAR(.38f),GIFT(.34f)}
enum class RoomTheme {
    ROSE, MINT, MOON;
    companion object { fun fromSaved(value:String?)=RoomTheme.entries.firstOrNull{it.name==value} ?: RoomTheme.ROSE }
}
data class RoomPoint(val x:Float,val d:Float)
data class RoomItem(val id:Long,val kind:ToyKind,val x:Float=0f,val d:Float=6f,val elevation:Float=0f,
    val rollDegrees:Float=0f,val rollAxisX:Float=1f,val rollAxisZ:Float=0f){
    fun point()=RoomPoint(x,d)
}
data class RoomFrame(val actor:RoomPoint,val items:List<RoomItem>,val held:Long?,val action:Action,val pose:Pose,val time:Float)
object RoomWorld{
    const val MAX_ITEMS=8
    private data class Obstacle(val left:Float,val right:Float,val near:Float,val far:Float)
    private val furniture=listOf(Obstacle(-1.85f,-.78f,7.6f,10.8f),Obstacle(.80f,1.85f,8.1f,10.8f))
    fun safeItem(i:RoomItem)=i.copy(x=ModelLayout.safe(i.x,-.65f,.65f,0f),d=ModelLayout.safe(i.d,4.5f,7.4f,6f),elevation=0f)
    private val rugRestSpots=listOf(RoomPoint(0f,6.1f),RoomPoint(.27f,6.1f),RoomPoint(-.27f,6.1f),
        RoomPoint(.16f,5.80f),RoomPoint(-.16f,5.80f),RoomPoint(.15f,6.38f),RoomPoint(-.15f,6.38f))
    fun restSpot(p:RoomPoint,radius:Float,items:List<RoomItem>):RoomPoint=
        rugRestSpots.filter { clear(it,radius,items) }.minByOrNull{dist(it,p)} ?: p
    fun toyRadius(kind:ToyKind)=kind.size * when(kind){
        ToyKind.IMPORTED -> .72f // normalized imported model may be wider than the sample ball
        ToyKind.BLOCK,ToyKind.GIFT -> .69f // include the diagonal corners
        else -> .56f
    }
    private fun dist(a:RoomPoint,b:RoomPoint)=hypot(a.x-b.x,a.d-b.d)
    private val directions=floatArrayOf(0f,PI.toFloat()/2,-PI.toFloat()/2,PI.toFloat(),
        PI.toFloat()/4,-PI.toFloat()/4,PI.toFloat()*3/4,-PI.toFloat()*3/4)
    fun clear(p:RoomPoint,radius:Float,items:List<RoomItem> = emptyList(),held:Long?=null):Boolean{
        val r=radius.coerceIn(.06f,.5f)
        return p.x in (-1.85f+r)..(1.85f-r)&&p.d in 3.15f..11.4f&&
            furniture.none{p.x>it.left-r&&p.x<it.right+r&&p.d>it.near-r&&p.d<it.far+r}&&
            items.none{it.id!=held&&dist(it.point(),p)< r+toyRadius(it.kind)+.025f}
    }
    fun spawn(p:RoomPoint,radius:Float,items:List<RoomItem>):RoomPoint{
        if(clear(p,radius,items))return p
        return (1..8).asSequence().flatMap { ring ->
            directions.asSequence().map { a ->
                val r=ring*.16f
                RoomPoint(p.x+r*sin(a),p.d+r*cos(a))
            }
        }.firstOrNull { clear(it,radius,items) } ?: p
    }
    fun standBeside(target:RoomItem,radius:Float,items:List<RoomItem>,held:Long?=null,from:RoomPoint?=null):RoomPoint?{
        val gap=(radius.coerceIn(.06f,.5f)+toyRadius(target.kind)+.072f).coerceAtLeast(.46f)
        val candidates=directions.asSequence().map { a ->
            RoomPoint(target.x+gap*sin(a),target.d+gap*cos(a))
        }.filter { clear(it,radius,items,held) }
        // Approach the near side first; a geometrically clear spot across the
        // target can otherwise force the walk straight through the toy itself.
        return if(from==null)candidates.firstOrNull() else candidates.minByOrNull{dist(from,it)}
    }
    fun putDown(actor:RoomPoint,avatarRadius:Float,item:RoomItem,items:List<RoomItem>):RoomPoint{
        val r=toyRadius(item.kind)
        val gap=avatarRadius.coerceIn(.06f,.5f)+r+.075f
        return directions.asSequence().map { a ->
            RoomPoint((actor.x-gap*sin(a)).coerceIn(-.65f,.65f),(actor.d-gap*cos(a)).coerceIn(4.5f,7.4f))
        }.firstOrNull {
            dist(it,actor)>=gap-.045f && clear(it,r,items,item.id)
        } ?: item.point()
    }
    fun move(from:RoomPoint,to:RoomPoint,maxStep:Float,radius:Float,items:List<RoomItem> = emptyList(),held:Long?=null):RoomPoint{
        val dx=to.x-from.x;val dz=to.d-from.d;val length=hypot(dx,dz)
        if(length<.0001f)return from
        val f=min(1f,maxStep.coerceAtLeast(0f)/length)
        val steps=ceil(length*f/.055f).toInt().coerceIn(1,128)
        var p=from
        repeat(steps){
            val x=RoomPoint(p.x+dx*f/steps,p.d);if(clear(x,radius,items,held))p=x
            val z=RoomPoint(p.x,p.d+dz*f/steps);if(clear(z,radius,items,held))p=z
        }
        return p
    }
}
/** Local toy state machine. User layout persists; simulated play is transient. */
class RoomPlay(seed:Long=0L){
    private val random=Random(seed)
    private var items=emptyList<RoomItem>()
    private var actor=RoomPoint(0f,6f)
    private var target:Long?=null
    private var support:Long?=null
    private var phase=0
    private var clock=0f
    private var cooldown=9f
    private var playTime=0f
    private var requested=false
    private var requestedToy:Long?=null
    private var ballPhase:BallPhase?=null
    private var ballDir=RoomPoint(0f,-1f)
    private var ballSpeed=0f
    private val gait=RoomGait()
    private val stagedActions=setOf(Action.PRESS,Action.KNOCK,Action.GLASS_CRASH,Action.SPIN,Action.DANCE,Action.JUMP,Action.CHEER)
    private val fastActions=setOf(Action.PRESS,Action.KNOCK,Action.PEEK,Action.ESCAPE)
    private enum class BallPhase { APPROACH, TOUCH, CHASE, WATCH, FINISH }
    fun replace(value:List<RoomItem>){
        items=value.take(RoomWorld.MAX_ITEMS).map(RoomWorld::safeItem)
        target=null;support=null;phase=0;ballPhase=null;requested=false;requestedToy=null;cooldown=6f;actor=RoomPoint(0f,6f)
    }
    fun placedItems():List<RoomItem> = items
    fun request(id:Long?=null){
        if(id!=null&&items.none{it.id==id})return
        requestedToy=id;requested=true;cooldown=0f
    }
    fun cancel(){target=null;support=null;phase=0;ballPhase=null;ballSpeed=0f;requested=false;requestedToy=null;cooldown=6f}
    private fun top(i:RoomItem)=items.none{it.id!=i.id&&abs(it.x-i.x)<.04f&&abs(it.d-i.d)<.04f&&it.elevation>i.elevation}
    fun advance(seconds:Float,base:HabitatFrame,auto:Boolean,desired:RoomPoint,radius:Float,quiet:Boolean=false):RoomFrame{
        val dt=ModelLayout.safe(seconds,0f,.25f,0f);cooldown-=dt
        val carried=target.takeIf { phase>=2&&ballPhase==null }
        if(quiet&&auto&&target!=null)cancel()
        if(!RoomWorld.clear(actor,radius,items,carried))actor=RoomWorld.spawn(actor,radius,items.filterNot{it.id==carried})
        val previous=actor
        if(target==null&&items.isNotEmpty()&&(requested||((base.action==Action.PLAY||auto&&!quiet&&base.action!=Action.SLEEP)&&cooldown<=0f))){
            val pool=items.filter{top(it)}
            // The explicit Play action demonstrates a ball when possible. Other toys
            // stay in the autonomous rotation instead of becoming inaccessible.
            val specific=requestedToy
            val next=if(specific!=null)pool.firstOrNull{it.id==specific} else
                (if(requested)pool.firstOrNull{it.kind==ToyKind.BALL}else null)
                    ?:pool.takeIf{it.isNotEmpty()}?.let{it[random.nextInt(it.size)]}
            requested=false;requestedToy=null
            if(next!=null){
                target=next.id;support=null;phase=0;clock=0f;playTime=0f;requested=false
                if(next.kind==ToyKind.BALL){ballPhase=BallPhase.APPROACH;ballSpeed=0f}
            }
        }
        val item=items.firstOrNull{it.id==target}
        if(item==null){
            val dozing=base.action==Action.SLEEP
            val goal=when{
                dozing->RoomWorld.restSpot(actor,radius,items)
                quiet&&auto->RoomPoint(desired.x.coerceIn(-.32f,.32f),desired.d.coerceIn(5.6f,6.4f))
                else->desired
            }
            val speed=when{
                dozing->.55f
                quiet&&auto->.50f
                base.action==Action.GLASS_CRASH->3.2f
                base.action in fastActions->2.2f
                else->1.15f
            }
            actor=RoomWorld.move(actor,goal,gait.step(previous,goal,dt,speed),radius,items)
            val remaining=hypot(actor.x-goal.x,actor.d-goal.d)
            val settle=RoomGait.smooth(base.time/.85f)*(1f-RoomGait.smooth(remaining/.16f))
            val resting=if(dozing)base.pose.copy(jump=0f,roll=base.pose.roll*settle,
                squash=1f+(base.pose.squash-1f)*settle,gazePitch=base.pose.gazePitch+6f*settle,blend=settle)
                else base.pose
            val walkPose=if(base.action in stagedActions){
                gait.refreshHeading(base.pose.yaw)
                base.pose
            } else gait.pose(previous,actor,dt,resting,forceGround=base.action!=Action.STRETCH)
            return RoomFrame(actor,items,null,base.action,walkPose,base.time)
        }
        if(ballPhase!=null)return ballFrame(item,previous,dt,radius)
        playTime+=dt;clock+=dt
        val other=items.firstOrNull{it.id==support}
        val goalItem=if(phase>=3&&other!=null)other else item
        val goal=goalItem.point()
        val stand=RoomWorld.standBeside(goalItem,radius,items,carried,actor)
        if(stand==null){
            target=null;support=null;phase=0;cooldown=4f
            return RoomFrame(actor,items,null,base.action,base.pose,base.time)
        }
        val yaw=atan2(goal.x-actor.x,actor.d-goal.d)
        var held:Long?=null;var motion=Action.PLAY
        var pose=Pose(0f,yaw,0f,1f,gazePitch=14f)
        when(phase){
            0->{
                actor=RoomWorld.move(actor,stand,gait.step(actor,stand,dt,1.10f),radius,items);motion=Action.WANDER
                if(hypot(actor.x-stand.x,actor.d-stand.d)<.09f){phase=1;clock=0f}
                else if(clock>7f){target=null;cooldown=3f}
            }
            1->{
                pose=pose.copy(blend=(clock/.65f).coerceIn(0f,1f),gazePitch=28f)
                if(clock>=.85f){phase=2;clock=0f}
            }
            2->{
                held=item.id;pose=pose.copy(gazePitch=12f,roll=.045f*sin(playTime*3f))
                if(clock>2.1f){
                    support=if(item.kind==ToyKind.BLOCK)items.filter{it.kind==ToyKind.BLOCK&&it.id!=item.id&&it.elevation<.55f&&top(it)}.maxByOrNull{it.elevation}?.id else null
                    phase=if(support!=null)3 else 4;clock=0f
                }
            }
            3->{
                held=item.id;actor=RoomWorld.move(actor,stand,dt*1.4f,radius,items,held)
                if(hypot(actor.x-stand.x,actor.d-stand.d)<.09f||clock>5f){if(clock>5f)support=null;phase=4;clock=0f}
            }
            else->{
                held=item.id;pose=pose.copy(blend=(1f-clock/.6f).coerceIn(0f,1f))
                if(clock>=.6f){
                    val block=items.firstOrNull{it.id==support}
                    val dest=if(block!=null)block.point()else RoomWorld.putDown(actor,radius,item,items)
                    items=items.map{if(it.id==item.id)it.copy(x=dest.x,d=dest.d,elevation=if(block==null)0f else block.elevation+ToyKind.BLOCK.size)else it}
                    target=null;support=null;held=null;phase=0;cooldown=8f+random.nextFloat()*7f
                }
            }
        }
        return RoomFrame(actor,items,held,motion,gait.pose(previous,actor,dt,pose),playTime)
    }

    private fun ballFrame(item:RoomItem,previous:RoomPoint,dt:Float,radius:Float):RoomFrame{
        clock+=dt;playTime+=dt
        var aim=item.point()
        var reaching=0f
        var looking=15f
        var speed=1.12f
        val stand=RoomWorld.standBeside(item,radius,items)
        fun next(phase:BallPhase){ballPhase=phase;clock=0f}
        when(ballPhase){
            BallPhase.APPROACH->{
                if(stand==null||clock>7f)next(BallPhase.FINISH)
                else{
                    actor=RoomWorld.move(actor,stand,gait.step(actor,stand,dt,speed),radius,items)
                    if(hypot(stand.x-actor.x,stand.d-actor.d)<.055f)next(BallPhase.TOUCH)
                }
            }
            BallPhase.TOUCH->{
                val turn=atan2(item.x-actor.x,actor.d-item.d)
                looking=29f
                if (abs(RoomGait.angleDifference(gait.heading,turn))>.30f&&clock<.75f)clock=min(clock,.20f)
                reaching=RoomGait.smooth((clock-.15f)/.38f)
                if(clock>=.60f){
                    val d=hypot(item.x-actor.x,item.d-actor.d).coerceAtLeast(.01f)
                    ballDir=RoomPoint((item.x-actor.x)/d,(item.d-actor.d)/d)
                    ballSpeed=2.35f
                    next(BallPhase.CHASE)
                }
            }
            BallPhase.CHASE->{
                looking=19f;reaching=1f-RoomGait.smooth(clock/.22f)
                val deceleration=1.52f
                val nextSpeed=(ballSpeed-deceleration*dt).coerceAtLeast(0f)
                val travel=(ballSpeed+nextSpeed)*.5f*dt
                val count=ceil(travel/.035f).toInt().coerceAtLeast(1)
                var ball=item
                var blocked=false
                repeat(count){
                    if(!blocked){
                        val ds=travel/count
                        val p=RoomPoint(ball.x+ballDir.x*ds,ball.d+ballDir.d*ds)
                        if(ds>0f&&RoomWorld.clear(p,RoomWorld.toyRadius(ball.kind),items,ball.id)
                            &&RoomWorld.clear(actor,radius,listOf(ball.copy(x=p.x,d=p.d)))){
                            ball=ball.copy(x=p.x,d=p.d,rollDegrees=ball.rollDegrees+ds/(ball.kind.size*.5f)*180f/PI.toFloat(),
                                rollAxisX=ballDir.d,rollAxisZ=ballDir.x)
                        }else blocked=true
                    }
                }
                ballSpeed=if(blocked)0f else nextSpeed
                items=items.map{if(it.id==ball.id)ball else it}
                aim=ball.point()
                val follow=RoomWorld.standBeside(ball,radius,items)
                speed=1.52f
                if(clock>.25f&&follow!=null)actor=RoomWorld.move(actor,follow,gait.step(actor,follow,dt,speed),radius,items)
                if((ballSpeed==0f&&(follow==null||hypot(follow.x-actor.x,follow.d-actor.d)<.065f))||clock>4.5f)next(BallPhase.WATCH)
            }
            BallPhase.WATCH->{looking=24f+7f*sin(clock*2f);if(clock>1.55f)next(BallPhase.FINISH)}
            BallPhase.FINISH,null->{cancel();cooldown=9f}
        }
        val facing=atan2(aim.x-actor.x,actor.d-aim.d)
        val pose=Pose(0f,facing,0f,1f,gazePitch=looking,blend=0f,ballReach=reaching)
        return RoomFrame(actor,items,null,Action.PLAY,gait.pose(previous,actor,dt,pose),playTime)
    }
}

/** Advance feet by actual world distance, not wall-clock time or requested speed.
 * A blocked character cannot walk in place; stopping eases back to two planted feet. */
internal class RoomGait {
    var heading=0f
        private set
    private var phase=0f
    private var weight=0f
    private var speed=0f
    fun refreshHeading(yaw:Float){heading=yaw}
    fun step(from:RoomPoint,to:RoomPoint,dt:Float,limit:Float):Float{
        val distance=hypot(to.x-from.x,to.d-from.d)
        val target=sqrt(2f*2.8f*distance).coerceAtMost(limit)
        speed+=(target-speed).coerceIn(-4.5f*dt,3.2f*dt)
        return min(distance,speed*dt)
    }
    fun pose(from:RoomPoint,to:RoomPoint,dt:Float,base:Pose,forceGround:Boolean=true,strideLength:Float=.74f):Pose{
        val dx=to.x-from.x;val dz=to.d-from.d
        val distance=hypot(dx,dz)
        val actual=if(dt>0f)distance/dt else 0f
        if(actual>.045f) {
            val target=atan2(dx,-dz)
            heading+=angleDifference(heading,target).coerceIn(-6.6f*dt,6.6f*dt)
            phase=(phase+distance*(2f*PI.toFloat()/strideLength.coerceAtLeast(.3f)))%(2f*PI.toFloat())
        }else heading+=angleDifference(heading,base.yaw).coerceIn(-4.3f*dt,4.3f*dt)
        val targetWeight=(actual/.90f).coerceIn(0f,1f)
        weight+=(targetWeight-weight).coerceIn(-6f*dt,5f*dt)
        return base.copy(yaw=heading,jump=if(forceGround)0f else base.jump,
            roll=base.roll+sin(phase)*weight*.028f,stridePhase=phase,strideWeight=weight)
    }
    companion object{
        fun angleDifference(from:Float,to:Float):Float=atan2(sin(to-from),cos(to-from))
        fun smooth(x:Float):Float{val t=x.coerceIn(0f,1f);return t*t*(3f-2f*t)}
    }
}
