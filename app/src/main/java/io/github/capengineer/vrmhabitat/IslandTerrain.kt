package io.github.capengineer.vrmhabitat

import kotlin.math.abs

/** Small, traversable hills. Rasterisation and actor grounding use the same diamond planes. */
internal object IslandTerrain {
    data class Hill(val x:Float,val d:Float,val radiusX:Float,val radiusD:Float,val height:Float,val color:Int){
        fun at(px:Float,pd:Float):Float {
            if(!px.isFinite()||!pd.isFinite())return 0f
            return height*(1f-abs(px-x)/radiusX-abs(pd-d)/radiusD).coerceAtLeast(0f)
        }
    }
    /** The sandy cove opens east into the ocean. The same boundaries draw water and block walking. */
    const val BEACH_WEST=-6.09f
    const val COVE_BACK=17.93f
    const val OCEAN_EDGE=18f
    const val OCEAN_NORTH=21f
    fun openSea(x:Float,d:Float):Boolean = d<=0f ||
        (x>=BEACH_WEST&&d in IslandNavigation.SHORE_D..COVE_BACK) ||
        (x>=OCEAN_EDGE&&d<=OCEAN_NORTH)
    val summit=RoomPoint(-4.35f,13.48f)
    val summitPath=listOf(RoomPoint(-1.40f,7.00f),RoomPoint(-1.72f,8.92f),
        RoomPoint(-2.59f,10.55f),RoomPoint(-3.48f,12.06f),summit)
    private val coastalCamp=listOf(Hill(CrescentCoast.highCamp.x,CrescentCoast.highCamp.d,2.35f,2.00f,.56f,0xdac097))
    private val woods=listOf(Hill(1.02f,5.15f,1.42f,1.42f,.24f,0x8fb283))
    private val upland=listOf(Hill(.10f,7.42f,1.55f,1.8f,.32f,0xaab495),
        Hill(-1.22f,5.22f,1.10f,.94f,.16f,0xa8b29a),
        Hill(summit.x,summit.d,4.15f,6.30f,3.52f,0x99a7a1))
    fun hills(zone:HouseZone):List<Hill> = when(zone){HouseZone.SEA->coastalCamp;HouseZone.FOREST->woods;HouseZone.MOUNTAIN->upland;else->emptyList()}
    fun height(zone:HouseZone,x:Float,d:Float):Float {
        var h=0f
        for(hill in hills(zone))h=maxOf(h,hill.at(x,d))
        return h
    }
    private val originForest=IslandSurface.origin(HouseZone.FOREST)
    private val originMountain=IslandSurface.origin(HouseZone.MOUNTAIN)
    fun worldHeight(x:Float,d:Float):Float = maxOf(
        height(HouseZone.SEA,x,d),
        height(HouseZone.FOREST,x-originForest.x,d-originForest.d),
        height(HouseZone.MOUNTAIN,x-originMountain.x,d-originMountain.d))
}
