package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

class CrescentCameraShotTest {
    private fun settle(c: IslandOrbit, yaw: Float, intent: IslandOrbit.Intent): IslandOrbit.Shot {
        var s: IslandOrbit.Shot? = null
        repeat(180) { s=c.advanceShot(1f/30f,true,intent,yaw,0f) }
        return requireNotNull(s)
    }

    @Test fun travelStaysBehindAndLooksBeyondTheResident() {
        for (heading in listOf(0f,.72f,2.72f,-2.8f)) {
            val c=IslandOrbit()
            val travel=settle(c,heading,IslandOrbit.Intent.TRAVEL)
            assertTrue(cos(IslandOrbit.difference(heading,travel.bearing))<-.84f)
            assertTrue(abs(IslandOrbit.difference(heading,travel.lookYaw))<.01f)
            assertTrue(travel.lookAhead>.90f)
            repeat(850){
                val next=c.advanceShot(1f/30f,true,IslandOrbit.Intent.TRAVEL,heading,0f)!!
                assertTrue(cos(IslandOrbit.difference(heading,next.bearing))<-.84f)
            }
        }
    }

    @Test fun workSummitAndBoatFavorDifferentShotsAndResetWhenDisabled() {
        val c=IslandOrbit()
        val work=settle(c,0f,IslandOrbit.Intent.WORK)
        val summit=settle(c,0f,IslandOrbit.Intent.SUMMIT)
        val boat=settle(c,0f,IslandOrbit.Intent.BOAT)
        assertTrue(cos(work.bearing)>.5f)
        assertTrue(work.heightFraction<.36f)
        assertTrue(summit.radiusScale>boat.radiusScale+1f)
        assertTrue(summit.lookAhead>boat.lookAhead+1f)
        assertTrue(boat.lift<work.lift)
        assertTrue(cos(boat.bearing)<-.90f)
        assertNull(c.advanceShot(.04f,false,IslandOrbit.Intent.BOAT,0f,0f))
        assertNull(c.advanceShot(Float.NaN,true,IslandOrbit.Intent.BOAT,Float.NaN,Float.NaN))
    }

    @Test fun angularTurnWrapsSmoothlyAndBayHeadingUsesWorldNorth() {
        val c=IslandOrbit()
        var prev=settle(c,3.10f,IslandOrbit.Intent.TRAVEL).bearing
        repeat(120) {
            val shot=c.advanceShot(.02f,true,IslandOrbit.Intent.TRAVEL,-3.10f,0f)!!
            assertTrue(abs(IslandOrbit.difference(prev,shot.bearing))<.034f)
            prev=shot.bearing
        }
        assertEquals(0f,IslandOrbit.lookToward(RoomPoint(2f,3f),RoomPoint(2f,1f),4f),.0001f)
        assertEquals(PI.toFloat()/2,IslandOrbit.lookToward(RoomPoint(2f,3f),RoomPoint(6f,3f),4f),.0001f)
        assertEquals(4f,IslandOrbit.lookToward(RoomPoint(2f,3f),RoomPoint(2f,3f),4f),.0001f)
    }
}
