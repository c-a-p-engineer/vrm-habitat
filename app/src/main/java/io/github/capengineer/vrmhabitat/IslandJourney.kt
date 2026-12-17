package io.github.capengineer.vrmhabitat

/** Travel through the actual connected scene while retaining room-local work coordinates.
 * Cave walls intentionally remain in the separate scene; no straight-line water shortcut.
 */
internal class IslandJourney {
    data class Frame(val center:RoomPoint,val actor:RoomPoint,val moving:Boolean,val blocked:Boolean=false)
    private var last:Frame?=null
    private var destination:HouseZone?=null
    private var collision:IslandNavigation.Terrain?=null
    private var actorStart=RoomPoint(0f,6f)
    private var actorEnd=actorStart
    private var way=emptyList<RoomPoint>()
    private var segments=FloatArray(0)
    private var t=0f
    fun isSettled()=last?.moving!=true
    fun snap(zone:HouseZone,point:RoomPoint):Frame {
        last=Frame(IslandSurface.origin(zone),point,false)
        destination=null;collision=null;way=emptyList();segments=FloatArray(0);t=0f
        return requireNotNull(last)
    }
    fun advance(field:IslandNavigation.Terrain,from:HouseZone,to:HouseZone,local:RoomPoint,dt:Float):Frame {
        if(!IslandSurface.isSurface(from)||!IslandSurface.isSurface(to))return snap(to,local)
        val current=last?:Frame(IslandSurface.origin(from),local,false)
        if(from==to && !current.moving)return snap(from,local)
        if(destination!=to||collision!==field){
            actorStart=if(current.moving)current.actor else local
            val start=add(current.center,actorStart)
            val wish=if(from==to)local else RoomPoint(
                local.x.coerceIn(-.63f,.63f),local.d.coerceIn(5.8f,7f))
            val desired=IslandNavigation.world(to,wish)
            val path=field.route(start,desired)
            destination=to;collision=field;t=0f
            way=path.takeIf{it.size>=2&&IslandNavigation.distance(start,it.first())<.075f}?:emptyList()
            actorEnd=way.lastOrNull()?.let{IslandNavigation.local(to,it)}?:actorStart
            segments=FloatArray(way.size)
            for(i in 1 until way.size)segments[i]=segments[i-1]+IslandNavigation.distance(way[i-1],way[i])
        }
        if(way.isEmpty()){return Frame(current.center,actorStart,true,true).also{last=it}}
        val length=segments.last()
        if(length<.001f)return snap(to,actorEnd)
        t=(t+(dt.takeIf{it.isFinite()}?.coerceIn(0f,.12f)?:0f)/(length/3.4f).coerceAtLeast(1.4f)).coerceAtMost(1f)
        val q=t*t*(3f-2f*t)
        val dist=q*length
        val ix=(1 until segments.size).firstOrNull{segments[it]>=dist}?:segments.lastIndex
        val u=((dist-segments[ix-1])/(segments[ix]-segments[ix-1]).coerceAtLeast(.001f)).coerceIn(0f,1f)
        val pos=IslandNavigation.mix(way[ix-1],way[ix],u)
        val actor=IslandNavigation.mix(actorStart,actorEnd,q)
        val center=RoomPoint(pos.x-actor.x,pos.d-actor.d)
        return if(t>=1f)snap(to,actorEnd)else Frame(center,actor,true).also{last=it}
    }
    private fun add(a:RoomPoint,b:RoomPoint)=RoomPoint(a.x+b.x,a.d+b.d)
}
