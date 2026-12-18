package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class BlockIslandPropsTest {
    @Test fun catalogIsGroundedAndGeometryMatchesVertexBudget(){
        assertNull(BlockIslandProps.mesh("not_a_prop"))
        for(k in BlockIslandProps.kinds){
            val m=checkNotNull(BlockIslandProps.mesh(k))
            assertTrue(k,m.triangleCount in 60..4200)
            assertEquals(k,m.triangleCount*9,m.xyz.size)
            assertEquals(k,m.xyz.size,m.normals!!.size)
            assertTrue(k,m.xyz.all{it.isFinite()})
            assertTrue(k,requireNotNull(m.normals).all{it.isFinite()})
            assertTrue(k,m.colors.distinct().size>=3)
            assertTrue(k,m.xyz.filterIndexed{i,_->i%3==1}.min()>=0f)
        }
    }

    @Test fun independentStagesOverlapOnlyAtBuildJoints(){
        fun height(k:String)=checkNotNull(BlockIslandProps.mesh(k)).xyz.filterIndexed{i,_->i%3==1}
        val floor=height("floor");val wall=height("walls");val roof=height("roof")
        assertTrue(floor.max() in .15f.. .17f)
        assertTrue(wall.max() in .77f.. .80f)
        assertTrue(roof.min() in .73f.. .79f)
        assertTrue(roof.max()>1.2f)
        assertArrayEquals(checkNotNull(BlockIslandProps.mesh("foundation")).xyz,checkNotNull(BlockIslandProps.mesh("floor")).xyz,0f)
        assertNotEquals(BlockIslandProps.mesh("bridge_planks")!!.colors.toSet(),BlockIslandProps.mesh("logs")!!.colors.toSet())
    }
}
