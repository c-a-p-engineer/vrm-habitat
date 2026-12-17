package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test
class RoomWorldTest{
    @Test fun selectedToyTakesPriorityOverBall(){
        val plush=RoomItem(4,ToyKind.PLUSH,-.50f,6.75f)
        val ball=RoomItem(3,ToyKind.BALL,.54f,5.52f)
        val play=RoomPlay(1L)
        play.replace(listOf(plush,ball))
        play.request(plush.id)
        val base=HabitatFrame(Action.IDLE,0f,Pose(0f,0f,0f,1f))
        var approached=false
        repeat(95){
            val f=play.advance(.1f,base,false,RoomPoint(0f,6f),.2f)
            if(f.held==plush.id)approached=true
            assertEquals(ball.point(),f.items.first{it.id==ball.id}.point())
        }
        assertTrue(approached)
    }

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
        val play=RoomPlay(3L);play.replace(listOf(RoomItem(1,ToyKind.DUCK,0f,5.8f)));play.request()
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
    @Test fun walkTracksDisplacementAndSettlesWithoutBobbing(){
        val play=RoomPlay(1L)
        val base=HabitatFrame(Action.WANDER,0f,Pose(0f,0f,.03f,1f))
        var phase=0f;var steps=0;var previous=RoomPoint(0f,6f)
        repeat(90){
            val f=play.advance(.033f,base,false,RoomPoint(.65f,6f),.20f)
            assertEquals(0f,f.pose.jump,.0001f)
            if(kotlin.math.abs(f.actor.x-previous.x)>.001f){
                assertNotEquals(phase,f.pose.stridePhase)
                steps++
            }
            previous=f.actor;phase=f.pose.stridePhase
        }
        val idle=play.advance(.1f,base,false,RoomPoint(.65f,6f),.20f)
        assertTrue(steps>12)
        assertEquals(.65f,idle.actor.x,.01f)
        assertEquals(0f,idle.pose.strideWeight,.001f)
        assertEquals(phase,idle.pose.stridePhase,0f)
    }
    @Test fun ballGetsTouchedRollsAndIsChasedThenWatched(){
        val play=RoomPlay(3L)
        play.replace(listOf(RoomItem(1,ToyKind.BALL,.42f,5.6f)))
        play.request()
        val base=HabitatFrame(Action.IDLE,0f,Pose(0f,0f,0f,1f))
        var reached=false;var moved=false;var chased=false;var looked=false
        var lastBall=RoomPoint(.42f,5.6f)
        repeat(330){
            val f=play.advance(.033f,base,false,RoomPoint(0f,6f),.20f)
            val item=f.items.single()
            assertNull(f.held)
            assertTrue(RoomWorld.clear(f.actor,.20f,f.items))
            if(f.pose.ballReach>.8f)reached=true
            if(item.point()!=lastBall){
                assertTrue("rolling follows touch",reached)
                assertTrue(item.rollDegrees>0f)
                moved=true
            }
            if(moved&&f.pose.strideWeight>.3f&&f.action==Action.PLAY)chased=true
            if(chased&&f.pose.strideWeight<.001f&&f.pose.gazePitch>22f&&f.action==Action.PLAY)looked=true
            lastBall=item.point()
        }
        assertTrue("touch → roll → chase → watch", reached&&moved&&chased&&looked)
    }
    @Test fun lockedAutoRemainsSubtle(){
        val director=HabitatDirector(1L)
        val play=RoomPlay(3L)
        val ball=RoomItem(1,ToyKind.BALL,.42f,5.6f)
        play.replace(listOf(ball))
        repeat(500){
            val base=director.advance(.1f,true)
            val f=play.advance(.1f,base,true,RoomPoint(.9f,8f),.20f,true)
            assertTrue(f.action in setOf(Action.IDLE,Action.WANDER,Action.LOOK,Action.SLEEP))
            assertEquals(0f,f.pose.contact,0f)
            assertEquals(ball.point(),f.items.single().point())
            assertTrue(f.actor.x<=.32f&&f.actor.d<=6.4f)
        }
    }
    @Test fun dozeUsesClearRugSpotAndKeepsFeetPlanted(){
        val play=RoomPlay(1L)
        val toys=listOf(RoomItem(2,ToyKind.DUCK,0f,6.1f))
        play.replace(toys)
        var final:RoomFrame?=null
        repeat(80){ i ->
            val base=HabitatFrame(Action.SLEEP,i*.05f,Pose(0f,.1f,0f,.94f,roll=.08f))
            final=play.advance(.05f,base,true,RoomPoint(.8f,7.4f),.12f)
            assertEquals(0f,final!!.pose.jump,0f)
            assertEquals(Action.SLEEP,final!!.action)
            assertTrue(RoomWorld.clear(final!!.actor,.12f,toys))
        }
        assertEquals(0f,final!!.pose.strideWeight,.001f)
        assertTrue(final!!.pose.squash<.97f)
        assertTrue(RoomMeshes.rugHeight(RoomTheme.ROSE,final!!.actor.x,final!!.actor.d)>0f)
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
