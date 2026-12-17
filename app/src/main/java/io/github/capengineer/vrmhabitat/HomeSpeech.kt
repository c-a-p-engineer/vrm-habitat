package io.github.capengineer.vrmhabitat

import android.os.SystemClock

internal data class SpeechCue(val text:String,val alpha:Float)
internal class HomeSpeech(private val clock:()->Long=SystemClock::elapsedRealtime) {
    private var lastTap=-30_000L
    private var lastBottle=-90_000L
    private var at=0L
    private var shown=""
    private var lastLocal=""
    private var lastLocalAt=-90_000L
    private var closed=false
    private fun say(line:String,now:Long){shown=line;at=now}
    private fun sayLocal(line:String,now:Long){
        if(line==lastLocal&&now-lastLocalAt<90_000L)return
        lastLocal=line;lastLocalAt=now
        say(line,now)
    }
    @Synchronized fun local(contextLine:String){if(!closed&&sample()==null)sayLocal(contextLine,clock())}
    @Synchronized fun tap(contextLine:String){
        if(closed)return
        val now=clock()
        if(now-lastTap<7_000L)return
        lastTap=now;sayLocal(contextLine,now)
    }
    /** Only invoked on the collection edge, from the real visible, unlocked home. */
    @Synchronized fun bottle(showIslandLine:Boolean=true,canPresent:()->Boolean){
        if(closed||!canPresent())return
        val now=clock()
        if(now-lastBottle<65_000L)return
        lastBottle=now
        if(showIslandLine)sayLocal("［島の便り］浜辺に小さな瓶が流れ着いたよ。",now)
    }
    @Synchronized fun sample():SpeechCue? {
        if(closed)return null
        val age=clock()-at
        val lifetime=4700L
        if(shown.isBlank()||age !in 0L..lifetime)return null
        return SpeechCue(shown,minOf(1f,age/250f,(lifetime-age)/460f).coerceAtLeast(0f))
    }
    @Synchronized fun clear(){shown=""}
    @Synchronized fun close(){closed=true;clear()}
}
