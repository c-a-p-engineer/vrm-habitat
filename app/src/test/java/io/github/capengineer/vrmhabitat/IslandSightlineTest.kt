package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandSightlineTest {
    @Test fun flatAndDistantTerrainKeepExistingCamera() {
        val eye=IslandSightline.Point(.1f,.30f,0f)
        val torso=IslandSightline.Point(.1f,.30f,7f)
        assertEquals(0f,IslandSightline.requiredLift(eye,torso){_,_->0f},0f)
        assertEquals(0f,IslandSightline.requiredLift(eye,torso){_,d->if(d>11f)8f else 0f},0f)
    }
    @Test fun hillRaisesEyeAndClearsSightWithoutMovingTarget() {
        val eye=IslandSightline.Point(.1f,.18f,4f)
        val torso=IslandSightline.Point(.1f,.28f,9f)
        val hill:(Float,Float)->Float={x,d->IslandTerrain.height(HouseZone.MOUNTAIN,x,d)}
        val lift=IslandSightline.requiredLift(eye,torso,hill)
        assertTrue(lift in .3f..1.3f)
        for(i in 1..95){
            val q=i/100f
            val d=eye.d+(torso.d-eye.d)*q
            val y=(eye.y+lift)*(1f-q)+torso.y*q
            val h=hill(.1f,d)
            if(h>.002)assertTrue("occluded at $d: $y vs $h",y>=h+.054f)
        }
    }
    @Test fun releaseIsSoftAndSceneResetClears() {
        val guide=IslandSightline()
        val eye=IslandSightline.Point(0f,.12f,0f)
        val head=IslandSightline.Point(0f,.24f,6f)
        val needed=guide.advance(2f,eye,head){_,d->if(d in 2.2f..3.3f).35f else 0f}
        val release=guide.advance(2.03f,eye,head){_,_->0f}
        assertTrue(release in 0f..needed&&release>needed*.85f&&release<needed)
        guide.reset()
        assertEquals(0f,guide.advance(3f,eye,head){_,_->0f},0f)
    }
    @Test fun largeMassifStaysBeyondEveryWalkableHill() {
        val worldD=IslandSurface.origin(HouseZone.MOUNTAIN).d
        val face=IslandTerrain.massif.minOf{worldD+it.d-it.depth/2f}
        assertTrue(face>55f)
        assertTrue(IslandTerrain.massif.maxOf{it.floor+it.height}>8f)
        assertTrue(IslandTerrain.hills(HouseZone.MOUNTAIN).maxOf{it.height}<=.32f)
        assertEquals(0f,IslandTerrain.worldHeight(0f,face),0f)
    }
}
