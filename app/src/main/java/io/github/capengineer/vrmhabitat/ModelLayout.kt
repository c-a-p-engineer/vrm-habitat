package io.github.capengineer.vrmhabitat

/** Shared normalized composition for live preview and wallpaper. */
data class ModelLayout(val scale:Float=1f,val x:Float=0f,val y:Float=0f,val floor:Float=.83f){
    fun scaleFactor()=safe(scale,.5f,1.8f,1f)
    fun footY()=(safe(floor,.55f,.97f,.83f)+safe(y,-.15f,.15f,0f)).coerceIn(.55f,.97f)
    // A large character can intentionally fill/crop the screen; limit autonomous travel.
    fun centerX(wander:Float):Float{
        val room=(.42f-.17f*scaleFactor()).coerceAtLeast(.08f)
        return (safe(x,-.20f,.20f,0f)+safe(wander,-.30f,.30f,0f)*.85f).coerceIn(-room,room)
    }
    companion object{
        fun safe(value:Float,min:Float,max:Float,fallback:Float)=if(value.isFinite())value.coerceIn(min,max) else fallback
    }
}
