package io.github.capengineer.vrmhabitat

import kotlin.math.*

internal object IslandPlanner {
    enum class Moment { CAVE, RANCH, NATURE, TARGET }
    fun route(camp:Boolean):List<HouseZone> = listOf(HouseZone.GARDEN,HouseZone.SEA,HouseZone.RIVER,HouseZone.FOREST,HouseZone.MOUNTAIN,HouseZone.CAVE,HouseZone.RIVER,HouseZone.GARDEN)
    fun trip(t:Float,camp:Boolean):HouseZone = route(camp)[(t.coerceAtLeast(0f)/8f).toInt()%8]
    fun farmZone(phase:IslandLife.Phase,camp:Boolean)=when(phase) {
        IslandLife.Phase.SEED->HouseZone.RIVER
        IslandLife.Phase.COOK,IslandLife.Phase.EAT->if(camp)HouseZone.GARDEN else HouseZone.KITCHEN
        else->HouseZone.GARDEN
    }
    fun farmTarget(phase:IslandLife.Phase,camp:Boolean)=when(phase) {
        IslandLife.Phase.SEED->RoomPoint(.30f,7.40f)
        IslandLife.Phase.COOK,IslandLife.Phase.EAT->if(camp)RoomPoint(-.70f,7.25f)else RoomPoint(.52f,8.51f)
        else->RoomPoint(-.60f,6.64f)
    }
    fun movement(phase:IslandLife.Phase,t:Float,hasHands:Boolean):ActivityPose {
        val beat=sin(t*5.8f)
        val eat=phase==IslandLife.Phase.EAT
        val reach=phase==IslandLife.Phase.COOK
        return ActivityPose(.73f,if(eat)5f else 21f,beat*6f,if(eat)beat*2f else beat*7f,
            (if(reach).74f else .57f)+.19f*beat,0f,if(hasHands)0f else .055f*beat,null,!hasHands,
            if((eat||phase==IslandLife.Phase.HARVEST)&&t in 1.2f..2.1f)ReactionIcon.HEART else null)
    }
}
