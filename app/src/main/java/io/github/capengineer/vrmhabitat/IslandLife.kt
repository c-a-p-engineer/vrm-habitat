package io.github.capengineer.vrmhabitat

internal object IslandLife {
    enum class Phase(val durationMs:Long) {
        SEED(4000), WATER(4500), GROW(20000), HARVEST(4000), COOK(6000), EAT(4000)
    }
    data class State(val phase:Phase=Phase.SEED,val elapsedMs:Long=0L,val cycle:Int=0) {
        val progress get()=(elapsedMs.toFloat()/phase.durationMs).coerceIn(0f,1f)
    }
    fun advance(state:State,deltaMs:Long,eligible:Boolean,onTask:Boolean):State {
        if(!eligible||(!onTask&&state.phase!=Phase.GROW)||deltaMs<=0L)return state
        val next=state.elapsedMs.coerceIn(0L,state.phase.durationMs-1)+deltaMs.coerceAtMost(250L)
        if(next<state.phase.durationMs)return state.copy(elapsedMs=next)
        val end=state.phase==Phase.EAT
        return State(if(end)Phase.SEED else Phase.entries[state.phase.ordinal+1],0L,
            if(end&&state.cycle<Int.MAX_VALUE)state.cycle+1 else state.cycle)
    }
    fun encode(s:State)="1:${s.phase.name}:${s.elapsedMs}:${s.cycle}"
    fun decode(raw:String?):State {
        if(raw==null||raw.length>96)return State()
        val p=raw.split(':')
        if(p.size!=4||p[0]!="1")return State()
        val phase=Phase.entries.firstOrNull{it.name==p[1]}?:return State()
        val elapsed=p[2].toLongOrNull()?.takeIf{it in 0 until phase.durationMs}?:return State()
        val cycle=p[3].toIntOrNull()?.takeIf{it>=0}?:return State()
        return State(phase,elapsed,cycle)
    }
    @Synchronized fun saveIfCurrent(expected:State,next:State,readRaw:()->String?,writeRaw:(String)->Boolean):Boolean {
        if(decode(readRaw())!=expected)return false
        return writeRaw(encode(next))
    }
}
