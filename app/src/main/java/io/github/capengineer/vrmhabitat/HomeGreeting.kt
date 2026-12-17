package io.github.capengineer.vrmhabitat

/** Persist only after at least one complete presentation was actually drawn. */
internal class HomeGreeting(alreadySeen:Boolean) {
    private var complete=alreadySeen
    private var shown=0f
    fun phase(eligible:Boolean):Float?=shown.takeIf{eligible&&!complete}
    /** Call only after an eligible frame was successfully presented. */
    fun didPresent(eligible:Boolean,dt:Float):Boolean {
        if(!eligible||complete||!dt.isFinite())return false
        shown+=dt.coerceIn(0f,.12f)
        if(shown<2.6f)return false
        complete=true
        return true
    }
}
