package io.github.capengineer.vrmhabitat

import org.junit.Assert.assertEquals
import org.junit.Test

class IslandGiftsTest {
    @Test fun twoAwardsButNoDoubleCredit() {
        var s=IslandGifts.State()
        for(i in 1L..20L){
            s=IslandGifts.accrue(s,15_000L,i*15_000L,7)
            if(i==1L)assertEquals(0,s.points)
            if(i==2L)assertEquals(1,s.points)
        }
        assertEquals(2,s.points)
        assertEquals(s,IslandGifts.accrue(s,15_000L,300_000L,7))
        assertEquals(2,IslandGifts.accrue(s,15_000L,10_000L,8).points)
    }

    @Test fun anInactiveCheckpointDoesNotChangeState() {
        val s=IslandGifts.State(points=1, visibleMs=30_000L)
        assertEquals(s,IslandGifts.accrue(s,0L,900_000L,7))
    }

    @Test fun rebootPreservesAwardsAndProgressWithoutRefill() {
        val s=IslandGifts.State(points=2, visibleMs=300_000L, windowStart=10_000L, lastElapsed=410_000L, boot=8)
        val restarted=IslandGifts.accrue(s,15_000L,420_000L,9)
        assertEquals(2,restarted.points)
        assertEquals(300_000L,restarted.visibleMs)
        assertEquals(420_000L,restarted.windowStart)
        val later=IslandGifts.accrue(restarted,15_000L,420_000L+IslandGifts.WINDOW_MS+15_000L,9)
        assertEquals(15_000L,later.visibleMs)
        assertEquals(2,later.points)
        assertEquals(3,IslandGifts.accrue(later,15_000L,later.lastElapsed+15_000L,9).points)
    }

    @Test fun giftCannotBeBoughtTwiceOrOnCredit() {
        val gift=IslandGifts.Gift.FRUIT_PACK
        val s=IslandGifts.State(points=2)
        val picked=IslandGifts.redeem(s,gift)
        assertEquals(1,picked.points)
        assertEquals(setOf(gift),picked.gifts)
        assertEquals(picked,IslandGifts.redeem(picked,gift))
        assertEquals(IslandGifts.State(),IslandGifts.redeem(IslandGifts.State(),gift))
    }
}

