package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandProvisionsTest {
    private val p = IslandProvisions

    @Test fun onlyVisibleTimeIsChargedAndActivityMatters() {
        val start = IslandProvisions.State()
        val idle = p.tick(start, 1000, true, IslandProvisions.Intensity.REST, true)
        val play = p.tick(start, 1000, true, IslandProvisions.Intensity.PLAY, true)
        assertTrue(play.reserve < idle.reserve)
        assertEquals(start, p.tick(start, 60000, false, IslandProvisions.Intensity.PLAY, true))
    }

    @Test fun wetFireThenCookingAndSaveRoundtrip() {
        val start = IslandProvisions.State(fish=1)
        val wet = p.onBoundary(start, IslandProvisions.Action.TRY_FIRE, true, 0).state
        assertFalse(wet.fire)
        val dry = p.onBoundary(wet, IslandProvisions.Action.TRY_FIRE, true, 0).state
        assertTrue(dry.fire)
        val meal = p.onBoundary(dry, IslandProvisions.Action.MEAL, false, 0).state
        assertEquals(0, meal.fish)
        assertEquals(100, meal.satiety)
        assertEquals(meal, p.decode(p.encode(meal)))
        assertEquals(IslandProvisions.State(), p.decode("corrupted"))
    }

    @Test fun eventsOnlyAtBoundaryAndNotBackToBack() {
        val start = IslandProvisions.State(eventCooldownMs=0, fruit=3)
        val bees = p.onBoundary(start, IslandProvisions.Action.EXPLORE, false, 0)
        assertEquals(IslandProvisions.Event.BEES, bees.event)
        assertEquals(3, bees.state.fruit)
        assertNull(p.onBoundary(bees.state, IslandProvisions.Action.EXPLORE, false, 0).event)
        assertNull(p.onBoundary(start, IslandProvisions.Action.WORK, false, 0).event)
        assertNull(p.onBoundary(start, IslandProvisions.Action.EXPLORE, true, 0).event)
    }

    @Test fun driftNeverBlocksOrdinaryMeal() {
        val start = IslandProvisions.State()
        val first = p.onBoundary(start, IslandProvisions.Action.DRIFT, false, 0)
        val second = p.onBoundary(first.state, IslandProvisions.Action.DRIFT, false, 0)
        assertEquals(IslandProvisions.Drift.BOARD, first.drift)
        assertEquals(IslandProvisions.Drift.ROPE, second.drift)
        assertTrue(p.onBoundary(start, IslandProvisions.Action.MEAL, false, 0).state.satiety > start.satiety)
    }
}
