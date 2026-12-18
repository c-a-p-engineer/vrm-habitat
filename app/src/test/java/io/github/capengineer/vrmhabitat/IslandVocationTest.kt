package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandVocationTest {
    private val bare=IslandSandbox.start(16)
    private fun entry(task:IslandSandbox.Task)=IslandSandbox.Entry(4,task,HouseZone.GARDEN)

    @Test fun differentIslandsHaveDifferentLeanings() {
        val seen=(1L..90).map{IslandVocation.profile(IslandSandbox.start(it)).leaning}.toSet()
        assertEquals(IslandVocation.Leaning.entries.toSet(),seen)
    }

    @Test fun historyAndGradualDriftAreStableUponReload() {
        val s=bare.copy(count=53,journal=listOf(entry(IslandSandbox.Task.SOW_PLOT)))
        val reload=requireNotNull(IslandSandbox.decode(IslandSandbox.encode(s)))
        assertEquals(IslandVocation.profile(s),IslandVocation.profile(reload))
        val frames=(0L..180L).map{IslandVocation.profile(bare.copy(count=it))}
        assertTrue(frames.toSet().size>4)
        for((a,b) in frames.zipWithNext())for(role in IslandVocation.Leaning.entries)
            assertTrue(kotlin.math.abs(a.weight(role)-b.weight(role))<=2)
    }

    @Test fun feedingOnlyTwiceCountsAndAThirdDoesNotLockInRole() {
        val empty=IslandVocation.profile(bare)
        fun herd(n:Int)=IslandVocation.profile(bare.copy(journal=List(n){entry(IslandSandbox.Task.FEED_COW)}))
        assertEquals(empty.farmer+2,herd(2).farmer)
        assertEquals(herd(2),herd(18))
        assertEquals(empty.hunter,herd(18).hunter)
        assertEquals(empty.crafter,herd(18).crafter)
    }

    @Test fun leaningsDoNotOverrideHungerOrMissingEquipment() {
        val s=bare.copy(site=IslandSandbox.Site.BEACH,count=63,axe=true,food=2,houseStage=3,
            bridgeStage=2,hearth=true,journal=listOf(entry(IslandSandbox.Task.FEED_COW)))
        for(seed in 1L..70L) {
            assertEquals(IslandSandbox.Task.EAT,IslandSandbox.plan(s.copy(seed=seed),4,hungry=true).active)
            val wet=IslandSandbox.plan(s.copy(seed=seed),4,wet=true)
            assertFalse(wet.active in setOf(IslandSandbox.Task.GATHER_BIRD,IslandSandbox.Task.GATHER_CRAB,
                IslandSandbox.Task.TILL_PLOT,IslandSandbox.Task.SOW_PLOT,IslandSandbox.Task.HARVEST_PLOT))
            val dry=IslandSandbox.plan(s.copy(seed=seed),4,wet=false)
            assertNotEquals(IslandSandbox.Task.GATHER_BIRD,dry.active)
        }
    }
}
