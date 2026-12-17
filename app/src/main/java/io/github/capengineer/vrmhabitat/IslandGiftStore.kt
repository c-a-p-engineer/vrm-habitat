package io.github.capengineer.vrmhabitat

import android.content.Context
import android.provider.Settings
import android.os.SystemClock

internal class IslandGiftStore(context:Context){
    private val app=context.applicationContext
    private val p=app.getSharedPreferences("island-gifts",Context.MODE_PRIVATE)
    var last:Long?=null
    private var pending=0L
    private val boot=runCatching{Settings.Global.getInt(app.contentResolver,Settings.Global.BOOT_COUNT,-1)}.getOrDefault(-1)
    fun read():IslandGifts.State= synchronized(gate) {
        IslandGifts.State(p.getInt("points",0),p.getLong("visible",0),p.getLong("start",-1),p.getLong("last",-1),p.getInt("boot",-1),
            p.getStringSet("gifts",emptySet()).orEmpty().mapNotNull{n->IslandGifts.Gift.entries.firstOrNull{it.name==n}}.toSet())
    }
    private fun save(s:IslandGifts.State){
        p.edit().putInt("points",s.points).putLong("visible",s.visibleMs).putLong("start",s.windowStart)
            .putLong("last",s.lastElapsed).putInt("boot",s.boot).putStringSet("gifts",s.gifts.map{it.name}.toSet()).apply()
    }
    fun sample(now:Long,eligible:Boolean):Boolean=synchronized(gate){
        if(!eligible){flush(now);last=null;return@synchronized false}
        val prior=last;last=now
        if(prior!=null){
            val duration=(now-maxOf(prior,claimedUntil)).coerceIn(0,150L)
            pending+=duration
            claimedUntil=maxOf(claimedUntil,now)
        }
        if(pending>=5000){flush(now);true}else false
    }
    private fun flush(now:Long){
        if(pending<=0)return
        val s=read()
        val after=IslandGifts.accrue(s,pending,maxOf(now,last?:now),boot)
        save(after)
        pending=0
    }
    fun redeem(gift:IslandGifts.Gift):Boolean=synchronized(gate){
        val s=read();val n=IslandGifts.redeem(s,gift)
        if(s==n)false else { save(n);true }
    }
    companion object{private val gate=Any();private var claimedUntil=0L}
}
