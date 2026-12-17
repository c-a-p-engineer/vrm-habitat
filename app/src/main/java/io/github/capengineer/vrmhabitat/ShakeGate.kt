package io.github.capengineer.vrmhabitat

/**
 * Detects deliberate back-and-forth movement, not a single bump.
 * Input: linear acceleration in m/s², monotonic sensor event time in ms.
 */
internal class ShakeGate {
    enum class Reaction { GENTLE, STRONG }
    private var peakAt = -1L
    private var px = 0f
    private var py = 0f
    private var pz = 0f
    private var peakSq = 0f
    private var nextAllowed = 0L

    fun resetMotion() {
        peakAt = -1L
    }

    fun push(ms: Long, x: Float, y: Float, z: Float): Reaction? {
        if (ms < nextAllowed) return null
        val magSq = x*x + y*y + z*z
        if (!magSq.isFinite()) return null
        if (peakAt >= 0L && ms - peakAt !in 0L..290L) resetMotion()
        if (magSq < 4.7f * 4.7f) return null
        if (peakAt < 0L) {
            peakAt = ms
            px = x; py = y; pz = z; peakSq = magSq
            return null
        }
        val dt = ms - peakAt
        val dot = px*x + py*y + pz*z
        if (dt >= 65L && dot < 0f && dot*dot >= .36f * magSq * peakSq) {
            val strong = maxOf(magSq, peakSq) >= 10.8f * 10.8f &&
                minOf(magSq, peakSq) >= 6.2f * 6.2f
            resetMotion()
            nextAllowed = ms + 2700L
            return if (strong) Reaction.STRONG else Reaction.GENTLE
        }
        if (magSq > peakSq && dot > 0f) {
            px = x; py = y; pz = z; peakSq = magSq
        }
        return null
    }
}

/** Accelerometer fallback when TYPE_LINEAR_ACCELERATION is unavailable. */
internal class GravityRejector {
    private var last = -1L
    private var gx = 0f
    private var gy = 0f
    private var gz = 0f
    fun reset() { last = -1L }
    fun feed(ms: Long, x: Float, y: Float, z: Float, gate: ShakeGate): ShakeGate.Reaction? {
        if (last < 0L || ms - last !in 1L..250L) {
            last = ms
            gx = x; gy = y; gz = z
            gate.resetMotion()
            return null
        }
        val dt = (ms - last).toFloat()
        last = ms
        val alpha = dt / (95f + dt)
        gx += (x - gx) * alpha
        gy += (y - gy) * alpha
        gz += (z - gz) * alpha
        return gate.push(ms, x - gx, y - gy, z - gz)
    }
}
