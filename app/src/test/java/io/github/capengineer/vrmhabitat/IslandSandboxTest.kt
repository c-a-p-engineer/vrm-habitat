package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test
class IslandSandboxTest {
    private fun complete(s:IslandSandbox.State,t:IslandSandbox.Task)=IslandSandbox.advance(s.copy(active=t,elapsed=t.ms-1),200,true,true,false,20750,700)
    @Test fun firstStateIsEmptyAndInvisibleTimeDoesNotChangeIt(){
        val initial=IslandSandbox.start(38L)
        assertEquals(0,initial.houseStage);assertFalse(initial.bridgeReady);assertFalse(initial.axe);assertFalse(initial.toy)
        assertNull(initial.site);assertTrue(initial.journal.isEmpty())
        val active=IslandSandbox.plan(initial,20750)
        assertEquals(active,IslandSandbox.advance(active,500,false,true,false,20750))
        assertEquals(active,IslandSandbox.advance(active,500,true,false,false,20750))
        assertEquals(active,IslandSandbox.advance(active,500,true,true,true,20750))
    }
    @Test fun independentSequenceAndSitesActuallyVaryAcrossSeeds(){
        val orders=mutableSetOf<String>();val sites=mutableSetOf<Pair<HouseZone,Float>>()
        for(seed in 1L..96L){
            var s=IslandSandbox.start(seed)
            var order=""
            repeat(180){
                val pending=IslandSandbox.plan(s.copy(islandMillis=it*20_000L),20750)
                val task=requireNotNull(pending.active)
                assertEquals(pending,IslandSandbox.decode(IslandSandbox.encode(pending)))
                val new=complete(pending,task)
                if(order.isEmpty()&&(new.houseStage>0||new.bridgeStage>0))order=if(new.houseStage>0)"house" else "bridge"
                s=new
            }
            assertEquals(3,s.houseStage);assertTrue(s.bridgeReady);assertTrue(s.axe);assertEquals(50,s.journal.size)
            assertEquals(s,IslandSandbox.decode(IslandSandbox.encode(s)));assertEquals(700,s.journal.last().minute)
            orders+=order;sites+=requireNotNull(s.site).zone to IslandSandbox.siteX(s)
        }
        assertEquals(setOf("house","bridge"),orders)
        assertTrue(sites.map{it.first}.toSet().size>=3)
        assertTrue(sites.size>=7)
    }
    @Test fun unfinishedBridgeDoesNotAuthorizeCrossing(){
        val s=IslandSandbox.start(42).copy(axe=true,logs=3)
        val deck=complete(s,IslandSandbox.Task.BRIDGE_DECK)
        assertFalse(deck.bridgeReady)
        assertEquals(0,s.houseStage)
        assertTrue(complete(deck,IslandSandbox.Task.BRIDGE_RAILS).bridgeReady)
        assertEquals(0f,FieldLife.bridgeHeight(.56f,7.9f,false))
        assertTrue(FieldLife.bridgeHeight(.56f,7.9f,true)>.24f)
    }
    @Test fun chopHasWindUpHoldDownStrokeAndRecovery(){
        val neutral=IslandChopMotion.at(0);val raised=IslandChopMotion.at(520)
        val hit=IslandChopMotion.at(730)
        assertTrue(raised.shoulder<neutral.shoulder-30f)
        assertTrue(hit.hit);assertFalse(raised.hit)
        assertTrue(hit.shoulder>raised.shoulder);assertTrue(hit.shoulder<neutral.shoulder)
        assertTrue(hit.toolTilt<neutral.toolTilt);assertTrue(hit.torsoPitch>raised.torsoPitch)
        assertFalse(IslandChopMotion.at(970).hit)
    }
}
