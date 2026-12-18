package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandCavePlayTest {
    @Test fun shelteredCaveHasThreeDistinctActivitiesAndReturnsToTheRefuge() {
        val origin=RoomPoint(.33f,8.18f)
        val run=requireNotNull(IslandLeisure.choose(HouseZone.CAVE,origin,3,4,true,true,true))
        assertEquals(IslandLeisure.Kind.CAVE_PLAY,run.kind)
        assertTrue(run.kind.weatherCover)
        assertFalse(IslandLeisure.canReplayCave(IslandLeisure.CAVE_REPLAY_SECONDS))
        assertTrue(IslandLeisure.canReplayCave(0f))
        val frames=(0..138).map{IslandLeisure.frame(run,it*.1f)}
        assertTrue(frames.all{it.point.x in -.68f.. .68f&&it.point.d in 7.55f..8.83f})
        assertEquals(setOf("💎","💧","🪨🎵"),frames.mapNotNull{it.cue}.toSet())
        assertTrue(frames.map{it.point}.toSet().size>10)
        assertTrue(frames.any{it.hop>.04f})
        assertEquals(origin,frames.last().point)
        assertNull(IslandLeisure.choose(HouseZone.CAVE,origin,3,4,true,false,false))
    }
}
