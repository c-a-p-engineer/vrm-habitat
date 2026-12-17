package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test

class IslandSkyCoverTest {
    @Test fun bothWetKindsCoverDiscAndStarsAtNightAndNoon() {
        for(kind in listOf(IslandWeather.Kind.RAIN,IslandWeather.Kind.STORM))
            for(hour in listOf(1f,12f)) {
                val sky=DaySky.at(hour)
                val f=IslandWeather.shade(sky,kind)
                assertEquals(0f,f.bodyVisibility,0f)
                assertEquals(0f,f.star,0f)
                assertEquals(sky.moon,f.moon)
                assertEquals(sky.moonMix,f.moonMix,0f)
            }
    }
    @Test fun noNightMoonOnAnyFrameWithRainAndClearRestoresIt() {
        val night=DaySky.at(1f)
        val state=IslandWeather.Transition()
        val first=state.advance(night,IslandWeather.Kind.STORM,.1f)
        assertTrue(first.bodyVisibility<1f)
        assertTrue(first.bodyVisibility>0f)
        assertEquals(0f,state.rain,0f)
        for(kind in listOf(IslandWeather.Kind.STORM,IslandWeather.Kind.CLEAR))repeat(30) {
            val sky=state.advance(night,kind,.1f)
            if(state.rain>0f) {
                assertEquals(0f,sky.bodyVisibility,0f)
                assertEquals(0f,sky.star,0f)
            }
        }
        assertEquals(night,state.advance(night,IslandWeather.Kind.CLEAR,.1f))
    }
}

