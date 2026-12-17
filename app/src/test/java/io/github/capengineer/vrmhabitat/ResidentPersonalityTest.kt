package io.github.capengineer.vrmhabitat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResidentPersonalityTest {
    @Test fun outdoorsIsPreferredWithoutForcingGarden() {
        fun visits(p: ResidentPersonality) = (0..99).count { PersonalityChoices.visitsGarden(p, it) }
        assertTrue(visits(ResidentPersonality.OUTDOOR) > visits(ResidentPersonality.CURIOUS))
        assertTrue(visits(ResidentPersonality.CURIOUS) > visits(ResidentPersonality.BALANCED))
        assertTrue(visits(ResidentPersonality.BALANCED) > visits(ResidentPersonality.CHILL))
        assertTrue(ResidentPersonality.values().all { visits(it) in 1..99 })
    }
    @Test fun sameGardenOffersDifferentBehavior() {
        fun mostLikely(p: ResidentPersonality) = (0..99).map {
            PersonalityChoices.gardenPastime(p, it)
        }.groupingBy { it }.eachCount().maxByOrNull { it.value }!!.key
        assertEquals(GardenPastime.BALL, mostLikely(ResidentPersonality.OUTDOOR))
        assertEquals(GardenPastime.SUN, mostLikely(ResidentPersonality.CHILL))
        assertEquals(GardenPastime.BUTTERFLY, mostLikely(ResidentPersonality.CURIOUS))
    }
    @Test fun storedPreferenceFallsBackAndDraftRollIsStable() {
        assertEquals(ResidentPersonality.BALANCED, ResidentPersonality.fromStored("unknown"))
        assertEquals(ResidentPersonality.CHILL, ResidentPersonality.fromStored("CHILL"))
        assertEquals(PersonalityChoices.roll(23, 310), PersonalityChoices.roll(23, 310))
        assertTrue((0..100).all { PersonalityChoices.roll(it, 310) in 0..99 })
    }
    @Test fun nighttimeChoiceDoesNotDependOnPersonality() {
        ResidentPersonality.values().forEach {
            val routine = HomeRoutine()
            assertEquals(HomeActivity.SLEEP, routine.update(240f, 23, 4, personality = it).activity)
            assertEquals(HomeActivity.SLEEP, routine.update(255f, 0, 5, personality = it).activity)
        }
    }
    @Test fun bedtimeGestureOnlyOnTransitionAndDemoCoversEveryPlayStation() {
        val routine = HomeRoutine()
        routine.update(160f, 20, 2)
        assertEquals(HomeActivity.GOODNIGHT, routine.update(161f, 21, 2).activity)
        assertEquals(HomeActivity.SLEEP, routine.update(168f, 21, 2).activity)
        val seen = (0..82).map { routine.update(it.toFloat(), 0, 2, demo = true).activity }.toSet()
        assertEquals(HomeActivity.values().toSet(), seen)
    }
    @Test fun previewUsesScheduleTargetButDoesNotChangeObservedZone() {
        val routine = HomeRoutine()
        routine.update(0f, 0, 1, demo = true)
        val preview = routine.preview(HouseZone.BEDROOM, HomeActivity.SLEEP, 3f)
        assertEquals(RoomPoint(-1.30f, 9.25f), preview.target)
        assertEquals(3f, preview.time, .001f)
        assertTrue(routine.update(36f, 0, 1, demo = true).changedZone)
    }
}
