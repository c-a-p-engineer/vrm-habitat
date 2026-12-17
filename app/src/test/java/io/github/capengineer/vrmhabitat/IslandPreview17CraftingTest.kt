package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandPreview17CraftingTest {
    private fun done(s:IslandSandbox.State,t:IslandSandbox.Task)=
        IslandSandbox.advance(s.copy(active=t,elapsed=t.ms-1),1,true,true,false,1)

    @Test fun ringThenFireThenClayStove(){
        val fresh=IslandSandbox.start(7)
        assertFalse(fresh.fireRing||fresh.hearth||fresh.stove||fresh.axe)
        assertNull(fresh.site)
        val camp=fresh.copy(site=IslandSandbox.Site.GARDEN,shelter=true,stone=2,branch=1,rawFish=2)
        assertFalse(done(camp,IslandSandbox.Task.FIRST_FIRE).hearth)
        val ring=done(camp,IslandSandbox.Task.BUILD_HEARTH)
        assertTrue(ring.fireRing)
        assertEquals(0,ring.stone)
        assertFalse(ring.hearth)
        val fire=done(ring,IslandSandbox.Task.FIRST_FIRE)
        assertTrue(fire.hearth)
        assertEquals(0,fire.branch)
        assertEquals(1,done(fire,IslandSandbox.Task.COOK_FISH).food)
        val clay=done(done(fire,IslandSandbox.Task.GATHER_CLAY),IslandSandbox.Task.GATHER_CLAY)
        assertFalse(done(clay,IslandSandbox.Task.BUILD_STOVE).stove)
        val stove=done(clay.copy(stone=2),IslandSandbox.Task.BUILD_STOVE)
        assertTrue(stove.stove)
        assertEquals(0,stove.stone)
        assertEquals(0,stove.clay)
        assertEquals(2,done(stove,IslandSandbox.Task.COOK_FISH).food)
        assertEquals(stove,IslandSandbox.decode(IslandSandbox.encode(stove)))
    }

    @Test fun grassIsDriedAndOnlyThenUsedAsFeed(){
        val grass=done(IslandSandbox.start(15),IslandSandbox.Task.GATHER_GRASS)
        assertEquals(2,grass.grass)
        assertEquals(0,grass.hay)
        val hay=done(grass,IslandSandbox.Task.DRY_HAY)
        assertEquals(1,hay.grass)
        assertEquals(1,hay.hay)
        val fed=done(hay,IslandSandbox.Task.FEED_COW)
        assertEquals(0,fed.hay)
    }

    @Test fun wetWeatherCancelsScheduledFeedWithoutConsumingHay(){
        val s=IslandSandbox.start(5).copy(count=10,food=2,hay=1)
        val dry=IslandSandbox.plan(s,1,preferFeed=true)
        assertEquals(IslandSandbox.Task.FEED_COW,dry.active)
        assertNotEquals(IslandSandbox.Task.FEED_COW,IslandSandbox.plan(s,1,wet=true,preferFeed=true).active)
        val wet=IslandSandbox.advance(dry,200,true,true,false,1,wet=true)
        assertEquals(s,wet)
        assertEquals(IslandSandbox.Task.FEED_COW,IslandSandbox.plan(wet,1,preferFeed=true).active)
    }

    @Test fun recoverFromNoStoneAndNoFood(){
        for(seed in 0L..15L){
            var s=IslandSandbox.start(seed).copy(stoneStock=0,islandMillis=IslandSandbox.ROOF_MIN_MS)
            repeat(420){
                val p=IslandSandbox.plan(s,1,hungry=it%10==9)
                s=done(p,requireNotNull(p.active))
            }
            assertTrue("seed=$seed",s.hearth)
            assertTrue("seed=$seed",s.stove)
            assertTrue("seed=$seed",s.axe)
            assertTrue("seed=$seed",s.houseStage==3)
        }
    }
}
