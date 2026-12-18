package io.github.capengineer.vrmhabitat

import kotlin.math.hypot
import org.junit.Assert.*
import org.junit.Test

class IslandCowTest {
 @Test fun wholeCycleCanRestoreAnyFrameAndDoesNotClip() {
    var s=IslandCow.State()
    val seen=linkedSetOf<IslandCow.Phase>()
    repeat(3400) {
        val f=IslandCow.frame(s)
        seen+=f.phase
        assertFalse(f.toString(),IslandCow.blocks(f.position,f.fence))
        assertTrue(hypot(f.position.x-.16f,f.position.d-8.03f)>.53f)
        assertTrue(hypot(f.position.x-1.94f,f.position.d-8.98f)>.40f)
        assertEquals(s,IslandCow.decode(IslandCow.encode(s)))
        s=IslandCow.advance(s,10L,true)
    }
    assertEquals(IslandCow.Phase.entries.filter{it!=IslandCow.Phase.WILD_WAIT},seen.toList())
    assertEquals(1,s.completed)
 }
 @Test fun invisibleAndInvalidStateNeverAdvanceAndFeedCanReturnCow() {
    val start=IslandCow.State()
    assertEquals(start,IslandCow.advance(start,100_000L,false,true,true))
    val outside=IslandCow.State(IslandCow.Phase.OUTSIDE,IslandCow.Phase.OUTSIDE.ms-1)
    assertEquals(outside,IslandCow.advance(outside,10_000L,true,autoCare=false))
    assertEquals(IslandCow.Phase.RETURN,IslandCow.advance(outside,20L,true,true,autoCare=false).phase)
    assertEquals(start,IslandCow.decode("1:ESCAPING:-3:0"))
 }
 @Test fun onlyAnOpenGapAllowsPassageWithoutTunneling() {
    val a=IslandCow.Point(IslandCow.GATE,IslandCow.FRONT+.72f)
    val b=IslandCow.Point(IslandCow.GATE,IslandCow.FRONT-.73f)
    val cracked=IslandCow.sweep(a,b,IslandCow.Fence.CRACKED,.20f)
    assertTrue(cracked.d>=IslandCow.FRONT+.235f)
    assertEquals(b.d,IslandCow.sweep(a,b,IslandCow.Fence.HOLE,.20f).d,.0001f)
    assertTrue(IslandCow.sweep(a,b,IslandCow.Fence.HOLE,.40f).d>b.d)
 }
}
