package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandFishingTest {
    private val water=IslandFishing.Point(1f,0f,0f)
    private val hand=IslandFishing.Point(0f,.6f,.1f)
    private val basket=IslandFishing.Point(-.2f,.18f,.3f)
    private val duration=6000L
    private fun at(time:Long,escaped:Boolean=false)=IslandFishing.frame(time,duration,escaped)

    @Test fun floatDipsBeforeLiftAndRodBendsOnBite() {
        val waiting=at(600); val biting=at(2850)
        assertTrue(waiting.showBobber);assertTrue(biting.showBobber)
        assertTrue(waiting.bobber(water).y>water.y)
        assertTrue(biting.bobber(water).y<water.y)
        assertTrue(biting.rodBend>waiting.rodBend)
        assertTrue(at(4000).rodPull>biting.rodPull)
    }

    @Test fun fishAndLineArriveTogetherAndBasketReceivesCatch() {
        for(ms in 2940L..5800L step 13){
            val f=at(ms); val pos=f.fishPosition(water,hand,basket)
            assertEquals(pos,f.lineEnd(water,hand,basket))
            assertTrue(pos!!.y>=-.041f)
        }
        assertEquals(hand,at(4400).fishPosition(water,hand,basket))
        val last=at(5879).fishPosition(water,hand,basket)!!
        assertEquals(basket.y,last.y,0.001f)
        assertNull(at(5880).fishPosition(water,hand,basket))
    }

    @Test fun escapeReturnsToWaterWithoutGoingToHand() {
        assertEquals(IslandFishing.Phase.ESCAPE,at(3800,true).phase)
        val apex=at(3800,true).fishPosition(water,hand,basket)!!
        assertEquals(water.x,apex.x,.001f);assertTrue(apex.y>.3f)
        val end=at(4799,true).fishPosition(water,hand,basket)!!
        assertEquals(water.y,end.y,.002f)
        assertNull(at(4800,true).fishPosition(water,hand,basket))
    }

    @Test fun lineShapePreservesItsTwoEndpoints() {
        val f=at(600); val tip=IslandFishing.Point(.3f,1f,0f); val end=f.bobber(water)
        assertEquals(tip,f.linePoint(tip,end,0f))
        val b=f.linePoint(tip,end,1f)
        assertEquals(end.y,b.y,.001f);assertEquals(end.x,b.x,.001f)
        assertTrue(f.linePoint(tip,end,.5f).y<tip.mix(end,.5f).y)
    }
}
