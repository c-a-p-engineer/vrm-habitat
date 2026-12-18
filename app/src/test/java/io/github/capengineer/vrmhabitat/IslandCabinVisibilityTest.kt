package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class IslandCabinVisibilityTest {
    private fun point(x:Float,y:Float,d:Float)=IslandSightline.Point(x,y,d)
    private fun blocked(e:IslandSightline.Point,p:IslandSightline.Point)=
        CinematicCamera.CabinRay.blocked(e,p,0f,IslandCabin.FRONT_D,IslandCabin.BACK_D,IslandCabin.wallX(false),IslandCabin.RIDGE_Y)

    @Test fun cabinObscuresBackButNotResidentInFrontOrFarSide(){
        assertTrue(blocked(point(0f,1f,3f),point(0f,1f,13.6f)))
        assertTrue(blocked(point(0f,1f,15f),point(0f,1f,7f)))
        assertFalse(blocked(point(0f,1f,3f),point(0f,1f,7f)))
        assertFalse(blocked(point(3.9f,1f,3f),point(3.1f,1f,13.6f)))
        assertFalse(blocked(point(0f,5f,3f),point(0f,1f,15f)))
        assertFalse(blocked(point(0f,1f,3f),point(0f,1f,IslandCabin.REST_D)))
    }

    @Test fun blockedShoulderRemainsStableThenReleasesGradually(){
        val camera=CinematicCamera.CabinAvoidance()
        camera.advance(0f,true,-.5f)
        val first=camera.advance(.10f,true,-.5f)
        assertTrue(first.amount in .3f.. .6f)
        val stable=camera.advance(.20f,true,.5f)
        assertEquals(-1f,stable.side,0f)
        assertTrue(stable.amount>first.amount)
        assertTrue(camera.advance(.30f,false,1f).amount>stable.amount)
        for(i in 4..35)camera.advance(i*.10f,false,1f)
        assertTrue(camera.advance(3.60f,false,1f).amount<.01f)
        assertEquals(0f,camera.advance(0f,false,1f).amount,0f)
    }

    @Test fun floorAndRoofGrowWhileCutawayKeepsBedsInPlace(){
        val roof=IslandCabin.mesh("cabin_roof")!!.xyz
        val deck=IslandCabin.mesh("cabin_deck")!!.xyz
        val bed=IslandCabin.mesh("cabin_bed")!!.xyz
        assertTrue(roof.indices.filter{it%3==0}.maxOf{abs(roof[it])}>1.7f)
        assertTrue(deck.indices.filter{it%3==2}.maxOf{deck[it]}>=1.60f)
        assertTrue(IslandCabin.FRONT_D<9.05f)
        assertTrue(IslandCabin.BACK_D>11.42f)
        assertEquals(IslandCabin.BED_TOP,bed.indices.filter{it%3==1&&bed[it]<=IslandCabin.BED_TOP}.maxOf{bed[it]},.0001f)
        val low=IslandCabin.mesh("cabin_walls_low")!!.xyz
        val lowWide=IslandCabin.mesh("wide_cabin_walls_low")!!.xyz
        assertTrue(low.indices.filter{it%3==1}.maxOf{low[it]}<.24f)
        assertEquals(low.indices.filter{it%3==0}.maxOf{abs(low[it])}*IslandCabin.UPGRADED_WIDTH,
            lowWide.indices.filter{it%3==0}.maxOf{abs(lowWide[it])},.0001f)
    }
}
