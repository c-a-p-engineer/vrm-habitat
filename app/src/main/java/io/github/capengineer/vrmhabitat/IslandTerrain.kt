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
    private val woods=listOf(Hill(1.02f,5.15f,1.42f,1.42f,.24f,0x8fb283))
    private val upland=listOf(Hill(.10f,7.42f,1.55f,1.8f,.32f,0xaab495),
        Hill(-1.22f,5.22f,1.10f,.94f,.16f,0xa8b29a))
    fun hills(zone:HouseZone):List<Hill> = when(zone){HouseZone.FOREST->woods;HouseZone.MOUNTAIN->upland;else->emptyList()}
    fun height(zone:HouseZone,x:Float,d:Float):Float {
        var h=0f
        for(hill in hills(zone))h=maxOf(h,hill.at(x,d))
        return h
    }
    private val originForest=IslandSurface.origin(HouseZone.FOREST)
    private val originMountain=IslandSurface.origin(HouseZone.MOUNTAIN)
    fun worldHeight(x:Float,d:Float):Float = maxOf(
        height(HouseZone.FOREST,x-originForest.x,d-originForest.d),
        height(HouseZone.MOUNTAIN,x-originMountain.x,d-originMountain.d))
}
