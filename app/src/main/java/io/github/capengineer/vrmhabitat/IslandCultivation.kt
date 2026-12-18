package io.github.capengineer.vrmhabitat

internal object IslandCultivation {
    const val GROW_MS=180_000L
    const val SEED_CAP=3
    const val SLOT_COUNT=3
    enum class Stage { WILD, TILLED, GROWING, RIPE }
    data class Plot(val tilled:Boolean=false,val harvestAt:Long=0L){
        fun stage(now:Long)=when {
            !tilled->Stage.WILD
            harvestAt==0L->Stage.TILLED
            now<harvestAt->Stage.GROWING
            else->Stage.RIPE
        }
    }
    data class State(val plots:List<Plot> = List(SLOT_COUNT){Plot()},val seeds:Int=0,val activePlot:Int?=null)
    fun point(index:Int):RoomPoint=when(index){
        0->RoomPoint(-.77f,7.02f)
        1->RoomPoint(-.80f,7.56f)
        else->RoomPoint(-.80f,8.10f)
    }
    // Prop geometry dimensions are kept in the same place as the footprint.
    const val SOIL_SCALE=.80f
    const val SOIL_WIDTH=1.28f
    const val SOIL_DEPTH=.87f
    fun soilCenter(index:Int):RoomPoint=point(index).let{RoomPoint(it.x,it.d+.22f)}
    fun workPoint(index:Int):RoomPoint=soilCenter(index).let{RoomPoint(it.x+SOIL_WIDTH*SOIL_SCALE*.5f+.155f,it.d)}
    fun update(s:State,index:Int,plot:Plot)=s.copy(plots=s.plots.mapIndexed{i,v->if(i==index)plot else v})
    fun encode(s:State)=s.plots.joinToString(";"){p->if(!p.tilled)"-" else p.harvestAt.toString()}
    fun decode(raw:String):List<Plot> = raw.split(';').also{require(it.size==SLOT_COUNT)}.map{
        if(it=="-") Plot() else Plot(true,it.toLong().also{value->require(value in 0L..IslandSandbox.MAX_ISLAND_MS)})
    }
}
