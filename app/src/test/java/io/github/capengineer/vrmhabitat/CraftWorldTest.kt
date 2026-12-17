package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class CraftWorldTest {
    private fun finish(mode:CraftWorld.Mode, inspect:(CraftWorld.State)->Unit = {}):CraftWorld.State {
        var scene=CraftWorld.start(mode)
        repeat(2500){
            val moved=CraftWorld.advance(scene,200)
            if(moved.act!=scene.act||moved.project!=scene.project){
                assertEquals(moved,CraftWorld.decode(CraftWorld.encode(moved)))
                inspect(moved)
            }
            scene=moved
        }
        assertTrue(scene.isComplete)
        return scene
    }
    @Test fun campMakesToyBeforeBuildingAndBuildsEveryStage(){
        val stages=linkedSetOf(0)
        val found=mutableSetOf<CraftWorld.Act>()
        var firstToy=-1
        val final=finish(CraftWorld.Mode.EMPTY){
            stages.add(it.stage)
            if(it.top&&firstToy<0)firstToy=it.stage
            found.add(it.act)
        }
        assertEquals(listOf(0,1,2,3),stages.toList())
        assertEquals(0,firstToy)
        assertEquals(CraftWorld.Act.entries.toSet(),found)
        assertTrue(final.top&&final.bench&&final.flower)
        assertEquals(final,CraftWorld.advance(final,Long.MAX_VALUE))
    }
    @Test fun homeDoesNotRebuildOrRemoveExistingHouse(){
        val final=finish(CraftWorld.Mode.HOME){
            assertEquals(3,it.stage)
            assertTrue(it.project in listOf(CraftWorld.Project.TOP,CraftWorld.Project.BENCH,CraftWorld.Project.FLOWER))
        }
        assertTrue(final.top&&final.bench&&final.flower)
    }
    @Test fun pauseAndReloadCannotJumpOrDuplicateMaterial(){
        val start=CraftWorld.start(CraftWorld.Mode.EMPTY)
        assertEquals(start,CraftWorld.advance(start,0))
        assertEquals(200L,CraftWorld.advance(start,Long.MAX_VALUE).elapsed)
        var s=start
        repeat(22){s=CraftWorld.advance(s,200)}
        assertEquals(CraftWorld.Material.WOOD,s.carrying)
        assertFalse(s.wood)
        s=CraftWorld.decode(CraftWorld.encode(s))!!
        repeat(20){s=CraftWorld.advance(s,200)}
        assertTrue(s.wood)
        assertNull(s.carrying)
        assertEquals(CraftWorld.Act.CRAFT,s.act)
        assertNull(CraftWorld.decode("broken"))
    }
    @Test fun sceneryAndRoutesAreDistinctAndRoutesStayClear(){
        val counts=mutableSetOf<Int>()
        for(zone in FieldTravel.regions.drop(1)){
            counts.add(RoomMeshes.outdoor(zone).triangleCount)
            val points=(0..500).map{FieldTravel.walk(zone,it*.1f)}
            assertTrue(points.all{it.x in -1.5f..1.5f&&it.d in 5f..10f})
            assertTrue(points.maxOf{it.d}-points.minOf{it.d}>2f)
        }
        assertEquals(4,counts.size)
        assertNull(FieldTravel.selection("auto"))
    }
    @Test fun everyNewPropHasFiniteTriangles(){
        for(name in listOf("tent","floor","walls","roof","workshop","bench","stump","hole","flower","logs","top","stone","sapling","bedroll","axe","spade")){
            val mesh=RoomMeshes.craft(name)
            assertTrue(name,mesh.triangleCount>0)
            assertTrue(name,mesh.xyz.all(Float::isFinite))
        }
    }
}
