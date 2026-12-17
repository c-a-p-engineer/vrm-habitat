package io.github.capengineer.vrmhabitat

import kotlin.math.PI
import kotlin.math.sin

/** Readable local-time cue, independent of network and real-world weather. */
internal object DaySky {
    data class Frame(val top:Int,val horizon:Int,val x:Float,val y:Float,val moon:Boolean,val star:Float,
                     val moonMix:Float=if(moon)1f else 0f,val bodyVisibility:Float=1f)
    fun at(hour:Float):Frame {
        val h=if(hour.isFinite())((hour%24f)+24f)%24f else 12f
        val day=h in 6f..<18.5f
        val q=if(day)(h-6f)/12.5f else ((if(h<6f)h+24f else h)-18.5f)/11.5f
        val arch=sin((q.coerceIn(0f,1f)*PI).toFloat()).coerceAtLeast(0f)
        val x=.19f+.63f*q
        val y=.61f+(if(day).28f else .24f)*arch
        val top=when {
            h in 5.4f..<7.5f->color(0x626f9f,0x92c9ec,(h-5.4f)/2.1f)
            h in 7.5f..<16.1f->0x92c9ec
            h in 16.1f..<19.75f->color(0x92c9ec,0x33395c,(h-16.1f)/3.65f)
            else->0x33395c
        }
        val horizon=when{
            h in 5.1f..<6.6f->color(0x657096,0xffc79e,(h-5.1f)/1.5f)
            h in 6.6f..<9.15f->color(0xffc79e,0xe1f2f4,(h-6.6f)/2.55f)
            h in 9.15f..<16.1f->0xe1f2f4
            h in 16.1f..<17.9f->color(0xe1f2f4,0xf9a17e,(h-16.1f)/1.8f)
            h in 17.9f..<19.8f->color(0xf9a17e,0x657096,(h-17.9f)/1.9f)
            else->0x657096
        }
        val star=when{h<4.8f||h>=20.2f->1f;h<6f->(6f-h)/1.2f;h>=18.5f->(h-18.5f)/1.7f;else->0f}.coerceIn(0f,1f)
        return Frame(top,horizon,x,y,!day,star)
    }
    private fun color(a:Int,b:Int,f:Float):Int {
        val t=f.coerceIn(0f,1f)
        fun channel(i:Int):Int{
            val x=(a shr i)and 255; val y=(b shr i)and 255
            return (x+(y-x)*t).toInt()
        }
        return (channel(16)shl 16)or(channel(8)shl 8)or channel(0)
    }
}

