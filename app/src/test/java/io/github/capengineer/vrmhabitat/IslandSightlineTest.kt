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
    @Test fun summitSupportsResidentAndCameraOnSameMesh(){
        val summit=IslandTerrain.summit
        val world=IslandNavigation.world(HouseZone.MOUNTAIN,summit)
        val height=IslandTerrain.height(HouseZone.MOUNTAIN,summit.x,summit.d)
        assertTrue(height>3f)
        assertEquals(height,IslandTerrain.worldHeight(world.x,world.d),.0001f)
        assertTrue(IslandTerrain.summitPath.zipWithNext().all{(a,b)->
            IslandTerrain.height(HouseZone.MOUNTAIN,b.x,b.d)>=IslandTerrain.height(HouseZone.MOUNTAIN,a.x,a.d)
        })
        val mesh=BlockIslandMeshes.surface(false,null,null)
        assertTrue(mesh.xyz.indices.step(3).any{i->
            kotlin.math.abs(mesh.xyz[i]-world.x)<.0001f&&
                kotlin.math.abs(mesh.xyz[i+1]-height)<.0001f&&
                kotlin.math.abs(mesh.xyz[i+2]+world.d)<.0001f
        })
        val state=IslandSandbox.start(17L).copy(active=IslandSandbox.Task.LOOK_BIRDS)
        assertEquals(summit,IslandSandbox.target(state).point)
        val nav=IslandNavigation.Terrain(state)
        val from=IslandNavigation.world(HouseZone.MOUNTAIN,RoomPoint(0f,5.68f))
        val route=nav.route(from,world)
        assertTrue("summit must be reachable, got $route",route.size>=2)
        assertEquals(world,route.last())
        assertTrue(route.zipWithNext().all{(a,b)->nav.clear(a,b)})
    }
    @Test fun beachIsSandUntilSurfAndSeaOpensEastWithoutOffshoreRocks(){
        val state=IslandSandbox.start(17L)
        val nav=IslandNavigation.Terrain(state)
        val coast=IslandSurface.origin(HouseZone.SEA)
        assertTrue(nav.safe(RoomPoint(coast.x,coast.d+12.30f)))
        assertFalse(nav.safe(RoomPoint(coast.x,coast.d+13.15f)))
        assertTrue(nav.safe(RoomPoint(coast.x-.40f,coast.d+13.15f),boat=true))
        assertFalse(nav.safe(RoomPoint(coast.x+20f,coast.d+14f)))
        assertTrue(IslandTerrain.openSea(240f,14f))
        val beach=requireNotNull(BlockIslandMeshes.mesh(HouseZone.SEA))
        assertTrue(beach.colors.any{(it and 0xffffff)==0xdfc390})
        assertTrue(beach.colors.any{(it and 0xffffff)==0x8bcbc0})
        assertFalse(beach.xyz.indices.step(3).any{i->beach.xyz[i+2]<-13f&&beach.xyz[i+1]>.09f})
    }
}
