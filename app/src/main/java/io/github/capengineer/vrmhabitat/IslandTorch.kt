package io.github.capengineer.vrmhabitat

import kotlin.math.sin

internal object IslandTorch {
    fun show(requested:Boolean,moonMix:Float,wetness:Float,outdoor:Boolean,lockScreen:Boolean,
             reclined:Boolean,aboard:Boolean,walking:Boolean,fire:Boolean,canHold:Boolean):Boolean =
        requested&&moonMix>=.90f&&wetness<.065f&&outdoor&&!lockScreen&&!reclined&&!aboard&&walking&&fire&&canHold

    // A low-amplitude, deterministic flutter: never strong enough to flash or pulse the whole scene.
    fun strength(time:Float):Float {
        val t=if(time.isFinite())time else 0f
        return .76f+.055f*sin(t*7.1f)+.035f*sin(t*11.3f)
    }
}
