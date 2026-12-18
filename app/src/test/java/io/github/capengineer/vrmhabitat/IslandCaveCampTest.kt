package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandCaveCampTest {
    @Test fun pierArrivalTakesPriorityOverCaveBed(){
        assertFalse(IslandCaveCamp.canApproach(true,false))
        assertFalse(IslandCaveCamp.canApproach(false,true))
        assertTrue(IslandCaveCamp.canApproach(false,false))
    }

    @Test fun unfinishedHomeUsesCaveForRestAndForNighttimeRainNotDaytimeShelter(){
        val start=IslandSandbox.start(4)
        assertTrue(IslandCaveCamp.useBed(start,true,false,false,false))
        assertTrue(IslandCaveCamp.useBed(start,false,true,true,false))
        assertFalse(IslandCaveCamp.useBed(start,false,true,false,false))
        val home=start.copy(site=IslandSandbox.Site.GARDEN,houseStage=3)
        assertFalse(IslandCaveCamp.useBed(home,true,true,true,true))
        val leaky=home.copy(wear=home.wear.copy(roof=IslandDurability.ROOF_WEAR_MAX))
        assertTrue(IslandCaveCamp.useBed(leaky,false,true,true,false))
        assertFalse(IslandCaveCamp.useBed(leaky,true,false,false,true))
    }
}
