package io.github.capengineer.vrmhabitat

/** Deterministic island weather from habitat time alone; no weather service or wall clock. */
internal object IslandWeather {
    enum class Kind(val rain:Float,val shade:Float) {
        CLEAR(0f,0f), CLOUDY(0f,.31f), RAIN(.62f,.56f), STORM(1f,.72f);
        val wet get()=rain>0f
    }

    fun at(dayNumber:Int,minuteOfDay:Int):Kind {
        val m=Math.floorMod(minuteOfDay,1440)
        val d=dayNumber+Math.floorDiv(minuteOfDay,1440)
        // Morning and late afternoon bookend a passing front, rather than rerolling every hour.
        val chance=random(d)
        val start=10*60+random(d+1141)%121
        val end=16*60+random(d+2999)%121
        return when {
            chance<11 && m in start..end -> if(m in (start+75)..(end-75))Kind.STORM else Kind.RAIN
            chance<42 && m in start..end -> Kind.RAIN
            chance<52 && m in (start-120)..(end+120) -> Kind.CLOUDY
            else -> Kind.CLEAR
        }
    }

    private fun random(day:Int):Int {
        var h=day xor 0x53d1982f
        h=(h xor (h ushr 16))*-2048144789
        h=(h xor (h ushr 13))*-1028477387
        h=h xor (h ushr 16)
        return (h ushr 1)%100
    }

    class Transition {
        private var amount=0f
        private var rawRain=0f
        // Cloud closes over the sky first, and reopens only after the last drops.
        val rain get()=if(rawRain<=.24f)0f else rawRain*((rawRain-.24f)/.15f).coerceIn(0f,1f)
        fun advance(normal:DaySky.Frame,kind:Kind,dt:Float):DaySky.Frame {
            val step=(if(dt.isFinite())dt.coerceIn(0f,.25f)else 0f)/2.2f
            amount+=(kind.shade-amount).coerceIn(-step,step)
            rawRain+=(kind.rain-rawRain).coerceIn(-step,step)
            val open=(1f-rawRain/.24f).coerceIn(0f,1f)
            return tint(normal,amount,open*open*(3f-2f*open))
        }
    }

    fun shade(normal:DaySky.Frame,kind:Kind):DaySky.Frame=tint(normal,kind.shade,if(kind.wet)0f else 1f)
    private fun tint(normal:DaySky.Frame,amount:Float,clearance:Float):DaySky.Frame {
        if(amount<=0f&&clearance==1f)return normal
        fun mix(a:Int,b:Int):Int {
            fun c(s:Int):Int {
                val lo=(a shr s) and 255;val hi=(b shr s) and 255
                return (lo+(hi-lo)*amount+.5f).toInt()
            }
            return (c(16) shl 16) or (c(8) shl 8) or c(0)
        }
        val high=if(normal.moon)0x232636 else 0x525e73
        val low=if(normal.moon)0x42495a else 0x8592a1
        return normal.copy(top=mix(normal.top,high),horizon=mix(normal.horizon,low),
            star=normal.star*(1f-amount)*clearance,bodyVisibility=normal.bodyVisibility*clearance)
    }
}

