package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandPreview15Test {
    @Test fun naturalCaveAndDevelopedCaveDiffer(){
        val base=IslandCave.expansion(0)
        val built=IslandCave.expansion(2)
        assertTrue(base.triangleCount>500)
        assertTrue(built.triangleCount>base.triangleCount)
        assertTrue((built.emissive?.count{it!=0}?:0)>(base.emissive?.count{it!=0}?:0))
    }
    @Test fun coastalPropsAndWorkingProgressAreReadable(){
        assertTrue(requireNotNull(IslandLifeExtras.mesh("island_skiff")).triangleCount>24)
        assertTrue(requireNotNull(IslandLifeExtras.mesh("leaf_lean")).triangleCount>24)
        val target=IslandSandbox.target(IslandSandbox.start(2).copy(active=IslandSandbox.Task.BOAT_FISH))
        assertEquals(HouseZone.SEA,target.zone)
        assertTrue(target.point.d>12.5f)
        assertTrue(IslandTaskText.working(IslandSandbox.Task.WALLS,1500).contains("小屋 2/3"))
        assertNotEquals(IslandTaskText.working(IslandSandbox.Task.WALLS,100),IslandTaskText.working(IslandSandbox.Task.WALLS,3000))
    }
}
