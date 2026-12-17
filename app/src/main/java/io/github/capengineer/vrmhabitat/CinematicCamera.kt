package io.github.capengineer.vrmhabitat

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * A continuous shallow orbit, with framing chosen by the resident's visible action.
 * This controller owns only transient offsets. Never save its output in SceneStore.
 */
internal class CinematicCamera {
    enum class Intent { OBSERVE, TRAVEL, WORK, REST, REACTION }
    private var phase = 0f
    private var previous: CameraFraming? = null
    private var oldIntent = Intent.OBSERVE
    private var hold = 0f
    private var oldZone: HouseZone? = null
    private var entranceAge = 3f

    fun reset() {
        previous = null
        oldIntent = Intent.OBSERVE
        hold = 0f
        oldZone = null
        entranceAge = 3f
    }

    fun advance(dt: Float, base: CameraFraming, point: RoomPoint, zone: HouseZone,
                intent: Intent, enabled: Boolean, motion: Float = 1f): AutomaticCamera.Frame {
        if (!enabled) {
            reset()
            return AutomaticCamera.Frame(base)
        }
        val step = dt.takeIf { it.isFinite() }?.coerceIn(0f, .20f) ?: 0f
        val strength = motion.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 1f
        if (intent == Intent.REACTION && oldIntent != Intent.REACTION) hold = .55f
        if (oldZone != zone || (intent == Intent.WORK && oldIntent != Intent.WORK)) entranceAge = 0f
        oldZone = zone
        entranceAge = (entranceAge + step).coerceAtMost(3f)
        val handover = ((entranceAge - .65f) / 1.05f).coerceIn(0f, 1f)
        val settled = handover * handover * (3f - 2f * handover)
        oldIntent = intent
        val held = hold > 0f
        hold = (hold - step).coerceAtLeast(0f)
        val phaseSpeed = when (intent) {
            Intent.WORK, Intent.REST -> .16f
            Intent.TRAVEL -> .25f
            Intent.OBSERVE, Intent.REACTION -> .29f
        }
        if (!held) phase = (phase + phaseSpeed * step) % TAU

        val outdoor = FieldTravel.isOutdoor(zone)
        val swing = when (intent) {
            Intent.WORK -> 3.5f
            Intent.TRAVEL -> 6f
            Intent.REST -> 2.5f
            Intent.OBSERVE, Intent.REACTION -> 5.5f
        } * strength
        val depth = point.d.takeIf { it.isFinite() }?.coerceIn(4f, 12f) ?: 6f
        val x = (point.x.takeIf { it.isFinite() } ?: 0f).coerceIn(-1.4f, 1.4f)
        val follow = if (intent == Intent.TRAVEL || intent == Intent.WORK) .17f else .12f
        val pitch = when {
            zone == HouseZone.RIVER -> -4f
            zone == HouseZone.CAVE -> 2f
            outdoor && intent == Intent.WORK -> 1.5f
            outdoor -> 3.5f
            intent == Intent.WORK -> 2f
            else -> .9f
        }
        val actionZoom = when {
            zone == HouseZone.RIVER -> if (intent == Intent.WORK) .91f else .84f
            outdoor && intent == Intent.TRAVEL -> .88f
            outdoor && intent == Intent.WORK -> 1.03f
            outdoor -> .90f
            intent == Intent.WORK -> 1.11f
            intent == Intent.REST -> .98f
            else -> 1f
        }
        val opening = when { zone == HouseZone.RIVER -> .84f; outdoor -> .88f; else -> .94f }
        val zoom = if (intent == Intent.REST || intent == Intent.REACTION) actionZoom else mix(opening, actionZoom, settled)
        val yawOffset = sin(phase) * swing * (.6f + .4f * settled)
        val minPivotCompensation = -.0105f * (depth - 6f) * yawOffset
        val target = CameraFraming.clamped(base.panX + (if(zone==HouseZone.RIVER)-.045f else 0f) + (-follow * x).coerceIn(-.17f,.17f) +
            minPivotCompensation.coerceIn(-.055f, .055f),
            base.panY + .023f * sin(phase + .7f) * strength,
            base.yaw + yawOffset + (if(zone==HouseZone.RIVER)-7.5f else 0f), base.pitch + pitch + sin(phase + 1f) * .9f * strength,
            base.zoom * zoom)
        val p = previous ?: base
        if (held) return AutomaticCamera.Frame(p)
        val k = 1f - exp(-(2.1f + .45f * settled) * step)
        return AutomaticCamera.Frame(CameraFraming.clamped(
            mix(p.panX, target.panX,k),mix(p.panY, target.panY,k),
            mix(p.yaw,target.yaw,k),mix(p.pitch,target.pitch,k),mix(p.zoom,target.zoom,k)
        ).also { previous = it })
    }

    companion object {
        private val TAU = (2.0 * PI).toFloat()
        private fun mix(a: Float,b: Float,k: Float) = a + (b-a)*k
        fun intent(action: Action, working: Boolean, sleeping: Boolean, reaction: Boolean = false): Intent = when {
            sleeping -> Intent.REST
            reaction -> Intent.REACTION
            action == Action.WANDER || action == Action.EXPLORE -> Intent.TRAVEL
            working -> Intent.WORK
            else -> Intent.OBSERVE
        }
    }
}
