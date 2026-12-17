package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandPropsTest {
    @Test fun everyKindHasFiniteGroundedBoundedGeometry() {
        assertNull(IslandProps.mesh("unknown"))
        for (kind in IslandProps.kinds) {
            val m=checkNotNull(IslandProps.mesh(kind))
            assertTrue(kind,m.triangleCount in 8..4200)
            assertEquals(kind,m.triangleCount*9,m.xyz.size)
            assertEquals(kind,m.xyz.size,m.normals?.size)
            assertTrue(kind,m.xyz.all{it.isFinite()&&kotlin.math.abs(it)<1f})
            assertTrue(kind,m.normals!!.all{it.isFinite()&&kotlin.math.abs(it)<=1.00001f})
            val y=m.xyz.filterIndexed { i,_-> i%3==1 }
            assertTrue(kind,y.min()>=-.005f)
            assertTrue(kind,y.max()>0.05f)
            assertTrue(kind,m.colors.distinct().size>=3)
        }
    }
    @Test fun cropAndSproutUseDifferentVisibleColorsAndSilhouettes(){
        val a=checkNotNull(IslandProps.mesh("sprout"))
        val b=checkNotNull(IslandProps.mesh("crop"))
        assertTrue(b.triangleCount>2*a.triangleCount)
        assertTrue(b.colors.toSet().minus(a.colors.toSet()).size>=3)
    }
}
