package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class ActivityMotionTest {
    @Test fun inactiveAtBoundaries() {
        for(kind in ActivityKind.entries){
            for(t in listOf(-1f,0f,9f,Float.NaN,Float.POSITIVE_INFINITY)){
                val frame=ActivityMotion.sample(kind,t,true)
                assertEquals(0f,frame.strength,.001f)
                assertNull(frame.prop)
            }
        }
    }
    @Test fun readingHasQuietBeatsAndAnActualPageTurn() {
        val rest=ActivityMotion.sample(ActivityKind.READ,1f,true)
        val turn=ActivityMotion.sample(ActivityKind.READ,2.32f,true)
        assertEquals(ActivityKind.READ, rest.prop)
        assertTrue(turn.pageTurn>.9f)
        assertEquals(0f,rest.pageTurn,.001f)
        assertTrue(rest.gazePitch>10f)
    }
    @Test fun handlessCelebrationAndGoodnightNeverRequireAHand() {
        val game=ActivityMotion.sample(ActivityKind.GAME,6f,false)
        val goodbye=ActivityMotion.sample(ActivityKind.GOODNIGHT,1f,false)
        assertTrue(game.bodyBounce>.05f)
        assertTrue(goodbye.bodyBounce>.10f)
        assertEquals(0f,game.handWave,.001f)
        assertEquals(0f,goodbye.handWave,.001f)
        assertNull(goodbye.prop)
        assertTrue(ActivityMotion.sample(ActivityKind.GOODNIGHT,1f,true).handWave>.5f)
    }
    @Test fun activityMeshesAreFiniteAndFlatShadedTriangles() {
        for(mesh in listOf(ActivityMeshes.book(),ActivityMeshes.page(),ActivityMeshes.controller())){
            assertTrue(mesh.triangleCount>0)
            assertEquals(mesh.triangleCount*9,mesh.xyz.size)
            assertTrue(mesh.xyz.all { it.isFinite() })
            assertTrue(mesh.colors.all { it ushr 24 ==255 })
        }
    }
}
