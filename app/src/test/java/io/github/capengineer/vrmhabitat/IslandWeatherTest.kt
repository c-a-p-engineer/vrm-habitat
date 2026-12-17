package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandWeatherTest {
    @Test fun sameHabitatTimeAndDateReproduceSameForecast() {
        assertEquals(IslandWeather.at(5,0),IslandWeather.at(4,1440))
        assertEquals(IslandWeather.at(4,1439),IslandWeather.at(5,-1))
        repeat(365){day->
            assertEquals(IslandWeather.Kind.CLEAR,IslandWeather.at(day,7*60))
            val values=(0..1439).map{IslandWeather.at(day,it)}
            assertTrue(values.zipWithNext().count{(a,b)->a!=b}<=6)
        }
    }

    @Test fun stormIsRareAndAllFourKindsOccur() {
        val values=(1..365).flatMap{day->(0..1439 step 20).map{IslandWeather.at(day,it)}}
        assertEquals(IslandWeather.Kind.entries.toSet(),values.toSet())
        assertTrue(values.count{it==IslandWeather.Kind.STORM}<values.count{it==IslandWeather.Kind.RAIN})
        assertTrue(values.count{it==IslandWeather.Kind.STORM}<values.size/12)
    }

    @Test fun tintPreservesNightCelestialMixAndGraduallyClearsRain() {
        val normal=DaySky.at(1f)
        val transition=IslandWeather.Transition()
        val storm=transition.advance(normal,IslandWeather.Kind.STORM,.1f)
        assertTrue(storm.moon)
        assertEquals(normal.moonMix,storm.moonMix,0f)
        assertTrue(storm.star<normal.star)
        assertTrue(transition.rain in 0f..0.1f)
        repeat(30){transition.advance(normal,IslandWeather.Kind.CLEAR,.1f)}
        assertEquals(normal,transition.advance(normal,IslandWeather.Kind.CLEAR,.1f))
        assertEquals(0f,transition.rain,0f)
    }
}
