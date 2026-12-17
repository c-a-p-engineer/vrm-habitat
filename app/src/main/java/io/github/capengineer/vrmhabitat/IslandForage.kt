package io.github.capengineer.vrmhabitat

internal object IslandForage {
    enum class Food(val zone:HouseZone,val key:String,val point:RoomPoint) {
        FISH(HouseZone.RIVER,"caught_fish",RoomPoint(-.31f,7.08f)),
        NUT(HouseZone.FOREST,"nuts",RoomPoint(-.38f,7.08f)),
        FRUIT(HouseZone.FOREST,"fruit",RoomPoint(.36f,7.72f))
    }
    enum class Stage(val limit:Long){ GATHER(4500), PREPARE(3200), EAT(3200), DONE(0) }
    data class State(val food:Food,val phase:Stage=Stage.GATHER,val ms:Long=0L)
    fun target(s:State,hasHome:Boolean):Pair<HouseZone,RoomPoint> = when(s.phase){
        Stage.GATHER -> s.food.zone to s.food.point
        else -> if(hasHome) HouseZone.KITCHEN to RoomPoint(.38f,8.55f)
                else HouseZone.GARDEN to RoomPoint(-.48f,7.05f)
    }
    fun advance(s:State,delta:Long,visible:Boolean,arrived:Boolean):State {
        if(!visible||!arrived||s.phase==Stage.DONE||delta<=0)return s
        val t=s.ms+delta.coerceAtMost(200)
        return if(t>=s.phase.limit)s.copy(phase=Stage.entries[s.phase.ordinal+1],ms=0) else s.copy(ms=t)
    }
}
