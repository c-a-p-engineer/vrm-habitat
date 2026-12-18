package io.github.capengineer.vrmhabitat

import kotlin.math.hypot

/** Bidirectional cave transition. The glade is not a normal overland routing node. */
internal object IslandPortal {
    val mountainThreshold=RoomPoint(0f,11.52f)
    val front=RoomPoint(0f,5.68f)
    val caveThreshold=RoomPoint(0f,14.55f)
    val caveReturn=RoomPoint(0f,13.45f)
    val groveThreshold=RoomPoint(0f,5.70f)
    val groveEntry=RoomPoint(0f,6.30f)
    val groveLookout=RoomPoint(.62f,10.65f)
    val excavation=listOf(RoomPoint(.55f,9.35f),RoomPoint(-.55f,11.65f),RoomPoint(0f,13.14f))
    const val OPEN_STAGE=3
    data class Route(val waypoint:IslandSandbox.Spot,val interim:Boolean=false,
                     val transfer:IslandSandbox.Spot?=null,val returning:Boolean=false)
    fun route(stage:Int,current:HouseZone,local:RoomPoint,goal:IslandSandbox.Spot,returning:Boolean):Route {
        fun reached(mark:RoomPoint)=hypot(mark.x-local.x,mark.d-local.d)<.105f
        val target=if(goal.zone==HouseZone.HIDDEN_GROVE&&stage<OPEN_STAGE)
            IslandSandbox.Spot(HouseZone.CAVE,excavation.last()) else goal
        fun gate(zone:HouseZone,mark:RoomPoint,dest:HouseZone,arrival:RoomPoint,back:Boolean=false):Route =
            Route(IslandSandbox.Spot(zone,mark),true,
                if(current==zone&&reached(mark))IslandSandbox.Spot(dest,arrival) else null,back)
        return when {
            current==HouseZone.HIDDEN_GROVE&&target.zone!=current ->
                gate(current,groveThreshold,HouseZone.CAVE,caveReturn,true)
            current==HouseZone.CAVE&&target.zone==HouseZone.HIDDEN_GROVE ->
                gate(current,caveThreshold,HouseZone.HIDDEN_GROVE,groveEntry)
            current==HouseZone.CAVE&&target.zone!=current ->
                gate(current,front,HouseZone.MOUNTAIN,mountainThreshold,true)
            current!=HouseZone.CAVE&&(target.zone==HouseZone.CAVE||target.zone==HouseZone.HIDDEN_GROVE)&&current!=HouseZone.HIDDEN_GROVE ->
                gate(HouseZone.MOUNTAIN,mountainThreshold,HouseZone.CAVE,front)
            target!=goal -> Route(target,true,returning=returning)
            else -> Route(goal)
        }
    }
}
