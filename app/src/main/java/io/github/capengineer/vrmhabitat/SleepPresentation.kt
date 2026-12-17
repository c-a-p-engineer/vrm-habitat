package io.github.capengineer.vrmhabitat

/** Stable closed eyes throughout rest; unsupported imported models do not fake the morph. */
internal object SleepPresentation {
    fun closeup(sleeping:Boolean, supported:Boolean, settled:Float)=
        sleeping && supported && settled>.7f
}
