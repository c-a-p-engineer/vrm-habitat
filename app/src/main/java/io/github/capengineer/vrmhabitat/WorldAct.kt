package io.github.capengineer.vrmhabitat

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal object WorldAct {
    fun zone(s:CraftWorld.State):HouseZone=when(s.act){
        CraftWorld.Act.CHOP->HouseZone.FOREST
        CraftWorld.Act.DIG->HouseZone.GARDEN
        CraftWorld.Act.FORAGE->HouseZone.RIVER
        CraftWorld.Act.CARRY->when(s.carrying){
            CraftWorld.Material.WOOD->if(s.elapsed<1800)HouseZone.FOREST else HouseZone.GARDEN
            CraftWorld.Material.PLANT->if(s.elapsed<1800)HouseZone.RIVER else HouseZone.GARDEN
            else->HouseZone.GARDEN
        }
        else->HouseZone.GARDEN
    }

    fun target(s:CraftWorld.State,zone:HouseZone,t:Float):RoomPoint=when(s.act){
        CraftWorld.Act.CHOP->RoomPoint(-.61f,7.6f)
        CraftWorld.Act.DIG->RoomPoint(-.55f,6.9f)
        CraftWorld.Act.FORAGE->RoomPoint(.30f,7.4f)
        CraftWorld.Act.CARRY->if(zone==HouseZone.GARDEN)RoomPoint(.53f,7.1f)
                            else RoomPoint((1f-t/1.8f).coerceIn(0f,1f)*if(zone==HouseZone.FOREST)-.58f else .30f,6.1f)
        CraftWorld.Act.CRAFT->RoomPoint(.53f,7.45f)
        CraftWorld.Act.BUILD->RoomPoint(-.58f,8.45f)
        CraftWorld.Act.PLAY->when(s.project){
            CraftWorld.Project.TOP->RoomPoint(-.32f,6.25f)
            CraftWorld.Project.BENCH->RoomPoint(-.52f,7.12f)
            CraftWorld.Project.FLOWER->RoomPoint(.45f,6.95f)
            else->RoomPoint(-.32f,8.05f)
        }
    }

    fun motion(s:CraftWorld.State, hasHands:Boolean):ActivityPose {
        val t=s.elapsed/1000f
        val q=(t/.48f).coerceIn(0f,1f)
        val wave=sin(t*PI.toFloat()*2.1f)
        val frames=(1f-t/(s.act.millis/1000f)).coerceIn(0f,1f)
        val strength=(q*3f).coerceAtMost(1f)*(frames*5f).coerceAtMost(1f)
        val wave2=cos(t*PI.toFloat()*2.1f)
        val power=when(s.act){CraftWorld.Act.CHOP,CraftWorld.Act.DIG->.95f;CraftWorld.Act.BUILD->.66f;else->.35f}
        val gaze=when(s.act){CraftWorld.Act.CHOP->8f;CraftWorld.Act.FORAGE,CraftWorld.Act.DIG->25f;CraftWorld.Act.CARRY->0f;else->16f}
        return ActivityPose(maxOf(.17f,strength),gaze,4f*wave,if(s.act==CraftWorld.Act.CARRY)0f else (3f+6f*power)*wave,
            (.45f+.55f*wave)*power,0f,if(hasHands).018f*wave2 else .095f*power*wave2,null,!hasHands,
            if(s.act==CraftWorld.Act.PLAY&&t in .32f.. .95f)ReactionIcon.SPARKLE else null)
    }
}
