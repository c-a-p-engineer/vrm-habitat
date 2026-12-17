package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class IslandHousingContinuityTest {
    private val camp=IslandSandbox.start(17L).copy(site=IslandSandbox.Site.GARDEN,shelter=true,leanTo=true,framed=true)

    @Test fun temporarySleepsThroughFoundationAndWallsButIsRetiredAtRoof(){
        val anchor=IslandShelter.temporary(camp)!!
        assertTrue(abs(anchor.point.x-IslandSandbox.siteX(camp))>2.5f)
        val leaf=camp.copy(leanTo=false,framed=false)
        assertEquals(anchor,IslandShelter.temporary(leaf))
        for(stage in 0..2){
            val building=camp.copy(houseStage=stage,active=IslandSandbox.Task.REST)
            assertEquals(anchor,IslandShelter.choose(IslandWeather.Kind.STORM,HouseZone.FOREST,building))
            assertEquals(IslandSandbox.Spot(anchor.zone,anchor.point),IslandSandbox.target(building))
            assertEquals(building,IslandSandbox.decode(IslandSandbox.encode(building)))
        }
        val home=camp.copy(houseStage=3,active=IslandSandbox.Task.REST)
        assertNull(IslandShelter.temporary(home))
        assertEquals(IslandShelter.Cover.ROOF,IslandShelter.choose(IslandWeather.Kind.RAIN,HouseZone.GARDEN,home)?.cover)
        assertEquals(RoomPoint(IslandSandbox.siteX(home),IslandCabin.REST_D),IslandSandbox.target(home).point)
    }

    @Test fun upgradedDeckWallsAndRoofActuallyGrowTogetherWithoutMovingBedHeight(){
        for(base in listOf("cabin_deck","cabin_walls","cabin_walls_cut","cabin_roof","cabin_bed","cabin_roof_leak")){
            val first=IslandCabin.mesh(base)!!.xyz
            val wide=IslandCabin.mesh(IslandCabin.kind(base,true))!!.xyz
            assertEquals(first.size,wide.size)
            first.indices.forEach { i -> assertEquals(first[i]*(if(i%3==0)1.32f else 1f),wide[i],.0001f) }
        }
        assertTrue(IslandCabin.wallX(true)>IslandCabin.wallX(false))
        assertTrue(IslandCabin.doorHalf(true)>IslandCabin.doorHalf(false))
    }

    @Test fun navigationKeepsTemporaryRestWalkableAndUpgradedOuterWallSolid(){
        val walker=IslandNavigation.Walker()
        for(site in IslandSandbox.Site.entries)for(seed in 0L..11L){
            val building=camp.copy(site=site,seed=seed,houseStage=2)
            val anchor=IslandShelter.temporary(building)!!
            val terrain=walker.terrain(building,null)
            val destination=IslandNavigation.world(site.zone,anchor.point)
            assertTrue("shelter blocked at $site seed $seed",terrain.safe(destination))
            val arrival=IslandNavigation.world(site.zone,RoomPoint(0f,7.5f))
            val path=terrain.route(arrival,destination)
            assertTrue("shelter unreachable at $site seed $seed",path.isNotEmpty())
            assertTrue(IslandNavigation.distance(path.last(),destination)<.1f)
        }
        val built=camp.copy(houseStage=3)
        val upgraded=built.copy(upgraded=true)
        val small=walker.terrain(built,null)
        val large=walker.terrain(upgraded,null)
        assertNotSame(small,large)
        val center=IslandSandbox.siteX(upgraded)
        val wall=IslandNavigation.world(HouseZone.GARDEN,RoomPoint(center+IslandCabin.wallX(true),10.25f))
        assertFalse(large.safe(wall))
        val entrance=IslandNavigation.world(HouseZone.GARDEN,RoomPoint(center,IslandCabin.FRONT_D))
        assertTrue(large.safe(entrance))
    }
}
