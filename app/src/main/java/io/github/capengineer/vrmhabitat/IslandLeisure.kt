package io.github.capengineer.vrmhabitat

import kotlin.math.*

/** Bounded, non-consuming visual breaks; every move still passes through the normal path solver. */
internal object IslandLeisure {
    enum class Kind(val duration:Float) { CRAB(5.8f), CAMERA(3.9f), RAIN(5.3f), THUNDER(4.6f), SHALLOWS(6.3f), TIDE(6.6f), MEADOW(6.4f), RAIN_TRAIL(6.2f);
        val weatherCover get()=this==RAIN||this==THUNDER
    }
    enum class Beat { NOTICE, MOVE, POSE, SETTLE }
    data class Run(val kind:Kind,val zone:HouseZone,val origin:RoomPoint,val target:RoomPoint,val side:Float)
    data class Frame(val point:RoomPoint,val beat:Beat,val speed:Float,val cue:String?,val crab:IslandWildlife.Animal?,val hop:Float,val dip:Float=0f)
    fun choose(zone:HouseZone,origin:RoomPoint,seed:Long,count:Long,wet:Boolean,storm:Boolean,covered:Boolean):Run? {
        val h=seed xor (count*972663749L)
        val side=if(origin.x>.25f)-1f else if(origin.x<-.25f)1f else if(h and 1L==0L)-1f else 1f
        val kind=when {
            wet&&covered->if(storm)Kind.THUNDER else Kind.RAIN
            wet||count<2L->return null
            count%4L!=0L&&Math.floorMod(h,100L)>=16L->return null
            zone==HouseZone.SEA&&origin.d in 10.25f..12.44f&&Math.floorMod(h,3L)==0L->Kind.SHALLOWS
            zone==HouseZone.SEA&&origin.d in 6.15f..11.95f->Kind.CRAB
            zone in setOf(HouseZone.SEA,HouseZone.FOREST,HouseZone.GARDEN,HouseZone.MOUNTAIN)&&origin.d in 6.5f..10.75f->Kind.CAMERA
            else->return null
        }
        val target=when(kind){
            Kind.CRAB->RoomPoint((origin.x+side*.96f).coerceIn(-1.55f,1.55f),(origin.d+.15f).coerceAtMost(11.94f))
            Kind.CAMERA->RoomPoint(origin.x*.72f,(origin.d-1.30f).coerceAtLeast(5.85f))
            Kind.RAIN->RoomPoint(origin.x+side*.10f,origin.d)
            Kind.THUNDER->origin
            Kind.TIDE,Kind.MEADOW,Kind.RAIN_TRAIL->origin
            Kind.SHALLOWS->RoomPoint(origin.x.coerceIn(-2f,2f),IslandNavigation.SHORE_D-.035f)
        }
        return Run(kind,zone,origin,target,side)
    }
    fun frame(r:Run,seconds:Float):Frame {
        val t=seconds.takeIf{it.isFinite()}?.coerceAtLeast(0f)?:0f
        val endMove=when(r.kind){Kind.CRAB->3.95f;Kind.CAMERA->2.15f;Kind.RAIN,Kind.THUNDER->2.9f;Kind.SHALLOWS->3.0f;Kind.TIDE,Kind.MEADOW,Kind.RAIN_TRAIL->4.50f}
        val b=when {t<.55f->Beat.NOTICE;t<endMove->Beat.MOVE;t<r.kind.duration-(if(r.kind==Kind.SHALLOWS)1.85f else .58f)->Beat.POSE;else->Beat.SETTLE}
        val u=((t-.55f)/(endMove-.55f)).coerceIn(0f,1f)
        val q=u*u*(3f-2f*u)
        val back=((t-(r.kind.duration-1.85f))/1.85f).coerceIn(0f,1f)
        val travel=when(r.kind){
            Kind.RAIN->sin(q*PI.toFloat())
            Kind.SHALLOWS->q*(1f-back*back*(3f-2f*back))
            else->q
        }
        val raw=IslandNavigation.mix(r.origin,r.target,travel)
        val p=if(r.kind==Kind.CRAB||r.kind==Kind.SHALLOWS){
            if(travel==0f)raw else raw.copy(d=CrescentCoast.dryBeachDepth(raw.x,raw.d))
        }else raw
        val dip=if(r.kind==Kind.SHALLOWS&&b==Beat.POSE)
            sin(((t-endMove)/(r.kind.duration-1.85f-endMove)).coerceIn(0f,1f)*PI.toFloat()) else 0f
        val crab=if(r.kind==Kind.CRAB||r.kind==Kind.TIDE){
            val x=(p.x+r.side*(.42f+.11f*q)).coerceIn(-2.03f,2.03f)
            val d=CrescentCoast.dryBeachDepth(x,(p.d+.19f).coerceAtMost(12.14f))
            IslandWildlife.Animal("wild_crab",x,d,.02f,.99f,if(r.side>0f)24f else -24f)
        }else null
        val cue=when(r.kind){
            Kind.CRAB->if(b==Beat.NOTICE||b==Beat.POSE)"🦀" else null
            Kind.CAMERA->if(b==Beat.MOVE)"💨" else if(b==Beat.POSE)"✨" else null
            Kind.RAIN->if(b==Beat.NOTICE)"🌧️" else if(b==Beat.POSE)"🪨✨" else null
            Kind.THUNDER->if(b==Beat.NOTICE)"⚡" else if(b==Beat.POSE)"♥" else null
            Kind.SHALLOWS->if(b==Beat.POSE)"💦" else null
            Kind.TIDE->if(b==Beat.NOTICE||b==Beat.POSE)"🌊🦀" else null
            Kind.MEADOW->if(b==Beat.POSE)"🍃🐦" else null
            Kind.RAIN_TRAIL->if(b==Beat.POSE)"💧⛰️" else null
        }
        val hop=when{
            r.kind==Kind.THUNDER&&b==Beat.NOTICE->.10f*sin(t/.55f*PI.toFloat())
            r.kind==Kind.RAIN&&b==Beat.MOVE->.034f*abs(sin(u*6.2831853f))
            else->0f
        }
        return Frame(p,b,if(r.kind==Kind.CAMERA)2.6f else if(r.kind==Kind.CRAB)1.98f else if(r.kind in setOf(Kind.SHALLOWS,Kind.TIDE,Kind.MEADOW,Kind.RAIN_TRAIL))1.45f else .8f,cue,crab,hop,dip)
    }
}
