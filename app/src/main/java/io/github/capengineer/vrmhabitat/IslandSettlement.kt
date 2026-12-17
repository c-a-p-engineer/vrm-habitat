package io.github.capengineer.vrmhabitat

internal object IslandSettlement {
    enum class Phase(val dwell: Long) { LEGACY(0), BEACH(1200), SCOUT(1800), BRANCH(2000), STONE(1800), STAKE(2600), READY(0) }
    data class State(val phase: Phase, val elapsed: Long = 0L) {
        val isNew get() = phase != Phase.LEGACY
        val surveying get() = phase.ordinal in Phase.BEACH.ordinal..Phase.STAKE.ordinal
    }
    data class Spot(val zone: HouseZone, val point: RoomPoint)
    fun initial(legacy: Boolean) = State(if (legacy) Phase.LEGACY else Phase.BEACH)
    fun target(s: State, raining: Boolean) = when {
        raining -> Spot(HouseZone.CAVE, RoomPoint(.33f, 8.18f))
        s.phase == Phase.BEACH -> Spot(HouseZone.SEA, RoomPoint(-.28f, 7.12f))
        s.phase == Phase.SCOUT -> Spot(HouseZone.FOREST, RoomPoint(.34f, 7.30f))
        s.phase == Phase.BRANCH -> Spot(HouseZone.FOREST, RoomPoint(-.61f, 7.60f))
        s.phase == Phase.STONE -> Spot(HouseZone.RIVER, RoomPoint(-.36f, 7.02f))
        else -> Spot(HouseZone.GARDEN, RoomPoint(-.58f, 8.45f))
    }
    fun advance(s: State, delta: Long, visible: Boolean, arrived: Boolean, raining: Boolean): State {
        if (!s.surveying || !visible || !arrived || raining || delta <= 0L) return s
        val n = s.elapsed + delta.coerceAtMost(200L)
        return if (n < s.phase.dwell) s.copy(elapsed = n) else State(Phase.entries[s.phase.ordinal + 1])
    }
    fun encode(s: State) = listOf("1",s.phase.name,s.elapsed.toString()).joinToString(":")
    fun decode(raw: String?, legacy: Boolean): State {
        val parts = raw?.takeIf { it.length <= 50 }?.split(':') ?: return initial(legacy)
        if (parts.size != 3 || parts[0] != "1") return initial(legacy)
        val phase = Phase.entries.firstOrNull { it.name == parts[1] } ?: return initial(legacy)
        val elapsed = parts[2].toLongOrNull()?.takeIf { it in 0L until maxOf(1L, phase.dwell) } ?: return initial(legacy)
        return State(phase, elapsed)
    }
}
