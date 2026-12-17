package io.github.capengineer.vrmhabitat

/** Dry ground anchors share the terrain and cabin coordinate system. */
internal object IslandShelter {
    enum class Cover(val walking:String,val arrived:String) {
        CANOPY("木の葉の下へ","木の葉の下で雨宿り"),
        ROCK("岩陰へ","岩陰で雨宿り"),
        ROOF("小屋へ","小屋で雨宿り")
    }
    data class Refuge(val cover:Cover,val zone:HouseZone,val point:RoomPoint)
    private val rock=Refuge(Cover.ROCK,HouseZone.CAVE,RoomPoint(.33f,8.18f))
    private val canopy=Refuge(Cover.CANOPY,HouseZone.FOREST,RoomPoint(-1.89f,4.86f))
    fun choose(kind:IslandWeather.Kind,zone:HouseZone,s:IslandSandbox.State,fitsRoof:Boolean=true):Refuge? {
        if(!kind.wet)return null
        val roof=s.site?.takeIf{((s.houseStage>=3&&!s.roofLeaks)||(s.leanTo&&s.houseStage<3))&&fitsRoof}?.let {
            Refuge(Cover.ROOF,it.zone,RoomPoint(IslandSandbox.siteX(s),IslandCabin.REST_D))
        }
        if(roof!=null&&(kind==IslandWeather.Kind.STORM||roof.zone==zone))return roof
        if(kind==IslandWeather.Kind.RAIN&&zone==HouseZone.FOREST)return canopy
        return if(kind==IslandWeather.Kind.STORM)rock else null
    }
}
