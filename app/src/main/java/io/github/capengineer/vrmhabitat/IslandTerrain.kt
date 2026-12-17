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
    /** Distant layered massif, deliberately beyond the surface walk boundary. */
    data class HorizonShelf(val x:Float,val d:Float,val w:Float,val depth:Float,val floor:Float,val height:Float,val color:Int)
    val massif=listOf(
        HorizonShelf(-5.4f,25.8f,13.4f,10.3f,0f,1.55f,0x7f9892),
        HorizonShelf(5.5f,26.9f,14.2f,11.5f,0f,1.30f,0x829a92),
        HorizonShelf(.7f,27.8f,17.0f,13.9f,0f,1.90f,0x829a97),
        HorizonShelf(-.4f,27.5f,14.0f,11.3f,1.82f,1.63f,0x90a7a1),
        HorizonShelf(-1.3f,28.1f,11.0f,9.15f,3.37f,1.49f,0x9eafa9),
        HorizonShelf(-1.8f,28.5f,8.2f,7.0f,4.78f,1.35f,0xabbcb7),
        HorizonShelf(-2.1f,28.9f,5.8f,5.2f,6.02f,1.03f,0xc0cbc7),
        HorizonShelf(-2.4f,29.3f,4.20f,3.75f,6.94f,.72f,0xd3dddc),
        HorizonShelf(-2.65f,29.4f,2.55f,2.20f,7.54f,.56f,0xe6eeee),
        HorizonShelf(-2.84f,29.1f,1.19f,1.20f,7.99f,.37f,0xeef4f3),
        HorizonShelf(4.1f,29.0f,7.6f,7.2f,1.15f,1.70f,0x8da49f),
        HorizonShelf(3.8f,29.5f,5.9f,5.5f,2.72f,1.36f,0x9fb3ab),
        HorizonShelf(3.65f,29.9f,3.8f,3.8f,3.97f,.96f,0xafc2ba),
        HorizonShelf(3.49f,30.2f,2.0f,2.0f,4.82f,.64f,0xcbd8d3),
    )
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
