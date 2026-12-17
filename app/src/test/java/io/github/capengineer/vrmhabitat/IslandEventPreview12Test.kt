package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test
class IslandEventPreview12Test {
    @Test fun contextUsesActualActivitiesBeforeRegionalIdle() {
        for ((activity,want) in listOf("FISH" to IslandEvents.Moment.FISH, "NUT" to IslandEvents.Moment.NUT,
              "FRUIT" to IslandEvents.Moment.FRUIT,"DRIFT" to IslandEvents.Moment.DRIFT,
              "THINK" to IslandEvents.Moment.THINK)) {
            val e=IslandEvents()
            val c=IslandEvents.Context("SEA","CLEAR",15,activity=activity)
            assertNull(e.sample(3900,false,c))
            assertNull(e.sample(4000,true,c))
            assertEquals(want,e.sample(8000,true,c)?.id)
        }
    }
}

