package io.github.capengineer.vrmhabitat

/** Display-only battery-saver appearance. Resident schedules never read this state. */
internal class IslandPower {
    private var amount = 0f
    private val dusk = DaySky.at(17.65f)
    private val eased get() = amount*amount*(3f-2f*amount)
    val lightingScale get() = 1f-.17f*eased

    fun advance(normal:DaySky.Frame,saver:Boolean,duskEnabled:Boolean,dt:Float):DaySky.Frame {
        val step=(if(dt.isFinite())dt.coerceIn(0f,.25f) else 0f)/2.8f
        val target=if(saver&&duskEnabled)1f else 0f
        amount=(amount+(target-amount).coerceIn(-step,step)).coerceIn(0f,1f)
        if(amount==0f)return normal
        if(amount==1f)return if(normal.moon==dusk.moon)dusk else dusk.copy(moon=normal.moon)
        val t=eased
        fun mix(a:Float,b:Float)=a+(b-a)*t
        fun color(a:Int,b:Int):Int {
            fun channel(s:Int)= (mix(((a shr s) and 255).toFloat(),((b shr s) and 255).toFloat())+.5f).toInt()
            return (channel(16) shl 16) or (channel(8) shl 8) or channel(0)
        }
        return normal.copy(top=color(normal.top,dusk.top),horizon=color(normal.horizon,dusk.horizon),
            x=mix(normal.x,dusk.x),y=mix(normal.y,dusk.y),star=mix(normal.star,dusk.star),
            moonMix=mix(normal.moonMix,dusk.moonMix))
    }

    companion object {
        /** This only throttles visible frames; a hidden surface must stay unscheduled. */
        fun frameDelayMs(saver:Boolean,baseDelayMs:Long):Long=if(saver)maxOf(67L,baseDelayMs)else baseDelayMs
    }
}
