package io.github.capengineer.vrmhabitat

/** Dry ground anchors share the terrain and cabin coordinate system. */
internal object IslandShelter {
    enum class Cover(val walking:String,val arrived:String) {
        CANOPY("木の葉の下へ","木の葉の下で雨宿り"),
        ROCK("岩陰へ","岩陰で雨宿り"),
        TEMPORARY("仮の屋根へ","仮の屋根で雨宿り"),
        ROOF("小屋へ","小屋で雨宿り"),
        HIGH_GROUND("浜を離れて高台へ","高台に避難中")
    }
    data class Refuge(val cover:Cover,val zone:HouseZone,val point:RoomPoint)
    private val rock=Refuge(Cover.ROCK,HouseZone.CAVE,RoomPoint(.33f,8.18f))
    private val canopy=Refuge(Cover.CANOPY,HouseZone.FOREST,RoomPoint(-1.89f,4.86f))
    private val highGround=Refuge(Cover.HIGH_GROUND,HouseZone.SEA,CrescentCoast.highCamp)
    fun stormHighGround(kind:IslandWeather.Kind,zone:HouseZone,s:IslandSandbox.State):Refuge? =
        highGround.takeIf{kind==IslandWeather.Kind.STORM&&(zone==HouseZone.SEA||s.site==IslandSandbox.Site.BEACH)}
    const val TEMP_SCALE=.76f
    private const val TEMP_OFFSET_X=2.8f
    private const val TEMP_CENTER_D=9.85f
    fun temporaryCenter(s:IslandSandbox.State):RoomPoint {
        val center=IslandSandbox.siteX(s)
        val x=if(s.site==IslandSandbox.Site.GARDEN)center-TEMP_OFFSET_X else center+(if(center<0f)TEMP_OFFSET_X else -TEMP_OFFSET_X)
        return RoomPoint(x,if(s.site==IslandSandbox.Site.FOREST)8.55f else TEMP_CENTER_D)
    }
    fun temporary(s:IslandSandbox.State,fitsRoof:Boolean=true):Refuge? {
        val site=s.site?:return null
        if(!fitsRoof||s.houseStage>=3||!s.shelter)return null
        val center=temporaryCenter(s)
        return Refuge(Cover.TEMPORARY,site.zone,
            RoomPoint(center.x,center.d+(IslandCabin.REST_D-IslandCabin.CENTER_D)*TEMP_SCALE))
    }
    /** Choose once per wet spell and weather severity; arrival never times out. */
    class RainSession {
        private var previous=IslandWeather.Kind.CLEAR
        private var target:Refuge?=null
        fun update(kind:IslandWeather.Kind,enabled:Boolean,zone:HouseZone,s:IslandSandbox.State,
                   fitsRoof:Boolean=true):Refuge? {
            if(!enabled||!kind.wet){
                target=null;previous=IslandWeather.Kind.CLEAR
            }else if(previous!=kind||target==null||
                (target?.cover==Cover.ROOF&&(s.roofLeaks||!fitsRoof))||
                (target?.cover==Cover.TEMPORARY&&!fitsRoof)){
                target=choose(kind,zone,s,fitsRoof);previous=kind
            }
            return target
        }
    }

    fun choose(kind:IslandWeather.Kind,zone:HouseZone,s:IslandSandbox.State,fitsRoof:Boolean=true):Refuge? {
        if(!kind.wet)return null
        val roof=s.site?.takeIf{s.houseStage>=3&&!s.roofLeaks&&fitsRoof}?.let {
            Refuge(Cover.ROOF,it.zone,RoomPoint(IslandSandbox.siteX(s),IslandCabin.REST_D))
        }
        if(roof!=null)return roof
        stormHighGround(kind,zone,s)?.let{return it}
        val temp=temporary(s,fitsRoof)
        if(temp!=null)return temp
        if(kind==IslandWeather.Kind.RAIN&&zone==HouseZone.FOREST)return canopy
        return rock
    }
}
