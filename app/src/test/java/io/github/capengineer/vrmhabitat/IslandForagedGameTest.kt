package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandForagedGameTest {
    private fun finish(s:IslandSandbox.State,t:IslandSandbox.Task,wet:Boolean=false)=
        IslandSandbox.advance(s.copy(active=t,elapsed=t.ms-1),30,true,true,false,1,wet=wet)

    @Test fun catchesRemainSeparateUntilCookedThenCountTowardMeals(){
        val start=IslandSandbox.start(99).copy(hearth=true,axe=true,branch=1,fiber=1)
        val noBow=finish(start,IslandSandbox.Task.GATHER_BIRD)
        assertEquals(0,noBow.rawBird)
        val equipped=finish(start,IslandSandbox.Task.MAKE_BOW)
        assertTrue(equipped.bow)
        assertEquals(0,equipped.fiber)
        val crab=finish(equipped,IslandSandbox.Task.GATHER_CRAB)
        val both=finish(crab,IslandSandbox.Task.GATHER_BIRD)
        assertEquals(1,both.rawCrab)
        assertEquals(1,both.rawBird)
        assertEquals(0,both.food)
        assertEquals(0,both.rawFish)
        val cooked=finish(both,IslandSandbox.Task.COOK_GAME)
        assertEquals(0,cooked.rawCrab)
        assertEquals(1,cooked.rawBird)
        assertEquals(1,cooked.food)
        val eaten=finish(cooked,IslandSandbox.Task.EAT)
        assertEquals(0,eaten.food)
        val other=finish(eaten,IslandSandbox.Task.COOK_GAME)
        assertEquals(0,other.rawBird)
        assertEquals(1,other.food)
    }

    @Test fun oldSavesDefaultNewFieldsAndNewSavesRoundTrip(){
        val state=IslandSandbox.start(3).copy(hearth=true,bow=true,rawBird=2,rawCrab=1,caveStage=3)
        val encoded=IslandSandbox.encode(state)
        assertEquals(state,IslandSandbox.decode(encoded))
        val v7=encoded.replaceFirst("9|","7|").split('|').dropLast(4).joinToString("|")
        assertEquals(state.copy(bow=false,rawBird=0,rawCrab=0),IslandSandbox.decode(v7))
        assertNull(IslandSandbox.decode(encoded.dropLast(1)+"4"))
    }

    @Test fun rainCancelsGatheringAndCookingNeedsFire(){
        val ready=IslandSandbox.start(1).copy(hearth=true,bow=true)
        val rain=finish(ready,IslandSandbox.Task.GATHER_CRAB,wet=true)
        assertEquals(0,rain.count)
        assertNull(rain.active)
        assertEquals(0,rain.rawCrab)
        val cold=finish(ready.copy(hearth=false,rawBird=1),IslandSandbox.Task.COOK_GAME)
        assertEquals(1,cold.rawBird)
        assertEquals(0,cold.food)
    }
}
