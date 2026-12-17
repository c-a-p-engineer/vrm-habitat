package io.github.capengineer.vrmhabitat

internal object IslandFounding {
    enum class Phase(val ms:Long) { BEACH(900), SCOUT(1800), BRANCH(1700), STONE(1700), MAKE_AXE(2300), CHOP(3100),
        HOUSE(0), BRIDGE(5400), CROSS(1600), FREE(0) }
    data class Spot(val zone:HouseZone,val point:RoomPoint)
    data class State(val seed:Long,val hasHome:Boolean,val phase:Phase,val elapsed:Long=0L) {
        val bridgeReady get()=phase==Phase.CROSS||phase==Phase.FREE
        val directing get()=phase!=Phase.HOUSE&&phase!=Phase.FREE
    }
    private fun pick(seed:Long,salt:Long,size:Int):Int {
        val z=seed+salt;val x=(z xor (z ushr 33))*-49064778989728563L
        return Math.floorMod(x xor (x ushr 29),size.toLong()).toInt()
    }
    fun start(seed:Long,hasHome:Boolean)=State(seed,hasHome,if(hasHome)Phase.BRANCH else Phase.BEACH)
    fun beach(s:State)=RoomPoint(listOf(-.24f,0f,.28f)[pick(s.seed,41,3)],7.12f)
    fun plotZone(s:State)=if(pick(s.seed,173,3)==0)HouseZone.SEA else HouseZone.GARDEN
    fun plotOffset(s:State)=listOf(-.20f,0f,.19f)[pick(s.seed,97,3)]
    fun plot(s:State)=RoomPoint(-.58f+plotOffset(s),8.45f)
    fun target(s:State,raining:Boolean=false):Spot {
        if(raining&&s.directing)return Spot(HouseZone.CAVE,RoomPoint(.33f,8.18f))
        return when(s.phase){
            Phase.BEACH->Spot(HouseZone.SEA,beach(s))
            Phase.SCOUT->Spot(plotZone(s),plot(s).copy(d=7.55f))
            Phase.BRANCH->Spot(HouseZone.FOREST,RoomPoint(-.44f,7.63f))
            Phase.STONE->Spot(HouseZone.RIVER,RoomPoint(-.36f,7.02f))
            Phase.MAKE_AXE,Phase.HOUSE,Phase.FREE->Spot(plotZone(s),plot(s))
            Phase.CHOP->Spot(HouseZone.FOREST,RoomPoint(-.61f,7.60f))
            Phase.BRIDGE->Spot(HouseZone.RIVER,RoomPoint(-.15f,7.90f))
            Phase.CROSS->Spot(HouseZone.RIVER,RoomPoint(2.39f,7.90f))
        }
    }
    fun advance(s:State,dt:Long,eligible:Boolean,arrived:Boolean,raining:Boolean,houseBuilt:Boolean=false):State {
        if(!eligible||raining||s.phase==Phase.FREE||dt<=0)return s
        if(s.phase==Phase.HOUSE)return if(s.hasHome||houseBuilt)s.copy(phase=Phase.BRIDGE,elapsed=0) else s
        if(!arrived)return s
        val n=s.elapsed+dt.coerceAtMost(200L)
        return if(n<s.phase.ms)s.copy(elapsed=n) else s.copy(phase=Phase.entries[s.phase.ordinal+1],elapsed=0)
    }
    fun encode(s:State)=listOf("1",s.seed,s.hasHome,s.phase,s.elapsed).joinToString(":")
    fun decode(raw:String?):State? {
        val p=raw?.takeIf{it.length<=100}?.split(':')?:return null
        if(p.size!=5||p[0]!="1")return null
        val seed=p[1].toLongOrNull()?:return null
        val home=p[2].toBooleanStrictOrNull()?:return null
        val phase=Phase.entries.firstOrNull{it.name==p[3]}?:return null
        val elapsed=p[4].toLongOrNull()?.takeIf{it in 0L until maxOf(1L,phase.ms)}?:return null
        if(home&&phase.ordinal<Phase.BRANCH.ordinal)return null
        return State(seed,home,phase,elapsed)
    }
}
