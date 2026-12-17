package io.github.capengineer.vrmhabitat

import kotlin.math.hypot

/** Bidirectional cave transition. The glade is not a normal overland routing node. */
internal object IslandPortal {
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
        if(goal.zone==HouseZone.HIDDEN_GROVE&&stage<OPEN_STAGE)
            return Route(IslandSandbox.Spot(HouseZone.CAVE,excavation.last()),true)
        if(goal.zone==HouseZone.HIDDEN_GROVE&&current!=HouseZone.HIDDEN_GROVE){
            if(current!=HouseZone.CAVE)return Route(IslandSandbox.Spot(HouseZone.CAVE,front),true)
            val mark=IslandSandbox.Spot(current,caveThreshold)
            return Route(mark,true,if(reached(mark.point))IslandSandbox.Spot(HouseZone.HIDDEN_GROVE,groveEntry) else null)
        }
        if(current==HouseZone.HIDDEN_GROVE&&goal.zone!=current){
            val mark=IslandSandbox.Spot(current,groveThreshold)
            return Route(mark,true,if(reached(mark.point))IslandSandbox.Spot(HouseZone.CAVE,caveReturn) else null,true)
        }
        if(returning&&current==HouseZone.CAVE&&goal.zone!=HouseZone.CAVE){
            if(!reached(front))return Route(IslandSandbox.Spot(HouseZone.CAVE,front),true,returning=true)
        }
        return Route(goal)
    }
}
