package io.github.capengineer.vrmhabitat

import kotlin.math.*

/** Original snap-block island. All zone coordinates match the resident's room-local X/depth. */
internal object BlockIslandMeshes {
    fun mesh(zone:HouseZone,includeBridge:Boolean=true):Geometry? {
        if(zone !in setOf(HouseZone.SEA,HouseZone.GARDEN,HouseZone.FOREST,HouseZone.RIVER,HouseZone.MOUNTAIN,HouseZone.CAVE))return null
        val b=Build()
        when(zone){
            HouseZone.GARDEN->b.garden()
            HouseZone.FOREST->b.forest()
            HouseZone.RIVER->b.river()
            HouseZone.SEA->b.sea()
            HouseZone.MOUNTAIN->b.mountain()
            HouseZone.CAVE->b.cave()
            else->Unit
        }
        val body=b.done()
        if(zone!=HouseZone.RIVER||!includeBridge)return body
        // Use the exact original deck vertices and support footprint.
        val bridge=CppLife.bridge()
        val colors=bridge.colors.map { c ->
            (when(c and 0xffffff){
                0xe2b687->0xe3b485;0xc99563->0xc68d62;0xd7aa79->0xd3a072
                0xe9c095->0xe7c099;0xcf9e6f->0xd09b71;0x905b45->0x9d5d49
                0xa66c4a->0xac7555;else->c and 0xffffff
            }) or -0x1000000
        }.toIntArray()
        return Geometry(body.xyz+bridge.xyz,body.colors+colors,
            normals=requireNotNull(body.normals)+requireNotNull(bridge.normals),
            emissive=requireNotNull(body.emissive)+IntArray(bridge.triangleCount))
    }
    /** One mesh for all open-air views; no per-region ground overlap/cut. */
    fun surface(includeBridge:Boolean,cabinZone:HouseZone?,cabinX:Float?):Geometry {
        val world=Build()
        world.block(-3f,-.28f,25f,87f,.28f,80f,0x9dbd83,.14f)
        fun append(g:Geometry, anchor:RoomPoint){
            val normals=requireNotNull(g.normals)
            for(i in g.xyz.indices step 3){
                world.xyz.add(g.xyz[i]+anchor.x);world.xyz.add(g.xyz[i+1]);world.xyz.add(g.xyz[i+2]-anchor.d)
                world.normals.add(normals[i]);world.normals.add(normals[i+1]);world.normals.add(normals[i+2])
            }
            world.colors.addAll(g.colors.toList())
            world.emit.addAll((g.emissive?:IntArray(g.triangleCount)).toList())
        }
        for(zone in FieldTravel.regions){
            val local=Build(omitLand=true,cabinX=cabinX?.takeIf{zone==cabinZone})
            when(zone){
                HouseZone.SEA->local.sea()
                HouseZone.GARDEN->local.garden()
                HouseZone.FOREST->local.forest()
                HouseZone.RIVER->local.river()
                HouseZone.MOUNTAIN->local.mountain()
                else->Unit
            }
            append(local.done(),IslandSurface.origin(zone))
        }
        world.riverConnections()
        if(includeBridge)append(CppLife.bridge(),IslandSurface.origin(HouseZone.RIVER))
        return world.done()
    }
    fun walkingObstacles(cabinZone:HouseZone?,cabinX:Float?):List<IslandNavigation.Footprint> =
        FieldTravel.regions.flatMap { zone ->
            val local=Build(omitLand=true,cabinX=cabinX?.takeIf{zone==cabinZone},collectOnly=true)
            when(zone){
                HouseZone.SEA->local.sea()
                HouseZone.GARDEN->local.garden()
                HouseZone.FOREST->local.forest()
                HouseZone.RIVER->local.river()
                HouseZone.MOUNTAIN->local.mountain()
                else->Unit
            }
            val at=IslandSurface.origin(zone)
            local.obstacles.map{it.shift(at)}
        }
    private data class V(val x:Float,val y:Float,val z:Float) {
        operator fun minus(b:V)=V(x-b.x,y-b.y,z-b.z)
        fun cross(b:V)=V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x)
        fun normal():V {val l=sqrt(x*x+y*y+z*z).coerceAtLeast(.0000001f);return V(x/l,y/l,z/l)}
    }
    private class Build(val omitLand:Boolean=false,val cabinX:Float?=null,val collectOnly:Boolean=false) {
        val obstacles=ArrayList<IslandNavigation.Footprint>()
        fun foot(x:Float,d:Float,w:Float,deep:Float){if(collectOnly)obstacles.add(IslandNavigation.Footprint(x,d,w*.5f,deep*.5f))}
        fun solid(x:Float,y:Float,d:Float,w:Float,h:Float,deep:Float,col:Int,edge:Float){
            foot(x,d,w,deep);block(x,y,d,w,h,deep,col,edge)
        }
        val xyz=ArrayList<Float>();val colors=ArrayList<Int>();val normals=ArrayList<Float>();val emit=ArrayList<Int>()
        fun tri(a:V,b:V,c:V,color:Int,light:Int=0) {
            if(collectOnly)return
            val n=(b-a).cross(c-a).normal()
            for(p in arrayOf(a,b,c)){xyz.add(p.x);xyz.add(p.y);xyz.add(p.z);normals.add(n.x);normals.add(n.y);normals.add(n.z)}
            colors.add(color or -0x1000000);emit.add(light)
        }
        fun quad(a:V,b:V,c:V,d:V,col:Int,light:Int=0){tri(a,b,c,col,light);tri(a,c,d,col,light)}
        fun shade(col:Int,k:Float):Int{
            fun ch(bit:Int)=(((col shr bit) and 255)*k).roundToInt().coerceIn(0,255)
            return (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
        }
        // A shallow 4-corner chamfer gives a readable solid without toy-stud branding.
        fun block(x:Float,y:Float,d:Float,w:Float,h:Float,depth:Float,col:Int,edge:Float=.035f,light:Int=0){
            if(collectOnly)return
            val r=edge.coerceIn(0f,min(w,depth)*.29f);val u=w/2f;val v=depth/2f
            val rim=if(r>.0001f) arrayOf(-u+r to v,u-r to v,u to v-r,u to -v+r,u-r to -v,-u+r to -v,-u to -v+r,-u to v-r)
                else arrayOf(-u to v,u to v,u to -v,-u to -v)
            fun p(i:Int,z:Float):V = V(x+rim[i].first,z,-d-rim[i].second)
            val topCol=shade(col,1.06f)
            for(i in rim.indices){
                val j=(i+1)%rim.size
                val a=p(i,y);val b=p(j,y);val c=p(j,y+h);val e=p(i,y+h)
                quad(a,e,c,b,shade(col,if(i%2==0).96f else .90f),light)
                if(i in 1 until rim.lastIndex){tri(p(0,y+h),p(i+1,y+h),p(i,y+h),topCol,light);tri(p(0,y),p(i,y),p(i+1,y),col,light)}
            }
        }
        fun top(a:Float,b:Float,c:Float,e:Float,y:Float,da:Float,db:Float,col:Int){
            quad(V(a,y,-da),V(b,y,-da),V(e,y,-db),V(c,y,-db),col)
        }
        fun land(col:Int){if(!omitLand)block(0f,-.27f,15.8f,20f,.27f,30.2f,col,.08f)}
        fun patches(colors:IntArray,offset:Float=0f){
            for(i in 0..15){
                val s=if(i%2==0)-1 else 1
                val x=s*(2.45f+(i%4)*.60f)+offset
                val d=4.6f+i*.71f
                block(x,.001f,d,.55f+(i%3)*.19f,.004f,.38f+(i%2)*.22f,colors[i%colors.size],.06f)
            }
        }
        fun tree(x:Float,d:Float,s:Float,c:Int,conifer:Boolean=false){
            if(cabinX!=null&&kotlin.math.abs(x-cabinX)<(if(d<9.00f).64f else 2.08f)+.65f*s&&d in (8.30f-.55f*s)..(11.80f+.55f*s))return
            solid(x,0f,d,.24f*s,1.25f*s,.28f*s,0xa7795d,.033f*s)
            block(x-.06f*s,.72f*s,d,.81f*s,.46f*s,.74f*s,shade(c,.9f),.069f*s)
            block(x+.17f*s,if(conifer)1.10f*s else .98f*s,d-.055f*s,.92f*s,.44f*s,.86f*s,c,.083f*s)
            block(x-.10f*s,1.36f*s,d+.12f*s,.62f*s,.39f*s,.57f*s,shade(c,1.07f),.076f*s)
            if(conifer)block(x-.094f*s,1.72f*s,d+.12f*s,.37f*s,.31f*s,.34f*s,shade(c,1.12f),.045f*s)
        }
        fun plant(x:Float,d:Float,tone:Int=0xeebf82,h:Float=.32f){
            block(x,0f,d,.042f,h,.05f,0x6aa273,.009f)
            block(x-.06f,h*.36f,d,.135f,.075f,.13f,0x89b77c,.021f)
            block(x,h*.82f,d,.132f,.11f,.125f,tone,.027f)
            block(x,h*.82f+.11f,d,.062f,.018f,.06f,0xffe4aa,.014f)
        }
        fun garden(){
            land(0x9dbd83)
            if(omitLand&&!collectOnly){
                val x=IslandNavigation.POND_X
                val d=IslandNavigation.POND_D
                val rx=IslandNavigation.POND_RX
                val rd=IslandNavigation.POND_RD
                fun rim(i:Int,k:Float,y:Float):V {
                    val a=i*PI.toFloat()/8f
                    return V(x+cos(a)*rx*k,y,-(d+sin(a)*rd*k))
                }
                val center=V(x,.013f,-d)
                for(i in 0 until 16){
                    tri(center,rim(i,1f,.013f),rim(i+1,1f,.013f),if(i%4==0)0x71b9b7 else 0x68afaf)
                    quad(rim(i,1f,.011f),rim(i,1.14f,.009f),rim(i+1,1.14f,.009f),rim(i+1,1f,.011f),0x96a77c)
                }
            }
            for(i in 0..9)for(s in listOf(-1f,1f))plant(s*(2.34f+(i%3)*.22f),4.35f+i*.74f,
                if(i%2==0)0xe7ad9f else 0xf0ce84,.17f+(i%4)*.039f)
            // Yard fixtures are scenery only; actual house/fence/animal construction is injected by renderer.
            if(!omitLand) for(i in 0..11)block(-2.52f+i*.46f,0f,12.1f,.17f,.60f+(i%4)*.035f,.15f,0xd8b69a,.024f)
            if(!omitLand) for(y in listOf(.20f,.42f))block(0f,y,12.1f,5.50f,.080f,.095f,0xe1c5a2,.016f)
            tree(-3.0f,10.4f,1.24f,0x81a98a);tree(3.22f,10.85f,1.20f,0x91ad77);tree(-2.02f,14.03f,1.02f,0x9bb480)
            patches(intArrayOf(0xb1c28b,0x87b18a,0x9bc190))
        }
        fun forest(){
            land(0x83ac83)
            hills(HouseZone.FOREST)
            for(s in listOf(-1f,1f))for(i in 0..10){
                val d=4.83f+i*1.06f;val x=s*(2.23f+(i%4)*.59f)
                tree(x,d,.81f+(i%6)*.12f,if(i%3==0)0x598e7b else 0x70a184,i%3!=0)
                if(i%3!=0)solid(s*(1.92f+(i%3)*.23f),-.025f,d+.41f,.38f,.15f,.33f,0x9aa293,.05f)
            }
            patches(intArrayOf(0x719b7f,0x8db389,0x92ac80))
        }
        fun riverConnections(){
            for((i,reach) in IslandRiver.extensions.withIndex()){
                val a=reach.start;val b=reach.end
                val slope=b.elevation-a.elevation
                quad(V(a.bank.left,a.elevation,-a.d),V(a.bank.right,a.elevation,-a.d),
                    V(b.bank.right,b.elevation,-b.d),V(b.bank.left,b.elevation,-b.d),
                    if(slope>.13f)0x9ad8de else if(i%3==0)0x69b8b9 else 0x61aeb4)
                val fa=(a.bank.right-a.bank.left)*.21f
                val fb=(b.bank.right-b.bank.left)*.21f
                quad(V(a.bank.left+fa,a.elevation+.004f,-a.d),V(a.bank.left+fa*1.38f,a.elevation+.004f,-a.d),
                    V(b.bank.left+fb*1.38f,b.elevation+.004f,-b.d),V(b.bank.left+fb,b.elevation+.004f,-b.d),0xa2d9dc)
                if(slope>.13f){
                    val t=.46f
                    val d=a.d+(b.d-a.d)*t
                    val y=a.elevation+slope*t
                    val bank=reach.bank(d)?:continue
                    block((bank.left+bank.right)*.5f,y+.009f,d,(bank.right-bank.left)*.77f,.015f,.045f,0xc4e9e7,.009f)
                }
            }
        }
        fun river(){
            land(0xa8bf89)
            for(i in 0..28){
                val d=2f+i*.88f;val a=IslandNavigation.riverBank(i);val c=IslandNavigation.riverBank(i+1)
                val width=IslandNavigation.riverWidth(i)
                val b=a+width;val e=c+width
                top(a,b,c,e,.012f,d,d+.88f,if(i%3==0)0x69b8b9 else 0x61aeb4)
                top(a+.09f,a+.22f,c+.09f,c+.22f,.014f,d,d+.88f,0x85c6c7)
                if(i%2==0)block(a+width*.60f,.013f,d+.27f,.19f,.004f,.031f,0xb5e3d4,.004f)
                if(i%3==0&&d !in 6.7f..9.25f)solid(a-.145f,-.027f,d,.24f,.102f,.24f,0xa9a294,.041f)
            }
            if(omitLand)for(i in 0..6)block(.53f+i*.245f,.006f,6.0f+(i%2)*.035f,.248f,.030f,.34f,0x9ea99a,.041f)
            for(i in 0..7){
                val d=5.63f+i*1.08f
                tree(-2.15f-(i%3)*.37f,d,.83f+(i%4)*.11f,0x81aa82)
                if(i%2==0)tree(2.72f+(i%3)*.37f,d+.52f,.83f+(i%4)*.11f,0x79a383)
            }
            for(i in 0..5){
                solid(-2.9f+(i%3)*2.4f,0f,17.5f+i*.7f,2.0f,1.22f+(i%4)*.44f,1.95f,0x8cab98,.12f)
            }
            for (part in IslandFarBank.blocks) {
                if(part.solid)foot(part.x,part.d,part.w,part.depth)
                block(part.x,part.y,part.d,part.w,part.h,part.depth,part.color,part.edge,part.glow)
            }
        }
        fun sea(){
            land(0xdbba8b)
            if(omitLand)block(0f,.004f,-4.06f,41f,.015f,8f,0x65a8b9,.05f)
            else block(0f,.004f,21.63f,20f,.015f,18.37f,0x65a8b9,.05f)
            if(omitLand)block(0f,.004f,15.14f,12f,.015f,5.4f,0x65a8b9,.05f)
            block(0f,.020f,14.22f,if(omitLand)12f else 20f,.009f,3.24f,0x85c6bf,.045f)
            for(i in 0..22){
                val x=-8.4f+i*.78f;val d=12.75f+sin(i*.91f)*.24f
                block(x,.029f,d,.58f+(i%3)*.13f,.009f,.077f,if(i%4==0)0xf7eed1 else 0xc1e0d4,.014f)
            }
            for(i in 0..4)solid(-3.16f+i*.26f,.027f,22f+i*.57f,2.3f-i*.24f,.48f-i*.07f,1.85f,0x91aa91,.09f)
            for(i in 0..4)solid(2.09f+i*.18f,.026f,24.6f+i*.26f,1.25f-i*.12f,.31f-i*.045f,1.35f,0x86a69a,.08f)
            for(s in listOf(-1f,1f))for(i in 0..3)
                solid(s*(1.97f+i*.37f),-.023f,7.8f+i*.82f,.20f,.10f,.21f,if(i%2==0)0xd7ad91 else 0xe8cead,.049f)
        }
        fun mountain(){
            land(0xadb6a0)
            hills(HouseZone.MOUNTAIN)
            if(omitLand){
                for(shelf in IslandTerrain.massif)block(shelf.x,shelf.floor,shelf.d,shelf.w,shelf.height,shelf.depth,shelf.color,.36f)
            }else{
                for(i in 0..6){
                    val x=-8.4f+i*2.76f;val d=19.0f+(i%2)*1.6f
                    for(j in 0..4){
                        val w=3.8f-j*.64f;val h=.68f+(i%3)*.11f
                        val col=if(j>=3)0xdfe7e6 else if(j%2==0)0x899d9c else 0x9baaa4
                        solid(x+(j-2)*.16f,j*h,d+j*.24f,w,h,2.9f-j*.35f,col,.10f)
                    }
                }
            }
            for(s in listOf(-1f,1f))for(i in 0..5){
                val x=s*(1.92f+(i%3)*.37f);val d=6.4f+i*1.02f
                solid(x,-.06f,d,.72f,.40f+(i%2)*.22f,.81f,0x96a497,.11f)
                if(i%2==0)block(x-.04f,.34f,d,.63f,.097f,.72f,0xcfddd2,.10f)
                if(i%3==0)tree(x+s*.57f,d+.47f,.79f,0x6f9784,true)
            }
            // Visible mouth past the established approach waypoint. Props and rewards are not pre-placed.
            mouth(0f,11.82f,1.04f)
        }
        fun hills(zone:HouseZone){
            for(hill in IslandTerrain.hills(zone)){
                val edges=listOf(V(hill.x+hill.radiusX,0f,-hill.d),V(hill.x,0f,-hill.d-hill.radiusD),
                    V(hill.x-hill.radiusX,0f,-hill.d),V(hill.x,0f,-hill.d+hill.radiusD))
                val center=V(hill.x,hill.height,-hill.d)
                for(i in edges.indices)tri(center,edges[i],edges[(i+1)%4],shade(hill.color,.94f+i*.025f))
            }
        }
        fun mouth(x:Float,d:Float,s:Float){
            block(x,.045f,d+.13f,1.50f*s,1.34f*s,.080f,0x252b38,.015f)
            for(k in listOf(-1f,1f)){
                block(x+k*.96f*s,0f,d,.44f*s,.82f*s,.55f,0x7c858c,.075f)
                block(x+k*.93f*s,.72f*s,d+.03f,.43f*s,.47f*s,.52f,0x919897,.067f)
                block(x+k*.73f*s,1.04f*s,d+.03f,.43f*s,.42f*s,.54f,0x849193,.072f)
            }
            block(x,1.35f*s,d+.03f,1.17f*s,.40f*s,.56f,0xa4acaa,.089f)
        }
        fun cave(){
            land(0x666576)
            for(s in listOf(-1f,1f))for(i in 0..7){
                val x=s*(2.18f+(i%3)*.29f);val d=4.9f+i*1.22f
                block(x,-.02f,d,1.19f,1.33f+(i%3)*.25f,1.39f,0x646675,.095f)
                block(x+s*.17f,1.27f,d+.14f,.96f,1.31f+(i%4)*.12f,1.17f,0x777688,.085f)
                if(i%2==0)block(s*(1.69f+(i%3)*.11f),-.02f,d+.26f,.45f,.28f,.43f,0x8a8797,.064f)
                if(i%3==1){
                    val cx=s*1.87f
                    block(cx,.011f,d,.22f,.52f,.23f,0x7aaeb3,.037f,0x102e34)
                    block(cx+s*.17f,.012f,d+.10f,.18f,.34f,.19f,0xa1cdbe,.04f,0x173332)
                }
            }
            mouth(0f,13.78f,1.02f)
            // Architecture is ahead and off the walking band; characters' utility lights are injected.
            for(s in listOf(-1f,1f))block(s*2.08f,0f,14.20f,1.92f,2.29f,1.02f,0x777685,.09f)
        }
        fun done()=Geometry(xyz.toFloatArray(),colors.toIntArray(),normals=normals.toFloatArray(),emissive=emit.toIntArray())
    }
}

