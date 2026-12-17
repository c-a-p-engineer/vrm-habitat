package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandTorchTest {
    private fun shown(request:Boolean=true,moon:Float=1f,rain:Float=0f,outdoor:Boolean=true,
        lock:Boolean=false,rest:Boolean=false,boat:Boolean=false,walk:Boolean=true,fire:Boolean=true,
        hands:Boolean=true)=IslandTorch.show(request,moon,rain,outdoor,lock,rest,boat,walk,fire,hands)
    @Test fun onlyAnActiveDryOutdoorNightWalkWithFireCanLightTorch(){
        assertTrue(shown())
        for(flag in listOf(shown(request=false),shown(moon=0f),shown(moon=.5f),shown(rain=.65f),
            shown(outdoor=false),shown(lock=true),shown(rest=true),shown(boat=true),
            shown(walk=false),shown(fire=false),shown(hands=false)))assertFalse(flag)
    }
    @Test fun lightNeverFlashesOrTurnsOffDuringTheCycle(){
        for(i in 0..400)assertTrue(IslandTorch.strength(i*.07f) in .66f..86f)
        assertEquals(IslandTorch.strength(0f),IslandTorch.strength(Float.NaN),0f)
    }
}
