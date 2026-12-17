package io.github.capengineer.vrmhabitat

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

/** Independent transition: going to sleep closes once, staying asleep does not re-blink. */
internal class SleepBlink {
    private var linear = 0f

    fun advance(closing: Boolean, dt: Float): Float {
        val step = dt.takeIf { it.isFinite() }?.coerceIn(0f, .25f) ?: 0f
        linear = (linear + if (closing) step / .56f else -step / .68f).coerceIn(0f, 1f)
        if (abs(1f - linear) < 1e-6f) linear = 1f
        if (linear < 1e-6f) linear = 0f
        return linear * linear * (3f - 2f * linear)
    }

    fun reset() { linear = 0f }
}

/** One bounded adapter for both VRM expression layouts. Subject = VRM1 node, VRM0 mesh. */
internal object VrmBlinkBindings {
    private const val MAX_BINDS = 64
    private const val MAX_BINDS_PER_SUBJECT = 8
    private data class Clip(val binds: List<Bind>, val binary: Boolean)
    data class Bind(val subject: Int, val target: Int, val weight: Float)
    data class Plan(val groups: Map<Int, List<Bind>>, val binary: Boolean)

    fun read(extensions: JSONObject, vrm0: Boolean, subjectCount: Int): Plan? {
        val groups = if (vrm0) extensions.optJSONObject("VRM")?.optJSONObject("blendShapeMaster")
            ?.optJSONArray("blendShapeGroups") else null
        val presets = if (!vrm0) extensions.optJSONObject("VRMC_vrm")?.optJSONObject("expressions")
            ?.optJSONObject("preset") else null
        fun getClip(n1: String, n0: String): Clip? {
            val obj = if (vrm0) groups?.let { arr ->
                (0 until minOf(arr.length(), 256)).firstNotNullOfOrNull { idx ->
                    arr.optJSONObject(idx)?.takeIf { it.optString("presetName").equals(n0, true) }
                }
            } else presets?.optJSONObject(n1)
            obj ?: return null
            // Material-only closures require another renderer feature; do not claim a partial close.
            if (obj.optJSONArray(if (vrm0) "materialValues" else "materialColorBinds").hasValues()
                    || obj.optJSONArray("textureTransformBinds").hasValues()) return null
            val raw = obj.optJSONArray(if (vrm0) "binds" else "morphTargetBinds") ?: return null
            if (raw.length() !in 1..MAX_BINDS) return null
            val binds = ArrayList<Bind>(raw.length())
            val maxWeight = if (vrm0) 100.0 else 1.0
            for (i in 0 until raw.length()) {
                val binding = raw.optJSONObject(i) ?: return null
                val subject = binding.optInt(if (vrm0) "mesh" else "node", -1)
                val target = binding.optInt("index", -1)
                val weight = binding.optDouble("weight", Double.NaN)
                if (subject !in 0 until subjectCount || target < 0 || !weight.isFinite() ||
                    weight !in 0.0..maxWeight) return null
                if (weight > 0.0) binds += Bind(subject, target, (weight / maxWeight).toFloat())
            }
            return if (binds.isEmpty()) null else Clip(binds, obj.optBoolean("isBinary"))
        }
        // Prefer the authored joint close; otherwise two independent wink binds together.
        val clips = getClip("blink", "blink")?.let { listOf(it) } ?: run {
            val left = getClip("blinkLeft", "blink_l") ?: return null
            val right = getClip("blinkRight", "blink_r") ?: return null
            listOf(left, right)
        }
        val all = clips.flatMap { it.binds }.groupBy { it.subject to it.target }.map { (_, items) ->
            // Shared target in each wink must not be applied twice at full strength.
            items.maxBy { it.weight }
        }
        val bySubject = all.groupBy { it.subject }
        if (bySubject.values.any { it.size > MAX_BINDS_PER_SUBJECT }) return null
        return Plan(bySubject, clips.any { it.binary })
    }

    private fun JSONArray?.hasValues(): Boolean = this != null && length() > 0
}
