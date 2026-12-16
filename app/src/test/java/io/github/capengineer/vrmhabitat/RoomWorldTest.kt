package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test
class RoomWorldTest{
    @Test fun furnitureBlocksMotion(){
        val p=RoomWorld.move(RoomPoint(0f,9f),RoomPoint(-1.3f,9f),4f,.2f)
        assertTrue(RoomWorld.clear(p,.2f));assertTrue(p.x>-.7f)
    }
    @Test fun freeFloorAllowsTravel(){
        val p=RoomWorld.move(RoomPoint(0f,6f),RoomPoint(.4f,7f),2f,.2f)
        assertEquals(.4f,p.x,.001f);assertEquals(7f,p.d,.001f)
    }
    @Test fun looseToyBlocksMotionAndSpawnFindsClearFloor(){
        val toys=listOf(RoomItem(1,ToyKind.GIFT,0f,6f))
        val spawn=RoomWorld.spawn(RoomPoint(0f,6f),.22f,toys)
        assertTrue(RoomWorld.clear(spawn,.22f,toys))
        val p=RoomWorld.move(RoomPoint(0f,5f),RoomPoint(0f,7f),4f,.22f,toys)
        assertTrue(RoomWorld.clear(p,.22f,toys))
        assertTrue(p.d<5.6f)
        assertEquals(7f,RoomWorld.move(RoomPoint(0f,5f),RoomPoint(0f,7f),4f,.22f,toys,1L).d,.001f)
    }
    @Test fun standingAndReleaseLeaveRoomForBody(){
        val ball=RoomItem(1,ToyKind.BALL,.15f,6.2f)
        val stand=RoomWorld.standBeside(ball,.32f,listOf(ball))!!
        assertTrue(RoomWorld.clear(stand,.32f,listOf(ball)))
        val dest=RoomWorld.putDown(stand,.32f,ball,listOf(ball))
        assertTrue(RoomWorld.clear(stand,.32f,listOf(ball.copy(x=dest.x,d=dest.d))))
    }
    @Test fun placementClamps(){
        val i=RoomWorld.safeItem(RoomItem(1,ToyKind.BALL,Float.NaN,99f,2f))
        assertEquals(0f,i.x,0f);assertEquals(7.4f,i.d,0f);assertEquals(0f,i.elevation,0f)
    }
    @Test fun manualPickupAndRelease(){
        val play=RoomPlay(3L);play.replace(listOf(RoomItem(1,ToyKind.BALL,0f,5.8f)));play.request()
        val base=HabitatFrame(Action.IDLE,0f,Pose(0f,0f,0f,1f))
        var picked=false;var released=false
        repeat(140){
            val f=play.advance(.1f,base,false,RoomPoint(0f,6f),.2f)
            if(f.held==1L)picked=true
            if(picked&&f.held==null)released=true
            assertTrue(RoomWorld.clear(f.actor,.2f))
        }
        assertTrue(picked&&released)
    }
    @Test fun blocksStack(){
        val play=RoomPlay(3L);play.replace(listOf(RoomItem(1,ToyKind.BLOCK,0f,5.8f),RoomItem(2,ToyKind.BLOCK,.3f,6.1f)));play.request()
        val base=HabitatFrame(Action.IDLE,0f,Pose(0f,0f,0f,1f));var stacked=false
        repeat(150){val f=play.advance(.1f,base,false,RoomPoint(0f,6f),.2f);if(f.items.any{it.elevation>.2f})stacked=true}
        assertTrue(stacked)
    }
    @Test fun rugIsRaisedButOnlyWithinItsFootprint(){
        for(theme in RoomTheme.entries){
            assertTrue(RoomMeshes.rugHeight(theme,0f,6.1f) in .025f..0.04f)
            assertEquals(0f,RoomMeshes.rugHeight(theme,1.5f,6.1f),0f)
            assertEquals(0f,RoomMeshes.rugHeight(theme,0f,9f),0f)
        }
    }
    @Test fun generatedMeshesHaveTriangles(){
        assertTrue(RoomMeshes.room().triangleCount>100)
        for(k in ToyKind.entries){val g=RoomMeshes.toy(k);assertTrue(g.triangleCount>0);assertEquals(g.triangleCount*9,g.xyz.size)}
    }
    @Test fun distinctRoomMeshesAndLegacyThemeFallback(){
        assertEquals(RoomTheme.ROSE,RoomTheme.fromSaved(null))
        assertEquals(RoomTheme.ROSE,RoomTheme.fromSaved("future"))
        for(t in RoomTheme.entries)assertEquals(t,RoomTheme.fromSaved(t.name))
        val meshes=RoomTheme.entries.map{RoomMeshes.room(it)}
        assertEquals(3,meshes.size)
        assertTrue(meshes.all{it.triangleCount in 1..14000&&it.xyz.all{v->v.isFinite()}})
        assertEquals(3,meshes.map{it.xyz.contentHashCode()}.distinct().size)
    }
}
