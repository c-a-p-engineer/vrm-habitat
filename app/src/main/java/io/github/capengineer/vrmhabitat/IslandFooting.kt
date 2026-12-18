package io.github.capengineer.vrmhabitat

import kotlin.math.abs
import kotlin.math.sin

/** Surface effects are applied to the walker, never to the camera. */
internal enum class IslandFooting(val speed:Float,val strideLength:Float,val kneeLift:Float,val toeLift:Float) {
    FIRM(1f,.74f,0f,0f), PAVED(1f,.74f,0f,0f),
    MUD(.70f,.52f,9f,4f), ROCK(.69f,.57f,17f,7f);

    fun pose(base:Pose,hasFeet:Boolean):Pose {
        if(base.strideWeight<=.001f || (this!=MUD&&this!=ROCK))return base
        val phase=base.stridePhase
        return if(hasFeet)base.copy(groundKneeLift=kneeLift, groundToeLift=toeLift,
            groundMud=this==MUD, gazePitch=base.gazePitch+3.5f*base.strideWeight)
        else base.copy(squash=(base.squash+.045f*abs(sin(phase))*base.strideWeight).coerceAtMost(1.22f),
            roll=base.roll+.021f*sin(phase)*base.strideWeight)
    }

    companion object {
        fun atWorld(zone:HouseZone,world:RoomPoint,bridgeReady:Boolean,wetness:Float):IslandFooting =
            if(IslandSurface.isSurface(zone)&&IslandNavigation.bridgeHeight(world,bridgeReady)>.001f)PAVED
            else at(zone,IslandNavigation.local(zone,world),false,wetness)

        /** Bridge deck overrides wet terrain. Rain is blended by the renderer. */
        fun at(zone:HouseZone,p:RoomPoint,bridgeReady:Boolean,wetness:Float):IslandFooting=when {
            zone==HouseZone.RIVER&&bridgeReady&&p.x in -.15f..2.42f&&abs(p.d-7.90f)<.14f -> PAVED
            zone==HouseZone.CAVE||zone==HouseZone.MOUNTAIN -> ROCK
            wetness>=.32f && zone in setOf(HouseZone.RIVER,HouseZone.GARDEN,HouseZone.FOREST) -> MUD
            else -> FIRM
        }
    }
}
