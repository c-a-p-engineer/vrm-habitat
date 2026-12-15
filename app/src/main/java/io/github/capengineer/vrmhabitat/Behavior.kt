package io.github.capengineer.vrmhabitat

import kotlin.math.*

data class Pose(val x: Float, val yaw: Float, val jump: Float, val squash: Float)
object Behavior {
    // Deterministic cycle: wander, rest, play. No background simulation or network.
    fun pose(seconds: Float, sinceTouch: Float): Pose {
        val t = seconds.coerceAtLeast(0f)
        val phase = t % 24f
        val moving = phase < 13f
        val x = if(moving) sin(phase*PI.toFloat()/6.5f)*.26f else 0f
        val yaw = if(moving) sin(phase*.8f)*.60f else sin(phase*.7f)*.22f
        val play = phase in 17f..21f
        val touch = sinceTouch in 0f..1.2f
        val jump = when {
            touch -> sin(sinceTouch*PI.toFloat()/1.2f)*.17f
            play -> abs(sin((phase-17)*PI.toFloat()*1.4f))*.12f
            moving -> abs(sin(phase*7f))*.025f
            else -> 0f
        }
        return Pose(x,yaw,jump,1f+sin(t*2.7f)*.018f)
    }
}
