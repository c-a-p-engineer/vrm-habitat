package io.github.capengineer.vrmhabitat

import java.time.Instant
import java.time.ZoneId

internal class HabitatClock(private val anchor: Long, rate: Int, private val zone: ZoneId = ZoneId.systemDefault(), private val origin: Int = 420) {
    private val speed=rate.takeIf{it in rates}?:24
    data class Reading(val minute:Int,val day:Int)
    fun at(now:Long):Reading {
        if(speed==1) {
            val local=Instant.ofEpochMilli(now).atZone(zone)
            return Reading(local.hour*60+local.minute,local.toLocalDate().toEpochDay().toInt())
        }
        val ms=(now-anchor).coerceAtLeast(0L)
        // Integrate in integer minutes without multiplying a Unix timestamp.
        val value=origin+ms/60000L*speed+(ms%60000L)*speed/60000L
        return Reading((value%1440L).toInt(),Instant.ofEpochMilli(anchor).atZone(zone).toLocalDate().toEpochDay().toInt()+(value/1440L).toInt())
    }
    companion object {val rates=listOf(1,2,6,24,60); val normalRates=listOf(1,2)}
}
