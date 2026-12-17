package io.github.capengineer.vrmhabitat

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ShakeGateTest {
    @Test fun ordinaryPickupAndBumpDoNotTrigger() {
        val gate = ShakeGate()
        repeat(30) { assertNull(gate.push(25L * it, 2f, -1f, 2f)) }
        assertNull(gate.push(800L, 12f, 0f, 0f))
        assertNull(gate.push(830L, -6f, 0f, 0f))
        assertNull(gate.push(1110L, -6f, 0f, 0f))
    }

    @Test fun acceptsSharpReversalWithCooldown() {
        val gate = ShakeGate()
        assertNull(gate.push(100L, 5.8f, 0f, 0f))
        assertEquals(ShakeGate.Reaction.GENTLE, gate.push(220L, -6f, 0f, 0f))
        assertNull(gate.push(730L, 12f, 0f, 0f))
        assertNull(gate.push(840L, -8f, 0f, 0f))
        assertNull(gate.push(3000L, 12f, 0f, 0f))
        assertEquals(ShakeGate.Reaction.STRONG, gate.push(3120L, -7f, 0f, 0f))
    }

    @Test fun rejectsDifferentAxesAndResetPreventsCrossLifecyclePair() {
        val gate = ShakeGate()
        assertNull(gate.push(100L, 7f, 0f, 0f))
        assertNull(gate.push(200L, 0f, 7f, 0f))
        gate.resetMotion()
        assertNull(gate.push(260L, -7f, 0f, 0f))
    }

    @Test fun fallbackRemovesStaticGravity() {
        val gate = ShakeGate()
        val gravity = GravityRejector()
        repeat(100) { assertNull(gravity.feed(20L * it, .4f, -.8f, 9.8f, gate)) }
    }
}
