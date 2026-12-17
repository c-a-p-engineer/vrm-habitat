package io.github.capengineer.vrmhabitat

enum class HouseZone { LIVING, BEDROOM, KITCHEN, GARDEN, FOREST, RIVER, SEA, MOUNTAIN, CAVE, HIDDEN_GROVE }
enum class HomeActivity { BALL, PEEK, READ, GAME, GOODNIGHT, SLEEP, STRETCH, KITCHEN_REACH, BUTTERFLY, GARDEN_BALL, SUN, IDLE }

data class HomeCue(val zone: HouseZone, val activity: HomeActivity, val target: RoomPoint,
                   val time: Float, val changedZone: Boolean, val fade: Float)

class HomeRoutine {
    private var lastZone: HouseZone? = null

    private var lastNight: Boolean? = null
    private var nightStartedAt: Float? = null
    private var lastDemo: Boolean? = null

    fun reset() {
        lastZone = null
        lastNight = null
        nightStartedAt = null
        lastDemo = null
    }

    fun update(elapsed: Float, hour: Int, day: Int, demo: Boolean = false,
               personality: ResidentPersonality = ResidentPersonality.BALANCED): HomeCue {
        val time = elapsed.takeIf(Float::isFinite)?.coerceAtLeast(0f) ?: 0f
        if (lastDemo != demo) reset()
        lastDemo = demo
        val localHour = Math.floorMod(hour, 24)
        val night = localHour >= 21 || localHour < 7
        if (!demo && night && lastNight == false) nightStartedAt = time
        if (!night) nightStartedAt = null
        lastNight = night
        val bedtime = nightStartedAt?.let { time - it }
        val slot = when {
            demo -> demoSlot(time)
            bedtime != null && bedtime >= 0f && bedtime < 7f ->
                Triple(HouseZone.BEDROOM, HomeActivity.GOODNIGHT, bedtime)
            else -> dailySlot(time, localHour, day, personality)
        }
        val changed = lastZone != null && lastZone != slot.first
        lastZone = slot.first
        return cue(slot.first, slot.second, slot.third, changed)
    }

    /** Isolated preview: does not advance the schedule or its transition state. */
    fun preview(zone: HouseZone, activity: HomeActivity, time: Float): HomeCue =
        cue(zone, activity, time.takeIf(Float::isFinite)?.coerceAtLeast(0f) ?: 0f, false)

    private fun cue(zone: HouseZone, activity: HomeActivity, time: Float, changed: Boolean): HomeCue {
        val p = when (activity) {
            HomeActivity.BALL, HomeActivity.IDLE -> RoomPoint(0f, 6f)
            HomeActivity.PEEK -> RoomPoint(.9f, 5.15f)
            HomeActivity.READ, HomeActivity.GAME -> RoomPoint(0f, 10f)
            HomeActivity.GOODNIGHT -> RoomPoint(-.55f, 8.65f)
            HomeActivity.SLEEP, HomeActivity.STRETCH -> RoomPoint(-1.30f, 9.25f)
            HomeActivity.KITCHEN_REACH -> RoomPoint(.52f, 8.60f)
            HomeActivity.GARDEN_BALL -> RoomPoint(0f, 6f)
            HomeActivity.SUN -> RoomPoint(-.68f, 7.1f)
            HomeActivity.BUTTERFLY -> RoomPoint(kotlin.math.sin(time * .9f) * .90f, 6.7f + kotlin.math.cos(time * .75f) * .52f)
        }
        return HomeCue(zone, activity, p, time, changed, (1f - time / .5f).coerceIn(0f, 1f))
    }

    private fun demoSlot(time: Float): Triple<HouseZone, HomeActivity, Float> {
        val t = time % 83f
        return when {
            t < 8f -> Triple(HouseZone.LIVING, HomeActivity.BALL, t)
            t < 12f -> Triple(HouseZone.LIVING, HomeActivity.PEEK, t - 8f)
            t < 20f -> Triple(HouseZone.LIVING, HomeActivity.READ, t - 12f)
            t < 28f -> Triple(HouseZone.LIVING, HomeActivity.GAME, t - 20f)
            t < 35f -> Triple(HouseZone.BEDROOM, HomeActivity.GOODNIGHT, t - 28f)
            t < 43f -> Triple(HouseZone.BEDROOM, HomeActivity.SLEEP, t - 35f)
            t < 48f -> Triple(HouseZone.BEDROOM, HomeActivity.STRETCH, t - 43f)
            t < 56f -> Triple(HouseZone.GARDEN, HomeActivity.GARDEN_BALL, t - 48f)
            t < 64f -> Triple(HouseZone.GARDEN, HomeActivity.BUTTERFLY, t - 56f)
            t < 72f -> Triple(HouseZone.GARDEN, HomeActivity.SUN, t - 64f)
            t < 79f -> Triple(HouseZone.KITCHEN, HomeActivity.KITCHEN_REACH, t - 72f)
            else -> Triple(HouseZone.LIVING, HomeActivity.IDLE, t - 79f)
        }
    }

    private fun dailySlot(time: Float, hour: Int, day: Int, personality: ResidentPersonality): Triple<HouseZone, HomeActivity, Float> {
        if (hour >= 21 || hour < 7) {
            return Triple(HouseZone.BEDROOM, HomeActivity.SLEEP, time)
        }
        if (hour == 7 && time < 6f) return Triple(HouseZone.BEDROOM, HomeActivity.STRETCH, time)
        val slot = (time / 24f).toInt() + hour * 233 + day * 49213
        val t = time % 24f
        if (hour in 8..18 && PersonalityChoices.visitsGarden(personality, PersonalityChoices.roll(slot, 0x456AA))) {
            val activity = when (PersonalityChoices.gardenPastime(personality, PersonalityChoices.roll(slot, 0x728AC))) {
                GardenPastime.BALL -> HomeActivity.GARDEN_BALL
                GardenPastime.BUTTERFLY -> HomeActivity.BUTTERFLY
                GardenPastime.SUN -> HomeActivity.SUN
            }
            return Triple(HouseZone.GARDEN, activity, t)
        }
        val r = PersonalityChoices.roll(slot, 0x254CD)
        if (r < 15) return Triple(HouseZone.KITCHEN, HomeActivity.KITCHEN_REACH, t)
        val action = when {
            r < 34 -> HomeActivity.BALL
            r < 43 -> HomeActivity.PEEK
            r < (if (personality == ResidentPersonality.CHILL) 80 else 67) -> HomeActivity.READ
            else -> HomeActivity.GAME
        }
        return Triple(HouseZone.LIVING, if (t < 9f) action else HomeActivity.IDLE, t)
    }
}
