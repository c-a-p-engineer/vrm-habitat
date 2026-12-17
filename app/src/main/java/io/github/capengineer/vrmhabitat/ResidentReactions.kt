package io.github.capengineer.vrmhabitat

import kotlin.math.PI
import kotlin.math.cos

/** Artwork is local to the scene: no vibration, audio, notifications or wallpaper overlays
 * on the lock screen. awake cues are emitted on event edges, not on rendering frames. */
internal enum class ReactionIcon { HEART, ANGRY, SPARKLE, ZZZ }
internal data class ReactionCue(val icon: ReactionIcon, val strength: Float, val rise: Float)

internal class ResidentReactions {
    private var input: ReactionIcon? = null
    private var awakeIcon: ReactionIcon? = null
    private var awakeAt: Long = 0L
    private var sleepAt: Long? = null
    private var lastBall: Long? = null
    private var lastRoll = 0f
    private var ballRestAt = 0L
    private var ballMoving = false

    /** The renderer feeds in the simulated ball's cumulative roll, not a generic timer.
     * Seating or loading a ball cannot count as successfully setting the ball in motion. */
    fun updateBall(nowMs: Long, id: Long?, rollDegrees: Float): ReactionIcon? {
        val now = nowMs.coerceAtLeast(0L)
        if (id == null || id != lastBall || !rollDegrees.isFinite()) {
            lastBall = id.takeIf { rollDegrees.isFinite() }
            lastRoll = if (rollDegrees.isFinite()) rollDegrees else 0f
            ballMoving = false
            ballRestAt = now
            return null
        }
        val advance = rollDegrees - lastRoll
        lastRoll = rollDegrees
        if (advance > .15f) {
            val start = !ballMoving
            ballMoving = true
            ballRestAt = now
            return if (start) ReactionIcon.HEART else null
        }
        if (advance < -1f || now - ballRestAt >= 420L) ballMoving = false
        return null
    }

    fun sample(nowMs: Long, event: ReactionIcon? = null,
               sleepingUnsupported: Boolean = false, suppressed: Boolean = false): ReactionCue? {
        val now = nowMs.coerceAtLeast(0L)
        val isNewEvent = event != input
        input = event
        if (suppressed) {
            sleepAt = null
            awakeIcon = null
            return null
        }
        if (sleepingUnsupported) {
            awakeIcon = null
            val start = sleepAt ?: now.also { sleepAt = it }
            val phase = ((now - start).coerceAtLeast(0L) % 2700L) / 2700f
            val wave = (.5f - .5f * cos(phase * 2f * PI.toFloat())).coerceIn(0f, 1f)
            return ReactionCue(ReactionIcon.ZZZ, .80f + .16f * wave, .25f * wave)
        }
        sleepAt = null
        if (isNewEvent && event != null && event != ReactionIcon.ZZZ) {
            awakeAt = now
            awakeIcon = event
        }
        val icon = awakeIcon ?: return null
        val age = (now - awakeAt).coerceAtLeast(0L)
        if (age >= 1120L) {
            awakeIcon = null
            return null
        }
        val strength = smooth((age + 45L) / 165f) * smooth((1120L - age) / 290f)
        return ReactionCue(icon, strength, smooth(age / 1120f))
    }

    private fun smooth(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
}

/** Screen-space placement tries above/right then the other side, with an expanded
 * head exclusion box and safe screen margins. All coordinates are OpenGL NDC. */
internal data class ReactionPlacement(val x: Float, val y: Float, val scaleX: Float, val scaleY: Float)
internal object ReactionScreen {
    fun place(
        headX: Float, headY: Float,
        headHalfX: Float, headHalfY: Float,
        aspect: Float, cue: ReactionCue
    ): ReactionPlacement? {
        if (!(headX.isFinite() && headY.isFinite() && headHalfX.isFinite() &&
                    headHalfY.isFinite() && aspect.isFinite() && aspect > 0f &&
                    cue.strength.isFinite() && cue.rise.isFinite())) return null
        if (headX !in -1f..1f || headY !in -1f..1f || headHalfX <= 0f || headHalfY <= 0f) return null
        // Glyph meshes fit inside +/-0.60 units. Keep physical dimensions roughly equal.
        val scaleY = (.155f * (.46f + .54f * cue.strength.coerceIn(0f, 1f)))
            .coerceAtMost(.245f * aspect)
        val scaleX = scaleY / aspect
        val margin = .036f
        val reachX = headHalfX + .60f * scaleX + margin
        val reachY = headHalfY + .60f * scaleY + margin
        val lift = .075f * cue.rise.coerceIn(0f, 1f)
        val up = (headY + headHalfY * .58f + lift).coerceIn(-.54f, .74f)
        fun valid(x: Float, y: Float): Boolean =
            x - .60f * scaleX > -.94f && x + .60f * scaleX < .94f &&
                y - .60f * scaleY > -.66f && y + .60f * scaleY < .87f
        val signs = if (headX > .28f) listOf(-1f, 1f) else listOf(1f, -1f)
        for (sign in signs) {
            val x = headX + sign * reachX
            if (valid(x, up)) return ReactionPlacement(x, up, scaleX, scaleY)
        }
        val y = headY + reachY + lift
        return if (valid(headX, y)) ReactionPlacement(headX, y, scaleX, scaleY) else null
    }
}
