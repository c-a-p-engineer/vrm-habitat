package io.github.capengineer.vrmhabitat

/** Optional island life signals. No deprivation, offline catch-up, or required special drops. */
internal object IslandProvisions {
    enum class Intensity(val units: Int) { REST(1), LIGHT(2), HEAVY(4), PLAY(5) }
    enum class Action { REST, FORAGE, FISH, DRIFT, MEAL, TRY_FIRE, CRAFT_KNIFE, WORK, EXPLORE }
    enum class Event { BEES, CRAB, BIG_FISH }
    enum class Drift { BOARD, ROPE, BOTTLE }
    enum class Place { ANY, WOODS, BEACH, OTHER }
    data class State(
        val reserve: Long = 750_000L,
        val eventCooldownMs: Long = 180_000L,
        val lastEvent: Event? = null,
        val fish: Int = 0,
        val fruit: Int = 0,
        val fire: Boolean = false,
        val dryTinder: Boolean = false,
        val knife: Boolean = false,
        val board: Int = 0,
        val rope: Int = 0,
        val driftCount: Int = 0,
    ) {
        val satiety: Int get() = (reserve / 10_000L).toInt()
        val hungry: Boolean get() = reserve <= 420_000L
    }
    data class Outcome(val state: State, val event: Event? = null, val line: String? = null, val drift: Drift? = null)

    fun tick(s: State, dtMs: Long, visible: Boolean, intensity: Intensity, activePersonality: Boolean): State {
        if (!visible || dtMs <= 0L) return s
        val dt = dtMs.coerceAtMost(1_000L)
        val rate = intensity.units + if (activePersonality && intensity != Intensity.REST) 1 else 0
        return s.copy(reserve = (s.reserve - dt * rate).coerceAtLeast(0L),
            eventCooldownMs = (s.eventCooldownMs - dt).coerceAtLeast(0L))
    }

    fun onBoundary(s: State, action: Action, raining: Boolean, seed: Long, place: Place = Place.ANY): Outcome {
        val roll = Math.floorMod(seed xor (seed ushr 32), 100L).toInt()
        val eligible = when (action) {
            Action.EXPLORE -> when {
                raining -> null
                roll < 8 && (place == Place.WOODS || place == Place.ANY) -> Event.BEES
                roll < 14 && (place == Place.BEACH || (place == Place.ANY && roll >= 8)) -> Event.CRAB
                else -> null
            }
            Action.FISH -> if (!raining && roll < 10) Event.BIG_FISH else null
            else -> null
        }
        val event = eligible?.takeIf { s.eventCooldownMs == 0L && it != s.lastEvent }
        if (event != null) {
            val line = when (event) {
                Event.BEES -> "蜂だ！ 少し離れよう。"
                Event.CRAB -> "カニが枝を持ってった。あ、置いてくれた。"
                Event.BIG_FISH -> "大物は逃げちゃった。小さい魚は釣れたよ。"
            }
            // The encounter is only a side event; it cannot take away supplies or catch.
            val caught = if (action == Action.FISH) (s.fish + 1).coerceAtMost(9) else s.fish
            return Outcome(s.copy(lastEvent = event, eventCooldownMs = 180_000L, fish = caught), event, line)
        }
        return when (action) {
            Action.FORAGE -> Outcome(s.copy(fruit = (s.fruit + 1).coerceAtMost(9)))
            Action.FISH -> Outcome(s.copy(fish = (s.fish + 1).coerceAtMost(9)), line = if (!s.fire) "魚は持ち帰ろう。まだ火がないからね。" else null)
            Action.DRIFT -> {
                val item = Drift.entries[s.driftCount % Drift.entries.size]
                val next = s.copy(driftCount = (s.driftCount + 1) % Drift.entries.size)
                when (item) {
                    Drift.BOARD -> Outcome(next.copy(board = (s.board + 1).coerceAtMost(9)), line = "漂着板だ。雨よけに使えそう。", drift = item)
                    Drift.ROPE -> Outcome(next.copy(rope = (s.rope + 1).coerceAtMost(9)), line = "ロープ片だ。道具を結べそう。", drift = item)
                    Drift.BOTTLE -> Outcome(next, line = "空き瓶だ。花を一輪飾ろうかな。", drift = item)
                }
            }
            Action.MEAL -> when {
                s.fire && s.fish > 0 -> Outcome(s.copy(fish = s.fish - 1, reserve = 1_000_000L),
                    line = if (s.knife) "魚を下ごしらえして、今日は汁物に。" else "今日は焼き魚にしよう。")
                s.fruit > 0 -> Outcome(s.copy(fruit = s.fruit - 1, reserve = 960_000L), line = "木の実を食べてひと休み。")
                else -> Outcome(s.copy(reserve = 900_000L), line = "近くで食べられる木の実を見つけた。")
            }
            Action.TRY_FIRE -> when {
                s.fire -> Outcome(s)
                raining && !s.dryTinder -> Outcome(s.copy(dryTinder = true),
                    line = "火口が湿ってつかない。雨よけで乾かしておこう。")
                else -> Outcome(s.copy(fire = true), line = "火がついた！ これで温かいものが食べられる。")
            }
            Action.CRAFT_KNIFE -> if (s.knife) Outcome(s) else Outcome(s.copy(knife = true), line = "石の刃ができた。調理にも使えそう。")
            else -> Outcome(s, line = if (s.hungry && action == Action.WORK) "ひと仕事したら、ごはんにしよう。" else null)
        }
    }

    fun encode(s: State): String = listOf("1", s.reserve, s.eventCooldownMs, s.lastEvent?.name ?: "-", s.fish,
        s.fruit, s.fire, s.dryTinder, s.knife, s.board, s.rope, s.driftCount).joinToString("|")

    fun decode(raw: String?): State = runCatching {
        val x = raw?.takeIf { it.length <= 200 }?.split('|') ?: return State()
        require(x.size == 12 && x[0] == "1")
        fun count(i: Int) = x[i].toInt().also { require(it in 0..9) }
        State(x[1].toLong().also { require(it in 0L..1_000_000L) },
            x[2].toLong().also { require(it in 0L..180_000L) },
            if (x[3] == "-") null else Event.valueOf(x[3]), count(4), count(5), x[6].toBooleanStrict(),
            x[7].toBooleanStrict(), x[8].toBooleanStrict(), count(9), count(10),
            x[11].toInt().also { require(it in Drift.entries.indices) })
    }.getOrDefault(State())
}
