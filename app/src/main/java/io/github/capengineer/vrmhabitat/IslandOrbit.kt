package io.github.capengineer.vrmhabitat

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

/** A subject-centred outdoor dolly. Never writes the saved user camera. */
internal class IslandOrbit {
    enum class Intent { OBSERVE, TRAVEL, WORK, SUMMIT, BOAT }

    data class Shot(
        val bearing: Float, val blend: Float, val lift: Float,
        val lookYaw: Float = 0f, val lookAhead: Float = 0f,
        val heightFraction: Float = .47f, val radiusScale: Float = 1f,
        val lensWide: Float = 1f
    )
    private data class Setup(
        val relative: Float, val lead: Float, val lift: Float,
        val height: Float, val radius: Float, val lens: Float
    )
    private var lead = 0f
    private var lift = .31f
    private var height = .47f
    private var radius = 1f
    private var lens = 1f
    private var time = 0f
    private var bearing = Float.NaN
    private var heading = Float.NaN
    private var blend = 0f

    fun reset() {
        time = 0f
        bearing = Float.NaN
        heading = Float.NaN
        blend = 0f
        lead = 0f; lift = .31f; height = .47f; radius = 1f; lens = 1f
    }

    /** A stable shoulder shot when travelling. Wide/low/hand shots gently blend into that view. */
    fun advanceShot(dt: Float, enabled: Boolean, intent: Intent, subjectYaw: Float, baseYaw: Float): Shot? {
        if (!enabled) { reset(); return null }
        val step = dt.takeIf(Float::isFinite)?.coerceIn(0f, .15f) ?: 0f
        val base = baseYaw.takeIf(Float::isFinite) ?: 0f
        val face = subjectYaw.takeIf(Float::isFinite) ?: heading.takeIf(Float::isFinite) ?: base
        if (!bearing.isFinite()) bearing = base
        if (!heading.isFinite()) heading = face
        heading += difference(heading, face).coerceIn(-1.85f * step, 1.85f * step)
        val pi = PI.toFloat()
        val setup = when (intent) {
            Intent.TRAVEL -> Setup(pi - .46f, 1.08f, .92f, .46f, 1.11f, 1.10f)
            Intent.WORK -> Setup(.94f, .34f, .38f, .32f, .78f, 1.12f)
            Intent.SUMMIT -> Setup(pi - .25f, 6.40f, 5.30f, -.25f, 3.20f, 2.65f)
            Intent.BOAT -> Setup(pi - .28f, 1.37f, .18f, .36f, 1.11f, 1.12f)
            Intent.OBSERVE -> Setup(.64f, .18f, .50f, .45f, 1f, 1f)
        }
        val goal = heading + setup.relative
        bearing += difference(bearing, goal).coerceIn(-1.45f * step, 1.45f * step)
        blend = (blend + step * .77f).coerceAtMost(1f)
        val k = 1f - exp(-step * 2.8f)
        lead += (setup.lead - lead) * k
        lift += (setup.lift - lift) * k
        height += (setup.height - height) * k
        radius += (setup.radius - radius) * k
        lens += (setup.lens - lens) * k
        return if (blend <= .001f) null else Shot(bearing, blend, lift, heading, lead, height, radius, lens)
    }

    fun advance(dt: Float, enabled: Boolean, openShot: Boolean, residentYaw: Float, baseYaw: Float): Shot? {
        if (!enabled) { reset(); return null }
        val step = dt.takeIf(Float::isFinite)?.coerceIn(0f, .15f) ?: 0f
        val base = baseYaw.takeIf(Float::isFinite) ?: 0f
        val face = residentYaw.takeIf(Float::isFinite) ?: base
        if (!heading.isFinite()) heading = face
        if (!bearing.isFinite()) bearing = base
        heading += difference(heading, face).coerceIn(-.75f * step, .75f * step)
        if (openShot) {
            time = (time + step) % PERIOD
            blend = (blend + .68f * step).coerceAtMost(1f)
        }
        val relative = relativeBearing(time)
        val goal = if (openShot) heading + relative else base
        bearing += difference(bearing, goal).coerceIn(-1.05f * step, 1.05f * step)
        // When a work shot needs the standard angle, return there before fully
        // releasing framing. Do not cut directly from a rear view to the front.
        if (!openShot && abs(difference(bearing, base)) < .55f)
            blend = (blend - step * .72f).coerceAtLeast(0f)
        if (blend <= .001f) return null
        val lift = .31f + .69f * (1f - cos(relative)) * .5f
        return Shot(bearing, blend, lift)
    }

    companion object {
        private val TAU = 2f * PI.toFloat()
        private const val PERIOD = 24f
        private val times = floatArrayOf(0f, 3.5f, 8f, 12f, 15f, 20f, PERIOD)
        private val turns = floatArrayOf(0f, .035f, .25f, .50f, .54f, .80f, 1f)
        fun lookToward(from: RoomPoint, to: RoomPoint, fallback: Float): Float {
            val dx = to.x - from.x
            val dd = to.d - from.d
            return if (dx.isFinite() && dd.isFinite() && hypot(dx,dd) > .05f) atan2(dx, -dd) else fallback
        }
        fun difference(from: Float, to: Float): Float = atan2(sin(to - from), cos(to - from))
        private fun relativeBearing(t: Float): Float {
            var i = 0
            while (i + 1 < times.lastIndex && t > times[i + 1]) i++
            val q = ((t - times[i]) / (times[i + 1] - times[i])).coerceIn(0f, 1f)
            val smooth = q * q * (3f - 2f * q)
            return (turns[i] + (turns[i + 1] - turns[i]) * smooth) * TAU
        }
    }
}
