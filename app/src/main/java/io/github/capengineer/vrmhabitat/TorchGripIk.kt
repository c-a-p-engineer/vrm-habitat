package io.github.capengineer.vrmhabitat

import kotlin.math.sqrt
import kotlin.math.sin

/** Two-bone torch reach in model space, where +Z is the resident's forward axis. */
internal object TorchGripIk {
    data class V(val x: Float, val y: Float, val z: Float) {
        operator fun plus(b: V) = V(x + b.x, y + b.y, z + b.z)
        operator fun minus(b: V) = V(x - b.x, y - b.y, z - b.z)
        operator fun times(s: Float) = V(x * s, y * s, z * s)
        fun dot(b: V) = x * b.x + y * b.y + z * b.z
        fun cross(b: V) = V(y * b.z - z * b.y, z * b.x - x * b.z, x * b.y - y * b.x)
        fun length() = sqrt(dot(this))
        fun unit() = this * (1f / length().coerceAtLeast(.00001f))
    }

    data class Reach(val elbow: V, val wrist: V)

    fun solve(shoulder: V, elbow: V, wrist: V, otherShoulder: V, phase: Float): Reach? {
        val upper = (elbow - shoulder).length()
        val lower = (wrist - elbow).length()
        if (!upper.isFinite() || !lower.isFinite() || upper < .008f || lower < .008f) return null
        val reach = upper + lower
        val outward = if (shoulder.x < otherShoulder.x) -1f else 1f
        val sway = phase.takeIf(Float::isFinite)?.let { .045f * sin(it) } ?: 0f
        val direction = V(.14f * outward, -.24f + sway, .82f)
        val aim = direction.unit()
        val distance = (reach * direction.length()).coerceIn(kotlin.math.abs(upper - lower) + .001f, reach - .001f)
        val offset = (upper * upper - lower * lower + distance * distance) / (2f * distance)
        val pole = V(.26f * outward, -1f, .05f)
        val towardElbow = (pole - aim * pole.dot(aim)).unit()
        val bend = sqrt((upper * upper - offset * offset).coerceAtLeast(0f))
        return Reach(shoulder + aim * offset + towardElbow * bend, shoulder + aim * distance)
    }
}
