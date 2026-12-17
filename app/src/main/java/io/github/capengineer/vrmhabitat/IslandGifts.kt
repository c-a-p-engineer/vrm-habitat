package io.github.capengineer.vrmhabitat

internal object IslandGifts {
    const val WINDOW_MS = 86_400_000L
    const val FIRST_MS = 30_000L
    const val SECOND_MS = 300_000L
    const val MAX_TICK_MS = 30_000L

    enum class Gift(val cost:Int) { BALL(1), FISHING_ROD(2), LANTERN(2), FRUIT_PACK(1), MATERIAL_PACK(2) }
    val catalog=listOf(Gift.FRUIT_PACK,Gift.MATERIAL_PACK)

    data class State(
        val points:Int = 0, val visibleMs:Long = 0L, val windowStart:Long = -1L,
        val lastElapsed:Long = -1L, val boot:Int = -1, val gifts:Set<Gift> = emptySet()
    )

    fun accrue(s:State, eligibleMs:Long, elapsedMs:Long, bootCount:Int):State {
        if (eligibleMs <= 0L || elapsedMs < 0L) return s
        val newClock = s.windowStart < 0L || elapsedMs < s.lastElapsed ||
            (bootCount >= 0 && s.boot >= 0 && bootCount != s.boot)
        // A reboot must not issue a fresh quota. Carry accrued time to a trustworthy window.
        val start = if (newClock) elapsedMs else s.windowStart
        val rollover = !newClock && elapsedMs - start >= WINDOW_MS
        val nextStart = if (rollover) elapsedMs - (elapsedMs - start) % WINDOW_MS else start
        val prior = if (rollover) 0L else s.visibleMs.coerceIn(0L, SECOND_MS)
        val step = if (newClock || s.lastElapsed < 0L) eligibleMs.coerceIn(0L, MAX_TICK_MS)
            else eligibleMs.coerceIn(0L, minOf(MAX_TICK_MS, (elapsedMs - s.lastElapsed).coerceAtLeast(0L)))
        val currentStep = if (rollover) minOf(step, elapsedMs - nextStart) else step
        val next = (prior + currentStep).coerceAtMost(SECOND_MS)
        fun level(n:Long)=if (n >= SECOND_MS) 2 else if (n >= FIRST_MS) 1 else 0
        return s.copy(
            points = (s.points.coerceIn(0,99) + level(next) - level(prior)).coerceAtMost(99),
            visibleMs = next, windowStart = nextStart, lastElapsed = elapsedMs,
            boot = if (bootCount >= 0) bootCount else if (newClock) -1 else s.boot
        )
    }

    fun redeem(s:State,g:Gift):State = if (g !in catalog || g in s.gifts || s.points < g.cost) s
        else s.copy(points=s.points-g.cost,gifts=s.gifts+g)
}

