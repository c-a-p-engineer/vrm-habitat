package io.github.capengineer.vrmhabitat

/** One topology for the island overview and the resident's travel planner. */
internal object IslandRoutes {
    data class Marker(val zone: HouseZone, val x: Float, val y: Float, val jp:String,val en:String)
    val markers = listOf(
        Marker(HouseZone.MOUNTAIN,.40f,.18f,"山","Mountain"),
        Marker(HouseZone.CAVE,.72f,.29f,"洞窟","Cave"),
        Marker(HouseZone.FOREST,.24f,.43f,"森","Forest"),
        Marker(HouseZone.RIVER,.66f,.56f,"川","River"),
        Marker(HouseZone.GARDEN,.34f,.73f,"庭・小屋","Garden & home"),
        Marker(HouseZone.SEA,.69f,.83f,"浜","Beach"),
    )
    private val edges=listOf(
        HouseZone.GARDEN to HouseZone.FOREST,
        HouseZone.GARDEN to HouseZone.RIVER,
        HouseZone.GARDEN to HouseZone.SEA,
        HouseZone.FOREST to HouseZone.MOUNTAIN,
        HouseZone.FOREST to HouseZone.RIVER,
        HouseZone.MOUNTAIN to HouseZone.CAVE,
        HouseZone.CAVE to HouseZone.RIVER,
        HouseZone.RIVER to HouseZone.SEA)
    fun neighbors(zone: HouseZone) = edges.mapNotNull { (a,b)-> when(zone){a->b;b->a;else->null} }
    fun between(from:HouseZone,to:HouseZone):List<HouseZone> {
        if(!markers.any{it.zone==from}||!markers.any{it.zone==to})return emptyList()
        val queue=ArrayDeque<List<HouseZone>>();queue.add(listOf(from))
        val visited=mutableSetOf(from)
        while(queue.isNotEmpty()){
            val trail=queue.removeFirst()
            if(trail.last()==to)return trail
            neighbors(trail.last()).filter(visited::add).forEach{queue.add(trail+it)}
        }
        return emptyList()
    }
    /** Three consecutive regions, preserving real connecting edges. */
    fun patrol(origin:HouseZone,lap:Int):List<HouseZone> {
        val start=origin.takeIf { neighbors(it).isNotEmpty() }?:HouseZone.GARDEN
        val a=neighbors(start)
        val second=a[Math.floorMod(lap,a.size)]
        val b=neighbors(second).filter{it!=start}
        val third=b[Math.floorMod(lap,b.size)]
        return listOf(start,second,third)
    }
}
