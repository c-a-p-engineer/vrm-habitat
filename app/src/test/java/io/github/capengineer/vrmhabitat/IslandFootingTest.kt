package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI

class IslandFootingTest {
    @Test fun rainSlowsAndShortensStrideButBridgeWins() {
        val point=RoomPoint(.7f,7.90f)
        val mud=IslandFooting.at(HouseZone.RIVER,point,false,.8f)
        assertEquals(IslandFooting.MUD,mud)
        assertEquals(IslandFooting.PAVED,IslandFooting.at(HouseZone.RIVER,point,true,.8f))
        assertEquals(IslandFooting.FIRM,IslandFooting.at(HouseZone.RIVER,point,false,0f))
        assertTrue(mud.speed<IslandFooting.FIRM.speed)
        assertTrue(mud.strideLength<IslandFooting.FIRM.strideLength)
    }
    @Test fun rocksLiftLegAndLimblessResidentsUseBodyInstead() {
        val rock=IslandFooting.at(HouseZone.CAVE,RoomPoint(0f,7f),false,0f)
        assertEquals(IslandFooting.ROCK,rock)
        val stride=Pose(0f,0f,0f,1f,stridePhase=PI.toFloat()/2f,strideWeight=1f)
        assertTrue(rock.pose(stride,true).groundKneeLift>IslandFooting.MUD.pose(stride,true).groundKneeLift)
        val slime=rock.pose(stride,false)
        assertTrue(slime.squash>1f);assertEquals(0f,slime.groundKneeLift,0f)
        assertEquals(stride,IslandFooting.PAVED.pose(stride,true))
    }
    @Test fun axeWindStrikeRecoveryAndWrapAreDistinct() {
        val neutral=IslandChopMotion.at(0)
        val wind=IslandChopMotion.at(520)
        val strike=IslandChopMotion.at(730)
        assertTrue(wind.shoulder<strike.shoulder)
        assertTrue(wind.toolTilt>0f&&strike.toolTilt<0f)
        assertFalse(wind.hit);assertTrue(strike.hit)
        assertFalse(IslandChopMotion.at(970).hit)
        assertEquals(neutral,IslandChopMotion.at(IslandChopMotion.PERIOD_MS))
        assertEquals(neutral.shoulder,IslandChopMotion.at(979).shoulder,.01f)
    }
}
