package io.github.capengineer.vrmhabitat

import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.exp

/** Fixed bed-space anchor. Do not feed breathing or micro-motion into these coordinates. */
internal object BedsideCamera {
    data class Position(val x:Float,val y:Float,val z:Float)
    data class Shot(val eye:Position,val target:Position)
    fun enabled(follow:Boolean, lockScreen:Boolean, sleepingOrStretching:Boolean) =
        follow && !lockScreen && sleepingOrStretching

    /** Blend across getting up and lying down, but ignore breathing-scale roll at rest. */
    fun anchorRoll(roll:Float):Float {
        val t=((kotlin.math.abs(roll)-.12f)/.82f).coerceIn(0f,1f)
        return (if(roll<0f)-1.25f else 1.25f)*(t*t*(3f-2f*t))
    }

    fun advance(previous:Float, target:Boolean, elapsed:Float):Float {
        val desired=if(target)1f else 0f
        val blend=1f-exp(-2.4f*elapsed.coerceIn(0f,.15f))
        val result=previous+(desired-previous)*blend
        return if(kotlin.math.abs(desired-result)<.005f) desired else result
    }

    /** Models stand along +Y and face +Z; the sleep roll is about Z. */
    fun shot(root:Position, scale:Float, sleepRoll:Float, aspect:Float):Shot {
        val s=scale.coerceAtLeast(.1f)
        val headX=-sin(sleepRoll)
        val headY=cos(sleepRoll)
        val target=Position(root.x+headX*s*.77f,root.y+headY*s*.77f,root.z+.10f*s)
        val distance=s*(if(aspect<.8f)3.55f else 2.75f)
        return Shot(Position(target.x+.43f*s,target.y+.57f*s,target.z+distance),target)
    }

    /** Recline is -86 degrees about X: the head is toward the headboard (-Z)
     * and the model's frontal +Z direction faces upwards, not toward the room.
     */
    fun reclinedShot(root:Position, scale:Float, aspect:Float, seconds:Float=0f):Shot {
        val s=scale.coerceAtLeast(.1f)
        val target=Position(root.x,root.y+.14f*s,root.z-.73f*s)
        val height=s*(if(aspect<.8f)2.78f else 2.48f)
        val t = (seconds.takeIf { it.isFinite() } ?: 0f) % 30f
        val drift = sin(t * (2.0 * kotlin.math.PI / 30.0).toFloat()) * .24f
        val lift = (1f - cos(t * (2.0 * kotlin.math.PI / 30.0).toFloat())) * .045f
        return Shot(Position(target.x+(.78f+drift)*s,target.y+height+lift*s,target.z+.90f*s),target)
    }

    /** Recover the baseline eye and forward direction from a rigid OpenGL view matrix.
     * Interpolate eye and look-target, not matrix elements (which shears the image).
     */
    fun blendView(view:FloatArray, shot:Shot, weight:Float):Shot {
        if(weight>=1f)return shot
        val ex=-(view[0]*view[12]+view[1]*view[13]+view[2]*view[14])
        val ey=-(view[4]*view[12]+view[5]*view[13]+view[6]*view[14])
        val ez=-(view[8]*view[12]+view[9]*view[13]+view[10]*view[14])
        val lookDepth=6f
        return Shot(Position(mix(ex,shot.eye.x,weight),mix(ey,shot.eye.y,weight),mix(ez,shot.eye.z,weight)),
            Position(mix(ex-view[2]*lookDepth,shot.target.x,weight),
                     mix(ey-view[6]*lookDepth,shot.target.y,weight),
                     mix(ez-view[10]*lookDepth,shot.target.z,weight)))
    }

    /** View of the room, independent of the model and its animation. */
    fun highAngle()=Shot(Position(1.35f,3.35f,1.55f),Position(0f,-.35f,-6.15f))

    fun mix(base:Float, bedside:Float, blend:Float)=base+(bedside-base)*blend
}
