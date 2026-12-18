package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test

class IslandDelightPropsTest {
    @Test fun meshesFitAHandOrAnIslandDisplayPoint() {
        assertNull(IslandDelightProps.mesh("not-a-model"))
        assertEquals(setOf("fruit","nuts","caught_fish","drift_bottle","drift_letter","wind_chime","gift_box","island_rod"),IslandDelightProps.kinds)
        for(k in IslandDelightProps.kinds){
            val m=checkNotNull(IslandDelightProps.mesh(k))
            assertTrue(k,m.triangleCount in 36..1100)
            assertEquals(k,m.triangleCount*9,m.xyz.size)
            assertEquals(k,m.xyz.size,m.normals!!.size)
            assertTrue(k,m.xyz.withIndex().all{(i,c)->c.isFinite()&&kotlin.math.abs(c)<if(k=="island_rod"&&i%3==1).80f else .35f})
            assertTrue(k,requireNotNull(m.normals).all{it.isFinite()})
            assertTrue(k,m.xyz.filterIndexed{i,_->i%3==1}.min()>=-.004f)
            assertTrue(k,m.colors.distinct().size>=3)
        }
    }
    @Test fun unopenedBottleAndOpenLetterAreDifferentMeshes() {
        val bottle=checkNotNull(IslandDelightProps.mesh("drift_bottle"))
        val letter=checkNotNull(IslandDelightProps.mesh("drift_letter"))
        assertNotEquals(bottle.triangleCount,letter.triangleCount)
        assertTrue(bottle.xyz.filterIndexed{i,_->i%3==1}.max()>.25f)
        assertTrue(letter.xyz.filterIndexed{i,_->i%3==1}.max()<.20f)
    }
}
