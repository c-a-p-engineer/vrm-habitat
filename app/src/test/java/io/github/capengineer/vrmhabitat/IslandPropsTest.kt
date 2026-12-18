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
            assertTrue(kind,m.xyz.all{it.isFinite()})
            if(kind.startsWith("cow_fence_")){
                val xs=m.xyz.filterIndexed{i,_->i%3==0}
                val zs=m.xyz.filterIndexed{i,_->i%3==2}
                val halfDepth=(IslandCow.BACK-IslandCow.FRONT)*.5f
                assertEquals(kind,IslandCow.LEFT-IslandCow.GATE-.049f,xs.min(),.013f)
                assertEquals(kind,IslandCow.RIGHT-IslandCow.GATE+.049f,xs.max(),.013f)
                assertTrue(kind,zs.all{kotlin.math.abs(it)<=halfDepth+.16f})
            }else assertTrue(kind,m.xyz.all{kotlin.math.abs(it)<1f})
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
