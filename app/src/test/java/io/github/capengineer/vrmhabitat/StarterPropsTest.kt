package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test

class StarterPropsTest {
    @Test fun shelterAddsFabricToVisuallyDistinctGroundedStates(){
        val site=checkNotNull(StarterProps.mesh("site_markers"))
        val posts=checkNotNull(StarterProps.mesh("shelter_posts"))
        val roof=checkNotNull(StarterProps.mesh("rain_shelter"))
        assertNull(StarterProps.mesh("empty"))
        assertTrue(site.xyz.filterIndexed{i,_->i%3==1}.max() < .3f)
        assertTrue(posts.xyz.filterIndexed{i,_->i%3==1}.max() > .65f)
        assertTrue(roof.triangleCount >= posts.triangleCount+60)
        assertTrue(roof.colors.toSet().minus(posts.colors.toSet()).size>=5)
        for(m in listOf(site,posts,roof)){
            assertEquals(m.triangleCount*9,m.xyz.size)
            assertEquals(m.xyz.size,m.normals!!.size)
            assertTrue(m.xyz.all{it.isFinite()})
            assertTrue(m.xyz.filterIndexed{i,_->i%3==1}.min() >= 0f)
        }
    }
}
