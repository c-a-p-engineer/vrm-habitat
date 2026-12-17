package io.github.capengineer.vrmhabitat

import kotlin.math.*

/** 花あかりの原. Coordinates stay local to RIVER: this is a walk, not a zone cut.
 * Keep the two stops inside IslandNavigation.Terrain.route's bridge-return bounds. */
internal object IslandFarBank {
    val GATE = RoomPoint(3.94f,11.54f)
    val MEADOW = RoomPoint(4.84f,13.10f)
    val GROVE = RoomPoint(5.83f,14.62f)
    val TREE = RoomPoint(5.34f,15.74f)
    fun target(n:Int) = if(n and 1 == 0) MEADOW else GROVE
    fun contains(p:RoomPoint) = p.x in 3.52f..6.78f && p.d in 11.4f..16.15f

    /** Encounter blooms on approach and shrinks back into the flowers on departure.
     * Existing field meshes and the renderer's weather/lock-screen rules still apply. */
    fun wildlife(actor:RoomPoint,time:Float,night:Boolean):List<FieldLife.Marker> {
        if(!contains(actor))return emptyList()
        val proximity = ((2.20f-min(hypot(actor.x-MEADOW.x,actor.d-MEADOW.d),
            hypot(actor.x-GROVE.x,actor.d-GROVE.d)))/1.35f).coerceIn(0f,1f)
        val fade = minOf(actor.x-3.52f,6.78f-actor.x,actor.d-11.4f,16.15f-actor.d)
            .div(.48f).coerceIn(0f,1f) * proximity
        if(fade<=.01f)return emptyList()
        val t = time.takeIf { it.isFinite() } ?: 0f
        return List(if(night) 4 else 2) { i ->
            val a = (t % 120f) * (2f*PI.toFloat()/120f) * (if(night) 13 else 21) + 1.57f*i
            val x = 5.34f + .68f*sin(a)
            val d = 13.85f + .98f*cos(a)
            val y = .26f + fade*(.58f + .25f*sin(2f*a+i))
            if(night)FieldLife.Marker(FieldLife.Species.FIREFLY,x,d,y,0f,0f,
                fade*(1.24f+.42f*cos(4f*a)))
            else FieldLife.Marker(FieldLife.Species.BUTTERFLY,x,d,y,
                36f*cos(a),14f*sin(2f*a),1.27f*fade,.30f+.70f*abs(sin(8f*a)))
        }
    }

    /** A single immutable recipe serves both passes of BlockIslandMeshes.Build.river:
     * only grounded trunks/rocks block feet. Blossoms form the far backdrop, not a foreground wall. */
    data class Block(val x:Float,val y:Float,val d:Float,val w:Float,val h:Float,val depth:Float,
                     val color:Int,val edge:Float=.035f,val solid:Boolean=false,val glow:Int=0)
    val blocks:List<Block> = buildList {
        // Staggered grass patches and a pale winding path across the gap in the existing trees.
        add(Block(5.18f,.001f,13.82f,3.37f,.002f,4.10f,0xb7c983,.38f))
        add(Block(5.42f,.003f,14.86f,3.24f,.002f,2.11f,0xa5bd76,.30f))
        val trail = listOf(RoomPoint(3.20f,11.31f),GATE,RoomPoint(4.46f,12.19f),MEADOW,
            RoomPoint(5.42f,13.81f),GROVE)
        for((i,p) in trail.withIndex()){
            add(Block(p.x,.006f,p.d,.52f,.005f,.35f,if(i%2==0)0xe5ce9e else 0xedd9a9,.083f))
        }
        // Two low broken banks delineate a glade. Their gap is wider than the resident.
        fun rock(x:Float,d:Float,w:Float,h:Float) {
            add(Block(x,0f,d,w,h,.63f,0x8a9b88,.086f,solid=true))
            add(Block(x,h-.035f,d,w*.95f,.087f,.60f,0x769f72,.088f))
        }
        rock(3.74f,13.55f,.70f,.33f)
        rock(3.88f,14.29f,.89f,.52f)
        rock(4.14f,15.05f,.65f,.26f)
        rock(6.58f,12.67f,.75f,.39f)
        rock(6.89f,13.43f,.63f,.28f)
        rock(6.97f,14.75f,.85f,.47f)
        val x=TREE.x; val d=TREE.d
        add(Block(x,0f,d,.42f,1.54f,.45f,0x94644e,.066f,solid=true))
        add(Block(x-.33f,1.08f,d,.76f,.24f,.32f,0x8c604d))
        add(Block(x-.63f,1.29f,d,.24f,.45f,.28f,0x966b53))
        add(Block(x+.38f,1.39f,d,.72f,.22f,.28f,0x94644e))
        add(Block(x+.68f,1.56f,d,.24f,.42f,.28f,0xa37858))
        add(Block(x-.64f,1.56f,d,1.40f,.64f,1.28f,0xd98088,.17f))
        add(Block(x+.65f,1.76f,d+.09f,1.43f,.66f,1.35f,0xe78d98,.16f))
        add(Block(x-.92f,2.02f,d+.04f,1.08f,.52f,1.12f,0xf6adac,.14f))
        add(Block(x+.75f,2.30f,d+.13f,1.12f,.46f,1.19f,0xfbb5b6,.12f))
        add(Block(x-.03f,1.91f,d-.14f,1.41f,.79f,1.36f,0xf398a6,.15f))
        add(Block(x-.18f,2.61f,d,1.38f,.48f,1.16f,0xffc3bb,.18f))
        // Warm specks tucked against the blossom mass, readable after sunset.
        for((i,offset) in listOf(-1.05f,-.73f,-.32f,.20f,.51f,.90f).withIndex()){
            val y=if(i%2==0) 2.17f else 1.96f
            val z=if(abs(offset)<.65f) d-.81f else d-.60f
            add(Block(x+offset,y,z,.125f,.125f,.12f,0xffdc9d,.023f,glow=0x582a0b))
        }
        for((i,p) in listOf(RoomPoint(3.82f,12.41f),RoomPoint(4.31f,13.04f),
            RoomPoint(5.72f,12.48f),RoomPoint(6.04f,13.33f),RoomPoint(4.61f,14.49f),
            RoomPoint(4.90f,14.93f),RoomPoint(6.41f,15.37f),RoomPoint(5.22f,14.44f)).withIndex()){
            val h=.16f+.038f*(i%3)
            add(Block(p.x,0f,p.d,.058f,h,.06f,0x628d5a,0f))
            add(Block(p.x,h-.01f,p.d,.19f,.103f,.18f,if(i%2==0)0xffafaa else 0xffefca,.03f))
            add(Block(p.x,h+.091f,p.d,.088f,.034f,.08f,0xffcb65,0f))
        }
    }
}
