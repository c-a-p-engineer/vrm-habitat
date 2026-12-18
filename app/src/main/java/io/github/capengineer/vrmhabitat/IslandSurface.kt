package io.github.capengineer.vrmhabitat

import kotlin.math.hypot

/** Stable world-space anchors used by both the panorama geometry and the journal map.
 * Mini-map is a north-up schematic; cave interiors intentionally have their own mesh.
 */
internal object IslandSurface {
    val anchors = mapOf(
        HouseZone.SEA to RoomPoint(0f,0f),
        HouseZone.GARDEN to RoomPoint(-17f,12f),
        HouseZone.FOREST to RoomPoint(-21f,23f),
        HouseZone.RIVER to RoomPoint(-12f,24f),
        HouseZone.MOUNTAIN to RoomPoint(-5f,40f),
        HouseZone.CAVE to RoomPoint(7f,40f),
    )
    fun origin(zone:HouseZone)=anchors[zone]?:RoomPoint(0f,0f)
    fun isSurface(zone:HouseZone)=zone!=HouseZone.CAVE&&zone in anchors
    data class MapState(val current:HouseZone?,val destination:HouseZone?,val site:HouseZone?,val shelter:Boolean,val crossing:Int)
    private data class Observation(val seed:Long,val location:HouseZone,val goal:HouseZone?)
    @Volatile private var observation:Observation?=null
    fun observe(state:IslandSandbox.State,location:HouseZone,goal:HouseZone?){
        val snap=Observation(state.seed,location,goal)
        if(observation!=snap)observation=snap
    }
    fun observed(state:IslandSandbox.State):MapState?=observation?.takeIf{it.seed==state.seed}?.let{
        map(state,it.location).copy(destination=it.goal)
    }
    fun map(state:IslandSandbox.State,current:HouseZone?):MapState=MapState(
        current?.takeIf{it in anchors}?:state.journal.lastOrNull()?.zone?:IslandSandbox.spawn(state).zone,
        state.active?.let{IslandSandbox.target(state,false).zone},
        state.site?.zone,state.shelter||state.leanTo||state.framed||state.houseStage>0,if(state.bridgeBuilt&&!state.bridgeReady)3 else state.bridgeStage.coerceIn(0,2))
    fun getTrail(value:MapState):List<HouseZone> =
        if(value.current!=null&&value.destination!=null&&value.current!=value.destination)
            listOf(value.current,value.destination) else emptyList()
    data class Frame(val center:RoomPoint,val moving:Boolean)
    class Glide {
        private var center:RoomPoint?=null
        private var start:RoomPoint?=null
        private var end:HouseZone?=null
        private var progress=0f
        fun snap(zone:HouseZone):Frame {
            val p=origin(zone);center=p;start=p;end=zone;progress=1f
            return Frame(p,false)
        }
        fun advance(from:HouseZone,to:HouseZone,dt:Float):Frame {
            if(!isSurface(from)||!isSurface(to)) return snap(to)
            val p=center?:origin(from)
            if(end!=to){start=p;end=to;progress=0f}
            val a=start?:p;val b=origin(to);val distance=hypot(b.x-a.x,b.d-a.d)
            if(distance<.001f)return snap(to)
            progress=(progress+dt.takeIf{it.isFinite()}?.coerceIn(0f,.12f).orZero()/(distance/5.5f).coerceIn(2.4f,6f)).coerceAtMost(1f)
            val q=progress*progress*(3f-2f*progress)
            val result=RoomPoint(a.x+(b.x-a.x)*q,a.d+(b.d-a.d)*q)
            center=result
            return Frame(result,progress<1f)
        }
        private fun Float?.orZero()=this?:0f
    }
}
