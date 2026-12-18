package io.github.capengineer.vrmhabitat

import java.util.PriorityQueue
import kotlin.math.*

/** Feet-level collision and deterministic, smoothed grid navigation.
 * Geometry and movement share the same lightweight world-space landmarks.
 */
internal object IslandNavigation {
    const val FORD_D=6f
    const val BRIDGE_D=7.90f
    val FAR_BANK_LOOKOUT=RoomPoint(2.48f,11.30f)
    const val SHORE_D=12.54f
    const val POND_X=3.55f
    const val POND_D=8.15f
    const val POND_RX=.87f
    const val POND_RD=.81f
    private const val PAD=.11f
    private const val CELL=.40f
    private val garden=IslandSurface.origin(HouseZone.GARDEN)
    private val coast=IslandSurface.origin(HouseZone.SEA)
    private val river=IslandSurface.origin(HouseZone.RIVER)

    data class Footprint(val x:Float,val d:Float,val halfX:Float,val halfD:Float) {
        fun hit(p:RoomPoint)=abs(p.x-x)<halfX+PAD&&abs(p.d-d)<halfD+PAD
        fun shift(v:RoomPoint)=copy(x=x+v.x,d=d+v.d)
    }

    fun world(zone:HouseZone,local:RoomPoint)=IslandSurface.origin(zone).let { RoomPoint(it.x+local.x,it.d+local.d) }
    fun local(zone:HouseZone,world:RoomPoint)=IslandSurface.origin(zone).let { RoomPoint(world.x-it.x,world.d-it.d) }
    /** Frame centers pan during inter-region journeys; deck support is always in world space. */
    fun bridgeHeight(world:RoomPoint,built:Boolean)=FieldLife.bridgeHeight(world.x-river.x,world.d-river.d,built)
    fun riverBank(i:Int):Float {
        val u=((i-9)/7f).coerceIn(0f,1f)
        return FieldLife.riverX(1.81f+.15f*sin(i*.39f)-5.3f*u*u*(3f-2f*u))
    }
    fun riverWidth(i:Int):Float=(2.02f+.25f*sin(i*.22f))*FieldLife.RIVER_SCALE

