package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandScenicTerrainTest {
    @Test fun distinctDecorationsAreConditionalAndDoNotOpenWater(){
        val normal=BlockIslandMeshes.scenicSurface(false,false).triangleCount
        val tide=BlockIslandMeshes.scenicSurface(true,false).triangleCount
        val rain=BlockIslandMeshes.scenicSurface(false,true).triangleCount
        assertTrue(BlockIslandMeshes.scenicSurface(false,false,meadowOnly=true).triangleCount>0)
        assertEquals(0,normal)
        assertTrue(tide>normal)
        assertTrue(rain>normal)
        assertEquals(tide+rain-normal,BlockIslandMeshes.scenicSurface(true,true).triangleCount)
        assertTrue(CrescentCoast.land(IslandScenicTerrain.tideLookout.x,IslandScenicTerrain.tideLookout.d))
        assertTrue(IslandFarBank.contains(IslandScenicTerrain.windMeadow))
        assertTrue(IslandScenicTerrain.rainTrail in IslandTerrain.summitPath)
        assertTrue(IslandScenicTerrain.tidalRocks.any{!CrescentCoast.land(it.p.x,it.p.d)})
    }
}
