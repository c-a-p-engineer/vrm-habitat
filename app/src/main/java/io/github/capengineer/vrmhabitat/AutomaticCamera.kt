package io.github.capengineer.vrmhabitat

import kotlin.random.Random

/** Optional, temporary camera offsets. Never modifies the user's saved camera. */
internal class AutomaticCamera(seed:Long=0L){
    data class Frame(val camera:CameraFraming,val faceMix:Float=0f,val islandOrbit:IslandOrbit.Shot?=null)
    private val rng=Random(seed)
    private var untilNext=14f
    private var elapsed=0f
    private var inShot=false
    private var nextPortrait=false
    private var manualHold=0f
    private var direction=1f

    fun manual(){
        inShot=false;elapsed=0f;manualHold=20f;untilNext=0f
    }
    fun pause(){
        if(inShot){inShot=false;elapsed=0f;untilNext=14f}
    }
    fun advance(dt:Float,enabled:Boolean,allowed:Boolean,base:CameraFraming):Frame{
        if(!enabled){inShot=false;elapsed=0f;untilNext=14f;manualHold=0f;return Frame(base)}
        if(!allowed){pause();return Frame(base)}
        val step=ModelLayout.safe(dt,0f,.25f,0f)
        if(manualHold>0f){manualHold=(manualHold-step).coerceAtLeast(0f);return Frame(base)}
        if(!inShot){
            untilNext-=step
            if(untilNext>0f)return Frame(base)
            direction=if(rng.nextBoolean())1f else -1f
            inShot=true
        }
        val length=if(nextPortrait)5.5f else 7.5f
        val q=(elapsed/length).coerceIn(0f,1f)
        val envelope=smooth(q/.25f)*smooth((1f-q)/.28f)
        val result=if(nextPortrait)Frame(base,envelope)else Frame(CameraFraming.clamped(
            base.panX+.045f*direction*envelope,base.panY+.028f*envelope,
            base.yaw+7f*direction*envelope,base.pitch+3.5f*envelope,base.zoom))
        elapsed+=step
        if(elapsed>=length){
            inShot=false;elapsed=0f;untilNext=22f+rng.nextFloat()*17f;nextPortrait=!nextPortrait
        }
        return result
    }
    companion object{
        private fun smooth(x:Float):Float{val a=x.coerceIn(0f,1f);return a*a*(3f-2f*a)}
        fun allows(action:Action):Boolean=when(action){
            Action.IDLE,Action.WANDER,Action.LOOK,Action.SLEEP,Action.EXPLORE,Action.CHEER->true
            else->false
        }
    }
}
