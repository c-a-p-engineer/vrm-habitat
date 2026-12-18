package io.github.capengineer.vrmhabitat

import kotlin.math.exp
import kotlin.math.hypot

/** Keeps a clear view of the villager without changing the intentional orbit bearing. */
internal class IslandTreeCamera {
    data class Obstacle(val x:Float,val d:Float,val w:Float,val deep:Float,val bottom:Float,val top:Float,val leaf:Boolean,val first:Int=-1,val count:Int=0){
        fun shift(p:RoomPoint,base:Int=0)=copy(x=x+p.x,d=d+p.d,first=if(first<0)first else first+base)
    }
    data class Adjustment(val inward:Float,val side:Float,val up:Float,val fadeFirst:Int=-1,val fadeCount:Int=0,val fade:Float=0f)
    private var last=Float.NaN
    private var leafTime=0f
    private var clearTime=0f
    private var direction=1f
    private var current=Adjustment(0f,0f,0f)
    private var wanted=current
    private var fallback=false
    fun reset(){last=Float.NaN;leafTime=0f;clearTime=0f;fallback=false;direction=1f;current=Adjustment(0f,0f,0f);wanted=current}
    fun advance(time:Float,eye:IslandSightline.Point,actor:IslandSightline.Point,
        obstacles:List<Obstacle>,minDistance:Float=2.4f):Adjustment{
        if(!eye.finite()||!actor.finite()||!time.isFinite()){reset();return current}
        if(time<last)reset()
        val dt=if(last.isFinite())(time-last).coerceIn(0f,.12f)else 0f
        last=time
        val first=hit(eye,actor,obstacles)
        leafTime=if(first?.leaf==true)leafTime+dt else 0f
        val block=first!=null&&(!first.leaf||leafTime>=.18f)
        if(block){
            val distance=hypot(eye.x-actor.x,eye.d-actor.d)
            val limit=(1f-minDistance/distance.coerceAtLeast(.01f)).coerceIn(0f,.72f)
            val pull=(first!!.t+.22f/distance.coerceAtLeast(.01f)).coerceAtMost(limit)
            val near=between(eye,actor,pull)
            fallback=false
            wanted=if(hit(near,actor,obstacles)==null)Adjustment(pull,0f,0f) else {
                if(current.side==0f&&current.up==0f) direction=if(eye.x>=first.x)1f else -1f
                val options=listOf(Adjustment(pull,direction*.72f,0f),Adjustment(pull,-direction*.72f,0f),
                    Adjustment(pull,direction*.74f,.58f),Adjustment(pull,-direction*.74f,.58f),Adjustment(pull,0f,.86f))
                options.firstOrNull {v->hit(near.copy(x=near.x+v.side,y=near.y+v.up),actor,obstacles)==null}
                    ?:run { fallback=true; Adjustment(pull,direction*.74f,.58f) }
            }
            if(wanted.side!=0f)direction=if(wanted.side<0f)-1f else 1f
            clearTime=0f
        }else{
            clearTime+=dt
            if(clearTime>=.34f){wanted=Adjustment(0f,0f,0f);fallback=false}
        }
        val weight=1f-exp(-(if(block)11f else 2.7f)*dt)
        fun follow(a:Float,b:Float)=(a+(b-a)*weight).let{if(kotlin.math.abs(it)<.001f)0f else it}
        val inward=follow(current.inward,wanted.inward)
        val side=follow(current.side,wanted.side);val up=follow(current.up,wanted.up)
        val near=between(eye,actor,inward)
        val foreground=if(fallback)hit(near.copy(x=near.x+side,y=near.y+up),actor,obstacles)?.obstacle else null
        val canFade=foreground!=null&&foreground.first>=0&&foreground.count>0
        val id=if(canFade)foreground!!.first else current.fadeFirst
        val count=if(canFade)foreground!!.count else current.fadeCount
        val nextFade=follow(if(id==current.fadeFirst)current.fade else 0f,if(canFade).78f else 0f)
        current=Adjustment(inward,side,up,if(nextFade>0f)id else -1,if(nextFade>0f)count else 0,nextFade)
        return current
    }
    private data class Hit(val t:Float,val leaf:Boolean,val x:Float,val obstacle:Obstacle)
    private fun hit(a:IslandSightline.Point,b:IslandSightline.Point,boxes:List<Obstacle>):Hit?{
        var result:Hit?=null
        for(o in boxes){
            var lo=0f; var hi=.965f
            fun axis(p:Float,q:Float,min:Float,max:Float):Boolean{
                val v=q-p
                if(kotlin.math.abs(v)<1e-5f)return p in min..max
                val k=(min-p)/v;val l=(max-p)/v
                lo=maxOf(lo,minOf(k,l));hi=minOf(hi,maxOf(k,l))
                return lo<=hi
            }
            if(axis(a.x,b.x,o.x-o.w,o.x+o.w)&&axis(a.d,b.d,o.d-o.deep,o.d+o.deep)&&axis(a.y,b.y,o.bottom,o.top)){
                // To clear all objects, go past the exit of the one nearest the villager.
                val previous=result
                if(previous==null||(!o.leaf&&previous.leaf)||o.leaf==previous.leaf&&hi>previous.t)
                    result=Hit(hi,o.leaf,o.x,o)
            }
        }
        return result
    }
    private fun between(a:IslandSightline.Point,b:IslandSightline.Point,t:Float)=
        IslandSightline.Point(a.x+(b.x-a.x)*t,a.y+(b.y-a.y)*t,a.d+(b.d-a.d)*t)
}