    class Terrain(state:IslandSandbox.State, fence:IslandCow.Fence?=null) {
        val bridgeReady=state.bridgeReady
        private val bounds=ArrayList<Footprint>()
        init {
            val site=state.site
            val sx=IslandSandbox.siteX(state)
            bounds.addAll(BlockIslandMeshes.walkingObstacles(site?.zone,sx))
            fun add(zone:HouseZone,x:Float,d:Float,w:Float,h:Float){
                bounds.add(Footprint(x,d,w*.5f,h*.5f).shift(IslandSurface.origin(zone)))
            }
            if(site!=null&&(state.shelter||state.leanTo||state.framed||state.houseStage>=2)){
                val zone=site.zone
                if(state.houseStage>=2){
                    val front=IslandCabin.FRONT_D
                    val back=IslandCabin.BACK_D
                    val wall=IslandCabin.wallX(state.upgraded)
                    val mid=(front+back)*.5f
                    val opening=IslandCabin.doorHalf(state.upgraded)
                    for(k in listOf(-1f,1f)){
                        add(zone,sx+k*wall,mid,.14f,back-front)
                        add(zone,sx+k*(wall+opening)*.5f,front,wall-opening,.14f)
                    }
                    add(zone,sx,back,wall*2f,.14f)
                    if(state.houseStage>=3)add(zone,sx,IslandCabin.CENTER_D+.50f,1.22f*(if(state.upgraded)IslandCabin.UPGRADED_WIDTH else 1f),.56f)
                }else if(state.framed){
                    for(k in listOf(-1f,1f))for(z in listOf(9.28f,11.31f))add(zone,sx+k*1.10f,z,.15f,.15f)
                }
                if(IslandShelter.temporary(state)!=null){
                    val temp=IslandShelter.temporaryCenter(state)
                    val scale=IslandShelter.TEMP_SCALE
                    val offsets=if(state.leanTo)listOf(-1.00f,.95f)else listOf(-1.07f,.98f)
                    for(k in listOf(-1f,1f))for(z in offsets)
                        add(zone,temp.x+k*1.10f*scale,temp.d+z*scale,.13f,.13f)
                    if(state.leanTo)add(zone,temp.x,temp.d+.97f*scale,2.14f*scale,.10f)
                }
            }
            if(state.forestStock>0){
                val cabin=site?.zone==HouseZone.FOREST&&(state.shelter||state.framed||state.houseStage>0)
                for(i in 0 until state.forestStock.coerceIn(0,4))
                    add(HouseZone.FOREST,-.82f+i*.48f,(if(cabin)12.75f else 9.49f)+(i%2)*(if(cabin).57f else .53f),.23f,.23f)
            }
            for((index,plot) in state.cultivation.plots.withIndex()){
                // The legacy FARM task also renders a raised bed while it is active.
                if(plot.tilled || state.active==IslandSandbox.Task.FARM&&index==(state.cultivation.activePlot?:0)){
                    val at=IslandCultivation.soilCenter(index)
                    add(HouseZone.GARDEN,at.x,at.d,IslandCultivation.SOIL_WIDTH*IslandCultivation.SOIL_SCALE,
                        IslandCultivation.SOIL_DEPTH*IslandCultivation.SOIL_SCALE)
                }
            }
            if(state.bridgeBuilt)for(s in listOf(-1f,1f)){
                val left=FieldLife.riverX(1.10f)
                val right=FieldLife.riverX(4.45f)
                add(HouseZone.RIVER,(left+right)*.5f,BRIDGE_D+s*.585f,right-left,.11f)
            }
            if(fence!=null){
                val l=IslandCow.LEFT;val r=IslandCow.RIGHT;val f=IslandCow.FRONT;val b=IslandCow.BACK
                add(HouseZone.GARDEN,l,(f+b)*.5f,.12f,b-f)
                add(HouseZone.GARDEN,r,(f+b)*.5f,.12f,b-f)
                add(HouseZone.GARDEN,(l+r)*.5f,b,r-l,.12f)
                for(pair in listOf(l to (IslandCow.GATE-IslandCow.HALF_GAP), (IslandCow.GATE+IslandCow.HALF_GAP) to r))add(HouseZone.GARDEN,(pair.first+pair.second)*.5f,f,pair.second-pair.first,.12f)
                if(fence!=IslandCow.Fence.HOLE)add(HouseZone.GARDEN,IslandCow.GATE,f,2f*IslandCow.HALF_GAP,.12f)
                add(HouseZone.GARDEN,(l+r)*.5f,IslandCow.PARTITION,r-l,.09f)
                add(HouseZone.GARDEN,IslandCow.TROUGH_X,IslandCow.TROUGH_D,IslandCow.TROUGH_WIDTH,IslandCow.TROUGH_DEPTH)
            }
        }
        fun safe(p:RoomPoint,boat:Boolean=false,allowFord:Boolean=true):Boolean {
            if(!(p.x in -39f..38f&&p.d in -.01f..55f)||bounds.any{it.hit(p)})return false
            val pondX=(p.x-garden.x-POND_X)/(POND_RX+PAD)
            val pondD=(p.d-garden.d-POND_D)/(POND_RD+PAD)
            if(pondX*pondX+pondD*pondD<1f)return false
            val coastX=p.x-coast.x;val coastD=p.d-coast.d
            if(!CrescentCoast.land(coastX,coastD)&&
                !(boat&&CrescentCoast.boatWater(coastX,coastD)))return false
            if(IslandRiver.isExtensionWater(p,PAD))return false
            val x=p.x-river.x;val d=p.d-river.d
            if(d in 1.9f..27.55f){
                val i=floor((d-2f)/.88f).toInt().coerceIn(0,28)
                val t=((d-2f-i*.88f)/.88f).coerceIn(0f,1f)
                val a=riverBank(i)+(riverBank(i+1)-riverBank(i))*t
                if(x in a-PAD..a+riverWidth(i)+PAD){
                    val ford=allowFord&&abs(d-FORD_D)<=.11f&&x in .40f..2.10f
                    val bridge=bridgeReady&&abs(d-BRIDGE_D)<=.12f&&x in -.22f..2.43f
                    if(!ford&&!bridge)return false
                }
            }
            return true
        }
        fun clear(a:RoomPoint,b:RoomPoint,boat:Boolean=false,allowFord:Boolean=true):Boolean {
            val pieces=ceil(distance(a,b)/.078f).toInt().coerceAtLeast(1)
            return (0..pieces).all { safe(mix(a,b,it.toFloat()/pieces),boat,allowFord) }
        }
        /** Sweep the feet every frame. A resident already in the ford when the bridge opens
         * may leave by the escape route; planned movements cannot enter the old ford. */
        fun canStep(from:RoomPoint,to:RoomPoint,boat:Boolean=false):Boolean =
            clear(from,to,boat,boat||!bridgeReady||!safe(from,allowFord=false)&&safe(from))
        fun standNear(p:RoomPoint,boat:Boolean,allowFord:Boolean=true):RoomPoint? {
            if(safe(p,boat,allowFord))return p
            for(r in 1..8)for(i in 0..15){
                val a=i*(PI.toFloat()/8f)
                val q=RoomPoint(p.x+sin(a)*r*.08f,p.d+cos(a)*r*.08f)
                if(safe(q,boat,allowFord))return q
            }
            return null
        }
        fun route(start:RoomPoint,goal:RoomPoint,boat:Boolean=false):List<RoomPoint> {
            // If the bridge opened while someone was crossing the ford, allow the
            // short exit to dry ground without planning another ford crossing.
            if(bridgeReady&&!boat&&safe(start)&&!safe(start,allowFord=false)){
                val banks=listOf(RoomPoint(river.x+.36f,river.d+FORD_D),RoomPoint(river.x+2.19f,river.d+FORD_D))
                val bank=banks.filter{safe(it,allowFord=false)&&clear(start,it)}.minByOrNull{distance(start,it)}
                if(bank!=null){
                    val rest=route(bank,goal,false)
                    if(rest.isNotEmpty())return listOf(start)+rest
                }
                return emptyList()
            }
            // The far-bank outing is deliberate, not a shortest-path detour. On
            // either leg prefer the real bridge, then the physical shallow ford.
            fun far(p:RoomPoint)=p.x-river.x in 2.14f..6.8f&&p.d-river.d in 5.15f..16.25f
            val outbound=!boat&&far(goal)&&start.x<=river.x+.45f
            val inbound=!boat&&far(start)&&goal.x<=river.x+.45f
            if(outbound||inbound){
                val crossings=if(bridgeReady)listOf(BRIDGE_D)else listOf(FORD_D)
                for(d in crossings){
                    val near=RoomPoint(river.x+if(d==BRIDGE_D)-.15f else .44f,river.d+d)
                    val far=RoomPoint(river.x+if(d==BRIDGE_D)2.39f else 2.19f,river.d+d)
                    val a=if(outbound)near else far
                    val b=if(outbound)far else near
                    if(!clear(a,b))continue
                    val approach=ordinaryRoute(start,a,false,!bridgeReady)
                    val departure=ordinaryRoute(b,goal,false,!bridgeReady)
                    if(approach.isNotEmpty()&&departure.isNotEmpty())
                        return approach+departure
                }
            }
            return ordinaryRoute(start,goal,boat,boat||!bridgeReady)
        }
        private fun ordinaryRoute(start:RoomPoint,goal:RoomPoint,boat:Boolean,allowFord:Boolean):List<RoomPoint> {
            val a=standNear(start,boat,allowFord)?:return emptyList()
            val b=standNear(goal,boat,allowFord)?:return emptyList()
            if(clear(a,b,boat,allowFord))return listOf(a,b)
            val loX=max(-39f,min(a.x,b.x)-5f);val hiX=min(38f,max(a.x,b.x)+5f)
            val loD=max(0f,min(a.d,b.d)-5f);val hiD=min(55f,max(a.d,b.d)+5f)
            fun axis(lo:Float,hi:Float,required:List<Float>):List<Float> =
                ((0..ceil((hi-lo)/CELL).toInt()).map{(lo+it*CELL).coerceAtMost(hi)}+
                    required.filter{it in lo..hi}).distinct().sorted()
            val sx=axis(loX,hiX,listOf(a.x,b.x,river.x-.15f,river.x+.45f,river.x+2.20f,river.x+2.39f,coast.x-.40f))
            val sd=axis(loD,hiD,listOf(a.d,b.d,river.d+FORD_D,river.d+BRIDGE_D,coast.d+SHORE_D-.20f))
            val nx=sx.size
            val n=nx*sd.size
            fun pt(i:Int)=RoomPoint(sx[i%nx],sd[i/nx])
            fun id(p:RoomPoint)=sd.indexOf(p.d)*nx+sx.indexOf(p.x)
            val begin=id(a);val end=id(b)
            if(begin !in 0 until n||end !in 0 until n)return emptyList()
            val parent=IntArray(n){-1}
            val costs=FloatArray(n){Float.POSITIVE_INFINITY}
            val safeCache=ByteArray(n)
            fun safeId(i:Int):Boolean {
                if(safeCache[i]==0.toByte())safeCache[i]=if(safe(pt(i),boat,allowFord))1 else -1
                return safeCache[i]>0
            }
            data class Node(val id:Int,val g:Float,val priority:Float)
            val queue=PriorityQueue(compareBy<Node>({it.priority},{it.id}))
            costs[begin]=0f;queue.add(Node(begin,0f,distance(a,b)))
            while(queue.isNotEmpty()){
                val curr=queue.remove()
                val i=curr.id
                if(curr.g>costs[i])continue
                if(i==end)break
                val p=pt(i)
                for(dz in -1..1)for(dx in -1..1){
                    if(dx==0&&dz==0)continue
                    val ix=i%nx+dx;val iz=i/nx+dz
                    if(ix !in sx.indices||iz !in sd.indices)continue
                    val j=iz*nx+ix
                    val q=pt(j)
                    val cost=costs[i]+distance(p,q)
                    if(cost>=costs[j]||!safeId(j)||!clear(p,q,boat,allowFord))continue
                    costs[j]=cost;parent[j]=i
                    queue.add(Node(j,cost,cost+distance(q,b)))
                }
            }
            if(parent[end]<0)return emptyList()
            val raw=ArrayList<RoomPoint>()
            var i=end
            while(i>=0){raw.add(pt(i));i=parent[i]}
            raw.reverse()
            val result=mutableListOf(raw.first())
            var at=0
            while(at<raw.lastIndex){
                var furthest=raw.lastIndex
                while(furthest>at+1&&!clear(raw[at],raw[furthest],boat,allowFord))furthest--
                result.add(raw[furthest]);at=furthest
            }
            return result
        }
        fun randomNearby(center:RoomPoint,seed:Long):RoomPoint {
            val rng=java.util.Random(seed)
            repeat(24){
                val a=rng.nextFloat()*2f*PI.toFloat()
                val r=.9f+rng.nextFloat()*1.35f
                val p=RoomPoint(center.x+sin(a)*r,center.d+cos(a)*r)
                if(canStep(center,p))return p
            }
            return center
        }
    }
    /** Render-thread cache: discard a route only when its target or block layout changes. */
    class Walker {
        private data class Key(val site:IslandSandbox.Site?,val x:Float,val shelter:Boolean,val leanTo:Boolean,
            val frame:Boolean,val hut:Int,val upgraded:Boolean,val forest:Int,val bridgeReady:Boolean,val bridgeBuilt:Boolean,
            val plots:List<Boolean>,val fence:IslandCow.Fence?)
        private var key:Key?=null
        private var field:Terrain?=null
        private var requested:RoomPoint?=null
        private var boatAllowed=false
        private var route=emptyList<RoomPoint>()
        private var index=0
        fun terrain(state:IslandSandbox.State,fence:IslandCow.Fence?):Terrain {
            val next=Key(state.site,IslandSandbox.siteX(state),state.shelter,state.leanTo,state.framed,state.houseStage,state.upgraded,
                state.forestStock,state.bridgeReady,state.bridgeBuilt,
                state.cultivation.plots.mapIndexed { i,p ->
                    p.tilled||state.active==IslandSandbox.Task.FARM&&i==(state.cultivation.activePlot?:0)
                },fence)
            if(key!=next){key=next;field=Terrain(state,fence);requested=null}
            return requireNotNull(field)
        }
        fun clear(){requested=null;route=emptyList();index=0}
        fun target(terrain:Terrain,from:RoomPoint,to:RoomPoint,boat:Boolean=false):RoomPoint {
            if(requested!=to||boatAllowed!=boat){
                requested=to;boatAllowed=boat;route=terrain.route(from,to,boat);index=0
            }
            while(index<route.lastIndex&&distance(from,route[index])<.065f&&terrain.canStep(from,route[index+1],boat))index++
            return route.getOrNull(index)?:from
        }
        fun resolved():RoomPoint?=route.lastOrNull()
    }

    fun distance(a:RoomPoint,b:RoomPoint)=hypot(a.x-b.x,a.d-b.d)
    fun mix(a:RoomPoint,b:RoomPoint,t:Float)=RoomPoint(a.x+(b.x-a.x)*t,a.d+(b.d-a.d)*t)
}
