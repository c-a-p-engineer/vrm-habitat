package io.github.capengineer.vrmhabitat

import kotlin.math.*

internal object FieldLife {
    enum class Species { BIRD, BUTTERFLY, FISH, FIREFLY }
    data class Marker(val species:Species,val x:Float,val d:Float,val y:Float,
                      val yaw:Float,val roll:Float,val scale:Float=1f,val flutter:Float=1f)
    const val RIVER_SCALE=.56f
    private const val RIVER_SHIFT=-.41f
    fun riverX(old:Float)=old*RIVER_SCALE+RIVER_SHIFT
    fun bridgeHeight(worldX:Float,d:Float,built:Boolean=true):Float {
        if(!built)return 0f
        val x=(worldX-RIVER_SHIFT)/RIVER_SCALE
        if(x !in .61f..4.86f || d !in 7.26f..8.54f)return 0f
        return .003f+.270f*min((x-.61f)/.86f,(4.86f-x)/.79f).coerceIn(0f,1f)
    }
    fun surfaceHeight(zone:HouseZone,x:Float,d:Float,bridgeBuilt:Boolean=true):Float = max(
        max(RoomMeshes.paverSupport(zone,x,d),IslandTerrain.height(zone,x,d)),if(zone==HouseZone.RIVER)bridgeHeight(x,d,bridgeBuilt)else 0f
    )
    fun fishMoment(t:Float)=t.isFinite()&&t>=9f&&t%13f in 10.20f..10.85f
    fun at(zone:HouseZone,t:Float,night:Boolean,habitatButterfly:Boolean):List<Marker> {
        val q=t.takeIf{it.isFinite()}?.coerceAtLeast(0f)?:0f
        if(night) return if(zone==HouseZone.RIVER||zone==HouseZone.GARDEN) (0..2).map { i->
            val a=q*.84f+i*2.1f
            Marker(Species.FIREFLY,.16f+i*.45f+sin(a)*.23f,6.9f+i*.3f+cos(a)*.38f,
                .48f+i*.16f+sin(a*1.3f)*.15f,0f,0f,.65f+.28f*(1f+cos(a*2.8f)))
        } else emptyList()
        return when(zone) {
            HouseZone.GARDEN -> if(habitatButterfly)listOf(Marker(Species.BUTTERFLY,
                -.55f+sin(q*.83f)*.39f,6.75f+cos(q*.87f)*.46f,.52f+sin(q*1.52f)*.17f,
                -24f*sin(q*.8f),12f*cos(q*1.5f),.95f,.32f+.68f*abs(sin(q*9f))))else emptyList()
            HouseZone.FOREST,HouseZone.MOUNTAIN,HouseZone.SEA -> {
                val a=q*.69f
                listOf(Marker(Species.BIRD,sin(a)*1.15f,8.2f+cos(a)*.87f,1.58f+.26f*sin(a*2f),
                    a*57.2958f,14f*sin(a),1.22f,.64f+.36f*abs(sin(q*6f))))
            }
            HouseZone.RIVER -> {
                val a=q*.67f
                val u=((q%13f-10.02f)/1.02f).coerceIn(0f,1f)
                listOf(Marker(Species.FISH,riverX(2.16f+.16f*sin(a)),7.04f+.35f*cos(a),.033f+sin(u*PI.toFloat())*.32f,
                    if(cos(a)>0) -8f else 174f,25f*sin(u*2f*PI.toFloat()),1.35f))
            }
            else -> emptyList()
        }
    }
}
