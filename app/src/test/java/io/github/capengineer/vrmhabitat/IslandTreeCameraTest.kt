package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandTreeCameraTest {
    private val actor=IslandSightline.Point(0f,.65f,8f)
    private val eye=IslandSightline.Point(0f,1f,2f)
    private val tree=IslandTreeCamera.Obstacle(0f,4f,.16f,.2f,0f,1.3f,false)

    @Test fun approachesWithoutOrbitDuringSustainedTrunkObstruction(){
        val subject=IslandTreeCamera()
        var a=subject.advance(0f,eye,actor,listOf(tree))
        for(i in 1..20)a=subject.advance(i*.033f,eye,actor,listOf(tree))
        assertTrue(a.inward>.36f)
        assertEquals(0f,a.side,0f)
        assertEquals(0f,a.up,0f)
        assertTrue(a.inward<.60f)
    }

    @Test fun ignoresMomentaryLeavesAndWaitsBeforeRecovery(){
        val subject=IslandTreeCamera()
        val leaves=listOf(tree.copy(leaf=true))
        subject.advance(0f,eye,actor,leaves)
        assertEquals(0f,subject.advance(.09f,eye,actor,leaves).inward,0f)
        for(i in 2..10)subject.advance(i*.09f,eye,actor,leaves)
        val held=subject.advance(.99f,eye,actor,emptyList()).inward
        assertTrue(held>.3f)
        assertTrue(subject.advance(1.08f,eye,actor,emptyList()).inward>=held-.001f)
        var released=held
        for(i in 13..45)released=subject.advance(i*.09f,eye,actor,emptyList()).inward
        assertTrue(released<held*.03f)
    }

    @Test fun switchesToShoulderWhenImageCannotFitACloserEye(){
        val subject=IslandTreeCamera()
        val close=tree.copy(d=6.7f,w=.07f)
        var a=subject.advance(0f,eye,actor,listOf(close))
        for(i in 1..20)a=subject.advance(i*.035f,eye,actor,listOf(close))
        assertTrue(a.side>.55f)
        assertTrue(a.inward<.601f)
        subject.reset()
        assertEquals(0f,subject.advance(9f,eye,actor,emptyList()).inward,0f)
    }
    @Test fun masksOnlyTheUnavoidableTreesVertexRange(){
        val subject=IslandTreeCamera()
        val unavoidable=tree.copy(d=7f,w=2f,top=2.5f,first=120,count=66)
        subject.advance(0f,eye,actor,listOf(unavoidable))
        val first=subject.advance(.04f,eye,actor,listOf(unavoidable))
        assertEquals(120,first.fadeFirst)
        assertEquals(66,first.fadeCount)
        assertTrue(first.fade in .01f.. .77f)
        var a=first
        for(i in 2..120)a=subject.advance(i*.04f,eye,actor,emptyList())
        assertEquals(-1,a.fadeFirst)
        assertEquals(0f,a.fade,0f)
    }

}
