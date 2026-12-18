package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

class IslandOrbitTorchTest {
    @Test fun travellingDollyVisitsFrontRearAndBothSidesWithoutAngularCuts() {
        val c=IslandOrbit()
        var previous=0f
        var front=false
        var rear=false
        var left=false
        var right=false
        repeat(900) {
            val shot=c.advance(1f/30f,true,true,.72f,0f)!!
            assertTrue(abs(IslandOrbit.difference(previous,shot.bearing))<.04f)
            previous=shot.bearing
            val angle=IslandOrbit.difference(.72f,shot.bearing)
            front=front||abs(angle)<.2f
            rear=rear||cos(angle)<-.96f
            left=left||abs(angle+PI.toFloat()/2f)<.2f
            right=right||abs(angle-PI.toFloat()/2f)<.2f
        }
        assertTrue(front&&rear&&left&&right)
    }

    @Test fun workReturnsToTheRegularFramingAndLockResetsImmediately() {
        val c=IslandOrbit()
        repeat(350) { c.advance(.04f,true,true,0f,0f) }
        repeat(220) { c.advance(.04f,true,false,0f,0f) }
        assertNull(c.advance(.04f,true,false,0f,0f))
        assertNotNull(c.advance(.04f,true,true,0f,0f))
        assertNull(c.advance(.04f,false,true,0f,0f))
    }

    @Test fun torchSteersAcrossDifferentAuthoredArmProportionsWithoutStretch() {
        for(side in listOf(-1f,1f)) {
            val shoulder=TorchGripIk.V(side*.12f,.69f,.02f)
            val other=TorchGripIk.V(-side*.12f,.69f,.02f)
            val elbow=TorchGripIk.V(side*.25f,.56f,-.02f)
            for(wrist in listOf(TorchGripIk.V(side*.32f,.46f,-.08f),TorchGripIk.V(side*.44f,.55f,-.05f))) {
                val reach=TorchGripIk.solve(shoulder,elbow,wrist,other,1.3f)!!
                assertTrue(reach.wrist.z>shoulder.z+.19f)
                assertTrue(reach.elbow.y<reach.wrist.y)
                assertEquals((elbow-shoulder).length(),(reach.elbow-shoulder).length(),.0001f)
                assertEquals((wrist-elbow).length(),(reach.wrist-reach.elbow).length(),.0001f)
            }
        }
    }

    @Test fun incompleteArmDoesNotProduceAnInvalidPose() {
        val p=TorchGripIk.V(0f,0f,0f)
        assertNull(TorchGripIk.solve(p,p,p,p,Float.NaN))
    }
}
