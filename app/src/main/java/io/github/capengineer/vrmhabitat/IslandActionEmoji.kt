package io.github.capengineer.vrmhabitat

/** Wall-only, short action cues. Human-readable detail belongs in settings and the journal. */
internal class IslandActionEmoji {
    enum class Mode { OFF, SLEEP, DETOUR, SHELTER, SUCCESS, RETURN, WORK, TRAVEL }
    private var lastTask: IslandSandbox.Task? = null
    private var lastMode = Mode.OFF
    private var lastSince = 0L
    private var lastPlace: HouseZone? = null

    fun sample(now: Long, task: IslandSandbox.Task?, mode: Mode, place: HouseZone? = null): SpeechCue? {
        val identity = if (mode == Mode.WORK || mode == Mode.TRAVEL) task else null
        val area = place.takeIf { mode==Mode.TRAVEL || mode==Mode.WORK }
        if (lastMode != mode || lastTask != identity || lastPlace != area || now < lastSince) {
            lastMode = mode
            lastTask = identity
            lastPlace = area
            lastSince = now
        }
        val action = icon(mode, identity) ?: return null
        val placeCue = IslandResidentStatus.placeEmoji(area).orEmpty()
        val combo = if (mode==Mode.TRAVEL) action+placeCue else placeCue+action
        val label = if(glyphCount(combo)>0) combo else action
        val age = now - lastSince
        if (age >= SHOW_MS) return null
        return SpeechCue(label, (.94f * minOf(1f, (SHOW_MS - age) / 320f)).coerceIn(0f, .94f))
    }

    companion object {
        const val SHOW_MS = 1650L
        private val approvedGlyphs = "💤🌉👣☔✨🚣🌳🪓🪵🎣🍽🔥🐄🌿🌱🏠🔨⛏🐦🎈🛠🧭🐗💨🐝💢♥❤❗💡🫧🌧🏃🐟🌊🦀⚡🪨🌸🌲🏞⛰🎋🏹🐔".codePoints().toArray().toSet()

        /** Return 0 unless the entire world bubble consists of 1–3 known emoji. */
        fun glyphCount(text: String): Int {
            var offset = 0
            var count = 0
            var canUseSelector = false
            while (offset < text.length) {
                val cp = text.codePointAt(offset)
                offset += Character.charCount(cp)
                if (cp == 0xFE0F) {
                    if (!canUseSelector) return 0
                    canUseSelector = false
                } else {
                    if (cp !in approvedGlyphs || ++count > 3) return 0
                    canUseSelector = true
                }
            }
            return count
        }

        fun icon(mode: Mode, task: IslandSandbox.Task?): String? = when(mode) {
            Mode.OFF -> null
            Mode.SLEEP -> "💤"
            Mode.DETOUR -> "🌉👣"
            Mode.SHELTER -> "☔"
            Mode.SUCCESS -> "✨"
            Mode.RETURN -> "🚣"
            Mode.TRAVEL -> "👣"
            Mode.WORK -> when (task?.name) {
                "CHOP", "MAKE_AXE", "MEND_AXE" -> "🌳🪓"
                "GATHER_BAMBOO" -> "🎋🪓"
                "BRANCH", "HAUL_LOGS", "SAW_PLANKS", "CUT_STAKES", "DRIFTWOOD" -> "🪵"
                "FISH", "BOAT_FISH" -> "🎣"
                "EXPLORE_SEA_CAVE" -> "🚣🪨"
                "EAT" -> "🍽️"
                "MAKE_BOW" -> "🪵🏹"
                "GATHER_CRAB" -> "🦀"
                "GATHER_BIRD" -> "🐦"
                "FIRST_FIRE", "BUILD_HEARTH", "BUILD_STOVE", "COOK_FISH", "COOK_GAME" -> "🔥"
                "FEED_COW" -> "🐄🌿"
                "GATHER_GRASS", "DRY_HAY", "GATHER_LEAVES", "DRY_LEAVES", "FIBER" -> "🌿"
                "PLANT", "FARM", "FORAGE" -> "🌱"
                "FOUNDATION", "WALLS", "ROOF", "FRAME_HUT", "HUT_UPGRADE", "LEAF_SHELTER", "BUILD_LEAN_TO",
                "REPAIR_HUT" -> "🏠🔨"
                "CROSS", "REPAIR_BRIDGE", "BRIDGE_DECK", "BRIDGE_RAILS", "DETOUR" -> "🌉"
                "CAVE_DIG", "STONE", "PEBBLES", "SPLIT_STONE", "GATHER_CLAY" -> "⛏️"
                "BUILD_DOCK", "BUILD_BOAT" -> "🚣"
                "LOOK_BIRDS" -> "🐦"
                "TOY" -> "🎈"
                "CLEAR_LAND", "MAKE_KNIFE" -> "🛠️"
                "SURVEY", "EXPLORE_FARBANK", "EXPLORE_GROVE" -> "🧭"
                null, "READ_NEWS", "REST", "WANDER" -> null
                else -> "🔨"
            }
        }
    }
}
