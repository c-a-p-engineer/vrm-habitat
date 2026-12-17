package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class ResidentReactionTest {
    @Test fun longGameSignalDoesNotKeepShowingTheIcon() {
        val reactions = ResidentReactions()
        assertEquals(ReactionIcon.ANGRY, reactions.sample(0L, ReactionIcon.ANGRY)?.icon)
        assertTrue(reactions.sample(360L, ReactionIcon.ANGRY)!!.strength > .99f)
        assertNull(reactions.sample(1120L,ReactionIcon.ANGRY))
        assertNull(reactions.sample(1800L,ReactionIcon.ANGRY))
        assertNull(reactions.sample(1900L))
        assertEquals(ReactionIcon.ANGRY, reactions.sample(2020L,ReactionIcon.ANGRY)?.icon)
    }

    @Test fun lockScreenClearsAndDoesNotQueueReactions() {
        val reactions = ResidentReactions()
        assertNotNull(reactions.sample(100L, ReactionIcon.SPARKLE))
        assertNull(reactions.sample(250L, ReactionIcon.HEART, sleepingUnsupported=true, suppressed=true))
        assertNull(reactions.sample(350L, ReactionIcon.HEART))
        assertEquals(ReactionIcon.ZZZ,reactions.sample(400L,sleepingUnsupported=true)?.icon)
        assertEquals(ReactionIcon.ZZZ,reactions.sample(650L,ReactionIcon.HEART,sleepingUnsupported=true)?.icon)
        assertNull(reactions.sample(700L,ReactionIcon.HEART))
    }

    @Test fun successfulRollProducesOneHeart() {
        val reactions = ResidentReactions()
        assertNull(reactions.updateBall(0L, 4L, 0f))
        assertNull(reactions.updateBall(20L, 4L, 0f))
        assertEquals(ReactionIcon.HEART,reactions.updateBall(40L, 4L, 2f))
        assertNull(reactions.updateBall(60L, 4L, 18f))
        assertNull(reactions.updateBall(720L, 4L, 18f))
        assertEquals(ReactionIcon.HEART,reactions.updateBall(800L, 4L, 23f))
        assertNull(reactions.updateBall(820L, 4L, 0f))
        assertNull(reactions.updateBall(900L, 5L, 30f))
    }

    @Test fun localGameScoreChangesMotionAndTheEvent() {
        val winSeed = (0..200).first { ResidentGame.round(it).won }
        val lossSeed = (0..200).first { !ResidentGame.round(it).won }
        val motionTime = 5.9f
        val won = ActivityMotion.sample(ActivityKind.GAME, motionTime, true, gameSeed=winSeed)
        val lost = ActivityMotion.sample(ActivityKind.GAME, motionTime, true, gameSeed=lossSeed)
        assertEquals(ReactionIcon.SPARKLE, won.reaction)
        assertEquals(ReactionIcon.ANGRY, lost.reaction)
        assertTrue(won.bodyBounce > lost.bodyBounce)
        assertTrue(won.gazePitch < lost.gazePitch)
        assertNull(ActivityMotion.sample(ActivityKind.GAME,motionTime,true,gameSeed=lossSeed,relaxed=true).reaction)
        assertNull(ActivityMotion.sample(ActivityKind.GAME,5.2f,true,gameSeed=lossSeed).reaction)
        assertNull(ActivityMotion.sample(ActivityKind.GAME,7f,true,gameSeed=winSeed).reaction)
        assertEquals(7, ResidentGame.round(winSeed).let { it.resident+it.opponent })
    }

    @Test fun placementRespectsAspectAndHeadExclusion() {
        val cue = ReactionCue(ReactionIcon.HEART, .9f,.45f)
        for (aspect in listOf(.43f,.56f,1f,1.8f,2.3f)) {
            for ((x,y) in listOf(0f to -.15f, -.61f to .1f, .63f to -.09f, 0f to .7f)) {
                val hx=.23f; val hy=.16f
                val place = ReactionScreen.place(x,y,hx,hy,aspect,cue)!!
                assertEquals(place.scaleX*aspect, place.scaleY, .0001f)
                val gx=.6f*place.scaleX; val gy=.6f*place.scaleY
                assertTrue(kotlin.math.abs(place.x-x)>hx+gx || kotlin.math.abs(place.y-y)>hy+gy)
                assertTrue(place.x+gx<=.94f && place.x-gx>=-.94f)
                assertTrue(place.y+gy<=.87f && place.y-gy>=-.66f)
            }
        }
        assertNull(ReactionScreen.place(1.1f,0f,.2f,.2f,.5f,cue))
        assertNull(ReactionScreen.place(0f,-.12f,1f,1f,.5f,cue))
    }

    @Test fun artworkUsesBoundedOpaqueFrontTriangles() {
        for (kind in ReactionIcon.entries) {
            val mesh = ReactionMeshes.mesh(kind)
            assertEquals(mesh.colors.size*9, mesh.xyz.size)
            assertTrue(mesh.triangleCount in 20..2000)
            assertTrue(mesh.colors.toSet().size >= 3)
            assertTrue(mesh.colors.all { it ushr 24 ==255 })
            assertTrue(mesh.xyz.all { it.isFinite() && it in -.6f.. .6f })
            assertTrue(mesh.normals!!.filterIndexed { i,_ -> i%3==2 }.all { it==1f })
        }
    }
}
