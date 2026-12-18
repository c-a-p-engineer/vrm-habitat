package io.github.capengineer.vrmhabitat

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

internal enum class ActivityKind { READ, GAME, GOODNIGHT }
internal data class ActivityPose(
    val strength: Float,
    val gazePitch: Float,
    val gazeYaw: Float,
    val rocking: Float,
    val handWave: Float,
    val pageTurn: Float,
    val bodyBounce: Float,
    val prop: ActivityKind?,
    val handless: Boolean,
    val reaction: ReactionIcon? = null,
    val chop: IslandChopMotion.Frame? = null,
    val carryLogs:Boolean=false,
    val vignetteCrouch:Float=0f,
    val vignetteCheer:Boolean=false,
)

/** The resident plays an inexpensive local best-of-seven simulation. Its
 * score (not the decoration) decides how the resident moves at round end. */
internal object ResidentGame {
    data class Round(val resident: Int, val opponent: Int) {
        val won get() = resident > opponent
    }
    fun round(seed: Int): Round {
        var state = seed xor 0x457631d9
        var wins = 0
        repeat(7) {
            state = state * 1664525 + 1013904223
            if ((state ushr 27) < 18) wins++
        }
        return Round(wins, 7-wins)
    }
}

internal object ActivityMotion {
    private fun ramp(t: Float) = t.coerceIn(0f,1f).let { it * it * (3f - 2f * it) }
    private fun wave(t: Float) = sin(2f * PI.toFloat() * t)
    fun sample(kind: ActivityKind, elapsed: Float, hasHands: Boolean, gameSeed: Int = 0,
               relaxed: Boolean = false): ActivityPose {
        val t = if (elapsed.isFinite()) elapsed.coerceAtLeast(0f) else 0f
        val duration = if (kind == ActivityKind.GOODNIGHT) 2f else 8f
        val s = ramp(t/.35f) * ramp((duration-t)/.42f)
        val turning = ((t/2.8f)%1f).let { x -> if (x in 0.72f..0.94f) sin(PI.toFloat() * (x-.72f)/.22f) else 0f }
        val celebration = ramp((t - 5.6f)/.2f)*ramp((6.45f-t)/.32f)
        return when(kind) {
            ActivityKind.READ -> ActivityPose(s, 17f*s, wave(t*.31f)*3f*s, 1.25f*s*wave(t*.3f),
                0f, turning*s, 0f, kind.takeIf { s>.02f }, !hasHands)
            ActivityKind.GAME -> {
                val won = ResidentGame.round(gameSeed).won
                val strength = if (relaxed) .48f else 1f
                val win = if (won) celebration * strength else 0f
                val loss = if (won) 0f else celebration
                val reaction = when {
                    t !in 5.6f..5.96f -> null
                    won -> ReactionIcon.SPARKLE
                    relaxed -> null
                    else -> ReactionIcon.ANGRY
                }
                ActivityPose(s, (-4f + 16f*loss - 5f*win)*s,
                    wave(t*.29f)*3.2f*s, (4f*wave(t*.8f) - 5f*loss + 4f*win)*s,
                    if(hasHands) (wave(t*3f)*.17f*(1f-loss)+win)*s else 0f, 0f,
                    win*s*if(hasHands) .035f else .15f, kind.takeIf { s>.02f }, !hasHands, reaction)
            }
            ActivityKind.GOODNIGHT -> ActivityPose(s, 0f, -8f*s, s*wave(t*.8f)*2f,
                if(hasHands) s*(.5f+.5f*wave(t*3.1f)) else 0f, 0f,
                if(hasHands) 0f else .13f*s*cos((t-1f)*4f).coerceAtLeast(0f), null, !hasHands)
        }
    }
}
