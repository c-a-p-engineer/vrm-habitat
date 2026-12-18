package io.github.capengineer.vrmhabitat

import android.content.Context

/** Last observation of the visible home resident, not the next planned job. */
internal object IslandResidentStatus {
    enum class Phase { CHOOSING, MOVING, WORKING, CROSSING, SLEEPING, SHELTERING, PLAYING, ENCOUNTER }
    data class Snapshot(val seed:Long,val place:HouseZone,val phase:Phase,val task:IslandSandbox.Task?,
                        val destination:HouseZone?=null,val pasture:Boolean=false) {
        val headingTo:HouseZone? get()=destination?.takeIf{phase==Phase.MOVING&&it!=place}
    }
    data class Picture(val phase:Phase,val task:IslandSandbox.Task?)
    fun picture(task:IslandSandbox.Task?,moving:Boolean=false,working:Boolean=false,crossing:Boolean=false,
                sleeping:Boolean=false,sheltering:Boolean=false,playing:Boolean=false,encounter:Boolean=false):Picture = when {
        sleeping -> Picture(Phase.SLEEPING,null)
        encounter -> Picture(Phase.ENCOUNTER,null)
        crossing -> Picture(Phase.CROSSING,null)
        sheltering -> Picture(Phase.SHELTERING,null)
        playing -> Picture(Phase.PLAYING,null)
        moving -> Picture(Phase.MOVING,null)
        working&&task!=null -> Picture(Phase.WORKING,task)
        else -> Picture(Phase.CHOOSING,null)
    }
    fun encode(s:Snapshot):String=listOf("1",s.seed,s.place.name,s.phase.name,s.task?.name.orEmpty(),
        s.headingTo?.name.orEmpty(),if(s.pasture&&s.place==HouseZone.GARDEN)"1" else "0").joinToString("|")
    fun decode(raw:String?,seed:Long):Snapshot? {
        val pieces=raw?.split('|')?:return null
        if(pieces.size !in 6..7||pieces[0]!="1"||pieces[1].toLongOrNull()!=seed)return null
        val place=HouseZone.entries.find{it.name==pieces[2]}?:return null
        val phase=Phase.entries.find{it.name==pieces[3]}?:return null
        val task=IslandSandbox.Task.entries.find{it.name==pieces[4]}.takeIf{phase==Phase.WORKING}
        val destination=HouseZone.entries.find{it.name==pieces[5]}.takeIf{phase==Phase.MOVING}
        if(phase==Phase.WORKING&&task==null)return null
        return Snapshot(seed,place,phase,task,destination?.takeIf{it!=place},pasture=place==HouseZone.GARDEN&&pieces.getOrNull(6)=="1")
    }

    @Volatile private var latest:Snapshot?=null

    // Kept out of the progress save. It must never move the resident or advance time.
    class Store(context:Context){
        private val prefs=context.getSharedPreferences("island_resident_status",Context.MODE_PRIVATE)
        private var last:String?=prefs.getString("observation",null)
        private var sample:Snapshot?=null
        private var lastWrite:Long?=null
        private var savedSample:Snapshot?=null
        fun read(seed:Long)=latest?.takeIf{it.seed==seed}?:decode(prefs.getString("observation",null),seed)
        fun observe(s:Snapshot,now:Long){
            if(sample!=s){
                sample=s
                latest=s
            }
            val previous=lastWrite
            if(previous==null||now-previous>=400L)flush(now)
        }
        fun flush(now:Long){
            val s=sample?:return
            if(savedSample==s)return
            savedSample=s
            val encoded=encode(s)
            if(last!=encoded){
                last=encoded
                lastWrite=now
                prefs.edit().putString("observation",encoded).apply()
            }
        }
    }

    fun isPasture(place:HouseZone,world:RoomPoint,feeding:Boolean=false):Boolean {
        if(place!=HouseZone.GARDEN)return false
        val garden=IslandSurface.origin(HouseZone.GARDEN)
        val x=world.x-garden.x
        val d=world.d-garden.d
        return x in IslandCow.LEFT..IslandCow.RIGHT&&d in IslandCow.FRONT..IslandCow.BACK ||
            feeding&&kotlin.math.abs(x-IslandCow.GATE)<.75f&&d in (IslandCow.FRONT-1.15f)..IslandCow.FRONT
    }

    fun placeEmoji(zone:HouseZone?):String?=when(zone?.name){
        "SEA"->"🌊";"GARDEN"->"🌱";"FOREST"->"🌲";"RIVER"->"🏞️";"MOUNTAIN"->"⛰️"
        "CAVE"->"🪨";"HIDDEN_GROVE"->"🌿";"BEDROOM","KITCHEN"->"🏠";else->null
    }
}
