package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test

class DaySkyTest {
    @Test fun daytimeSunMovesEastToWestAndRisesAtNoon(){
        val dawn=DaySky.at(6.35f);val noon=DaySky.at(12f);val dusk=DaySky.at(18f)
        assertFalse(dawn.moon||noon.moon||dusk.moon)
        assertTrue(dawn.x<noon.x&&noon.x<dusk.x&&noon.y>dawn.y&&noon.y>dusk.y)
        assertTrue(setOf(dawn.horizon,noon.horizon,dusk.horizon).size==3)
    }
    @Test fun moonAndStarsFollowLocalNightAndWrap(){
        assertTrue(DaySky.at(23f).moon)
        assertTrue(DaySky.at(0f).star>.99f)
        assertEquals(DaySky.at(23f),DaySky.at(-1f))
        assertEquals(DaySky.at(0f),DaySky.at(24f))
        assertEquals(DaySky.at(12f),DaySky.at(Float.NaN))
    }
}
