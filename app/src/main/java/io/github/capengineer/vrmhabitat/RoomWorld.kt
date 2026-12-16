package io.github.capengineer.vrmhabitat
import kotlin.math.*
import kotlin.random.Random

enum class ToyKind(val size:Float){BLOCK(.24f),BALL(.28f),PLUSH(.38f),IMPORTED(.36f),CUPCAKE(.36f),DUCK(.34f),STAR(.38f),GIFT(.34f)}
enum class RoomTheme {
    ROSE, MINT, MOON;
    companion object { fun fromSaved(value:String?)=RoomTheme.entries.firstOrNull{it.name==value} ?: RoomTheme.ROSE }
}
data class RoomPoint(val x:Float,val d:Float)
data class RoomItem(val id:Long,val kind:ToyKind,val x:Float=0f,val d:Float=6f,val elevation:Float=0f){
    fun point()=RoomPoint(x,d)
}
data class RoomFrame(val actor:RoomPoint,val items:List<RoomItem>,val held:Long?,val action:Action,val pose:Pose,val time:Float)
object RoomWorld{
    const val MAX_ITEMS=8
    private data class Obstacle(val left:Float,val right:Float,val near:Float,val far:Float)
    private val furniture=listOf(Obstacle(-1.85f,-.78f,7.6f,10.8f),Obstacle(.80f,1.85f,8.1f,10.8f))
    fun safeItem(i:RoomItem)=i.copy(x=ModelLayout.safe(i.x,-.65f,.65f,0f),d=ModelLayout.safe(i.d,4.5f,7.4f,6f),elevation=0f)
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
    fun standBeside(target:RoomItem,radius:Float,items:List<RoomItem>,held:Long?=null):RoomPoint?{
        val gap=(radius.coerceIn(.06f,.5f)+toyRadius(target.kind)+.072f).coerceAtLeast(.46f)
        return directions.asSequence().map { a ->
            RoomPoint(target.x+gap*sin(a),target.d+gap*cos(a))
        }.firstOrNull { clear(it,radius,items,held) }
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
    private var rollId:Long?=null
    private var rollFrom=RoomPoint(0f,6f)
    private var rollTo=rollFrom
    private var rollTime=0f
    fun replace(value:List<RoomItem>){
        items=value.take(RoomWorld.MAX_ITEMS).map(RoomWorld::safeItem)
        target=null;support=null;phase=0;rollId=null;requested=false;cooldown=6f;actor=RoomPoint(0f,6f)
    }
    fun request(){requested=true;cooldown=0f}
    fun cancel(){target=null;support=null;phase=0;requested=false;cooldown=6f}
    private fun top(i:RoomItem)=items.none{it.id!=i.id&&abs(it.x-i.x)<.04f&&abs(it.d-i.d)<.04f&&it.elevation>i.elevation}
    fun advance(seconds:Float,base:HabitatFrame,auto:Boolean,desired:RoomPoint,radius:Float):RoomFrame{
        val dt=ModelLayout.safe(seconds,0f,.25f,0f);cooldown-=dt
        val carried=target.takeIf { phase>=2 }
        if(!RoomWorld.clear(actor,radius,items,carried))actor=RoomWorld.spawn(actor,radius,items.filterNot{it.id==carried})
        val rolling=rollId
        if(rolling!=null){
            rollTime+=dt;val q=(rollTime/1.25f).coerceIn(0f,1f);val e=1f-(1f-q)*(1f-q)
            val ball=items.firstOrNull{it.id==rolling}
            val next=RoomPoint(rollFrom.x+(rollTo.x-rollFrom.x)*e,rollFrom.d+(rollTo.d-rollFrom.d)*e)
            if(ball==null || !RoomWorld.clear(next,RoomWorld.toyRadius(ball.kind),items,rolling) ||
                !RoomWorld.clear(actor,radius,listOf(ball.copy(x=next.x,d=next.d))))rollId=null
            else{
                items=items.map{if(it.id==rolling)it.copy(x=next.x,d=next.d)else it}
                if(q>=1f)rollId=null
            }
        }
        if(target==null&&items.isNotEmpty()&&(requested||base.action==Action.PLAY||(auto&&cooldown<=0f))){
            val pool=items.filter{top(it)&&it.id!=rollId}
            if(pool.isNotEmpty()){target=pool[random.nextInt(pool.size)].id;support=null;phase=0;clock=0f;playTime=0f;requested=false}
        }
        val item=items.firstOrNull{it.id==target}
        if(item==null){
            actor=RoomWorld.move(actor,desired,dt*2.2f,radius,items)
            return RoomFrame(actor,items,null,base.action,base.pose,base.time)
        }
        playTime+=dt;clock+=dt
        val other=items.firstOrNull{it.id==support}
        val goalItem=if(phase>=3&&other!=null)other else item
        val goal=goalItem.point()
        val stand=RoomWorld.standBeside(goalItem,radius,items,carried)
        if(stand==null){
            target=null;support=null;phase=0;cooldown=4f
            return RoomFrame(actor,items,null,base.action,base.pose,base.time)
        }
        val yaw=atan2(goal.x-actor.x,actor.d-goal.d)
        var held:Long?=null;var motion=Action.PLAY
        var pose=Pose(0f,yaw,0f,1f,gazePitch=14f)
        when(phase){
            0->{
                actor=RoomWorld.move(actor,stand,dt*1.6f,radius,items);motion=Action.WANDER
                pose=pose.copy(jump=abs(sin(playTime*6f))*.014f)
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
                    if(item.kind==ToyKind.BALL){rollId=item.id;rollFrom=dest;rollTime=0f;rollTo=RoomPoint((dest.x+if(dest.x>0f)-.48f else .48f).coerceIn(-.65f,.65f),(dest.d+.65f).coerceAtMost(7.4f))}
                    target=null;support=null;held=null;phase=0;cooldown=8f+random.nextFloat()*7f
                }
            }
        }
        return RoomFrame(actor,items,held,motion,pose,playTime)
    }
}
