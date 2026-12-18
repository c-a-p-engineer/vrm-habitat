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
    fun surface(includeBridge:Boolean,cabinZone:HouseZone?,cabinX:Float?, collectTrees:MutableList<IslandTreeCamera.Obstacle>?=null):Geometry {
        val world=Build()
        world.crescentSurface()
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
            val at=IslandSurface.origin(zone)
            val vertexBase=world.xyz.size/3
            val local=Build(omitLand=true,cabinX=cabinX?.takeIf{zone==cabinZone},treeSink=collectTrees?.let { list -> { box -> list.add(box.shift(at,vertexBase)); Unit } })
            when(zone){
                HouseZone.SEA->local.hills(HouseZone.SEA)
                HouseZone.GARDEN->local.garden()
                HouseZone.FOREST->local.forest()
                HouseZone.RIVER->local.river()
                HouseZone.MOUNTAIN->local.mountain()
                else->Unit
            }
            append(local.done(),at)
        }
        world.riverConnections()
        if(includeBridge)append(CppLife.bridge(),IslandSurface.origin(HouseZone.RIVER))
        return world.done()
    }
    /** Lightweight visual layer. Upload only when the tide/rain flags change. */
    fun scenicSurface(lowTide:Boolean,afterRain:Boolean,meadowOnly:Boolean=false):Geometry {
        val b=Build()
        fun put(parts:List<IslandScenicTerrain.Patch>,zone:HouseZone){
            val base=IslandSurface.origin(zone)
            for(p in parts)b.block(p.p.x+base.x,p.y,p.p.d+base.d,
                p.width,p.height,p.depth,p.color,.018f)
        }
        if(meadowOnly){ put(IslandScenicTerrain.meadowTufts,HouseZone.RIVER);return b.done() }
        if(lowTide)put(IslandScenicTerrain.tidalRocks,HouseZone.SEA)
        if(afterRain)put(IslandScenicTerrain.rainTrailGlints,HouseZone.MOUNTAIN)
        return b.done()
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
    private class Build(val omitLand:Boolean=false,val cabinX:Float?=null,val collectOnly:Boolean=false,val treeSink:((IslandTreeCamera.Obstacle)->Unit)?=null) {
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
        fun crescentSurface(){
            // Clip edge cells into triangles based on one signed coast model. Vertices outside
            // the shore taper beneath the ocean, keeping the shore continuous and the horizon empty.
            top(-160f,160f,-160f,160f,-.017f,-92f,170f,0x4c91b1)
            val cell=1.10f
            fun shoreHeight(x:Float,d:Float):Float {
                val v=CrescentCoast.signed(x,d)
                return if(v<0f)(v*2.6f).coerceAtLeast(-.62f) else 0f
            }
            fun p(x:Float,d:Float)=V(x,shoreHeight(x,d),-d)
            for(ix in 0..79)for(id in 0..69){
                val x=CrescentCoast.minX+ix*cell;val d=CrescentCoast.minD+id*cell
                val q=x+cell*.5f;val r=d+cell*.5f
                if(CrescentCoast.signed(q,r)>-.105f){
                    quad(p(x,d),p(x+cell,d),p(x+cell,d+cell),p(x,d+cell),CrescentCoast.groundTint(q,r))
                }
                if(CrescentCoast.waterTint(q,r)!=0x4c91b1){
                    top(x,x+cell,x,x+cell,-.003f,d,d+cell,CrescentCoast.waterTint(q,r))
                }
                if(ix%3==0&&id%2==0&&CrescentCoast.signed(q,r) in -.095f..-.048f){
                    block(q,.009f,r,.49f,.004f,.058f,0xb0d1cb,.012f)
                }
            }
            for((i,a) in CrescentCoast.reefCenters.withIndex()){
                solid(a.x,-.15f,a.d,1.1f+(i%3)*.33f,.60f+(i%3)*.36f,.96f,0x85959b,.13f)
                block(a.x-.23f,.014f,a.d+.47f,1.28f,.007f,.097f,0xc1ddd6,.018f)
                block(a.x+.44f,-.03f,a.d-.49f,.54f,.37f,.59f,0x9aabac,.088f)
            }
            // Separate coastal cave facade, intentionally not a through-land corridor.
            val s=CrescentCoast.seaCaveMouth
            block(s.x-.74f,-.06f,s.d,.55f,1.23f,.66f,0x879498,.071f)
            block(s.x+.74f,-.06f,s.d,.56f,1.18f,.68f,0x819398,.079f)
            block(s.x,.92f,s.d,1.58f,.45f,.63f,0x829295,.094f)
            block(s.x,.03f,s.d-.29f,1.01f,.94f,.07f,0x243d46,.039f)
            block(s.x,.007f,s.d+.38f,1.16f,.07f,.94f,0xa4a69e,.052f)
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
            val first=xyz.size/3
            solid(x,0f,d,.24f*s,1.25f*s,.28f*s,0xa7795d,.033f*s)
            block(x-.06f*s,.72f*s,d,.81f*s,.46f*s,.74f*s,shade(c,.9f),.069f*s)
            block(x+.17f*s,if(conifer)1.10f*s else .98f*s,d-.055f*s,.92f*s,.44f*s,.86f*s,c,.083f*s)
            block(x-.10f*s,1.36f*s,d+.12f*s,.62f*s,.39f*s,.57f*s,shade(c,1.07f),.076f*s)
            if(conifer)block(x-.094f*s,1.72f*s,d+.12f*s,.37f*s,.31f*s,.34f*s,shade(c,1.12f),.045f*s)
            treeSink?.let { add ->
                val count=xyz.size/3-first; if(count==0)return@let
                add(IslandTreeCamera.Obstacle(x,d,.12f*s,.14f*s,0f,1.25f*s,false,first,count))
                add(IslandTreeCamera.Obstacle(x-.06f*s,d,.405f*s,.37f*s,.72f*s,1.18f*s,true,first,count))
                val y=(if(conifer)1.10f else .98f)*s
                add(IslandTreeCamera.Obstacle(x+.17f*s,d-.055f*s,.46f*s,.43f*s,y,y+.44f*s,true,first,count))
                add(IslandTreeCamera.Obstacle(x-.10f*s,d+.12f*s,.31f*s,.285f*s,1.36f*s,1.75f*s,true,first,count))
            }
        }
        fun plant(x:Float,d:Float,tone:Int=0xeebf82,h:Float=.32f){
            block(x,0f,d,.042f,h,.05f,0x6aa273,.009f)
            block(x-.06f,h*.36f,d,.135f,.075f,.13f,0x89b77c,.021f)
            block(x,h*.82f,d,.132f,.11f,.125f,tone,.027f)
            block(x,h*.82f+.11f,d,.062f,.018f,.06f,0xffe4aa,.014f)
        }
        fun flowerClump(x:Float,d:Float,hue:Int,variant:Int){
            for(i in -1..1){
                val dx=x+i*.093f
                val depth=d+if(i==0).046f else -.049f
                plant(dx,depth,if(i==0)hue else shade(hue,if(i<0).91f else 1.05f),
                    .105f+((i+variant+5)%3)*.035f)
            }
        }
        fun shrub(x:Float,d:Float,zone:HouseZone){
            val y=IslandTerrain.height(zone,x,d)
            solid(x,y-.012f,d,.45f,.28f,.36f,0x5f9974,.053f)
            block(x-.099f,y+.155f,d+.028f,.287f,.20f,.26f,0x83ac79,.055f)
            block(x+.122f,y+.099f,d-.045f,.258f,.151f,.285f,0x71a575,.047f)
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
            // Plant beds remain outside the main walk, pond and construction footprints.
            for(i in 0..4)flowerClump(1.42f+(i%2)*.22f,5.22f+i*.26f,
                listOf(0xedae9e,0xf0db85,0xe3acbd)[i%3],i)
            for(i in 0..4)flowerClump(-1.51f-(i%2)*.18f,6.81f+i*.23f,
                listOf(0xeecf8d,0xf0b29b,0xd9b7d5)[i%3],i+1)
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
            for((x,d) in listOf(-1.98f to 6.27f,2.18f to 7.57f,-2.13f to 10.33f,2.53f to 11.00f))
                shrub(x,d,HouseZone.FOREST)
            for((i,stem) in IslandBamboo.stems.withIndex()){
                val w=stem.radius*2f
                solid(stem.x,0f,stem.d,w,stem.h,w,stem.hue,stem.radius*.48f)
                if(collectOnly)continue
                for(j in 1..5){
                    val y=stem.h*j/6f
                    block(stem.x,y,stem.d,w*1.26f,.028f,w*1.26f,if(j%2==0)0xc3cb75 else 0x527e46,.018f)
                    if(j<3)continue
                    val dir=if((j+i)%2==0)1f else -1f
                    val a=V(stem.x,y+.018f,-stem.d)
                    val b=V(stem.x+dir*.19f,y+.104f,-stem.d+.055f)
                    val tip=V(stem.x+dir*(.39f+(i%3)*.06f),y+.125f,-stem.d+.17f)
                    val c=V(stem.x+dir*.22f,y+.071f,-stem.d+.206f)
                    quad(a,c,tip,b,0x789d4c)
                    quad(a,b,tip,c,0x526f3f)
                }
            }
            patches(intArrayOf(0x719b7f,0x8db389,0x92ac80))
        }
        fun riverConnections(){
            for((i,reach) in IslandRiver.extensions.withIndex()){
                val a=reach.start;val b=reach.end
                val slope=b.elevation-a.elevation
                if(slope>.13f){
                    // Exposed spring rock supports the falling water ribbon instead of a background-only mountain.
                    val trim=.36f
                    val low=.006f
                    quad(V(a.bank.left-trim,low,-a.d),V(a.bank.left,a.elevation-.012f,-a.d),
                        V(b.bank.left,b.elevation-.012f,-b.d),V(b.bank.left-trim,low,-b.d),0x97a6a0)
                    quad(V(a.bank.right,a.elevation-.012f,-a.d),V(a.bank.right+trim,low,-a.d),
                        V(b.bank.right+trim,low,-b.d),V(b.bank.right,b.elevation-.012f,-b.d),0xa5b3aa)
                }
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
            if(!omitLand)hills(HouseZone.SEA)
            val shore=IslandNavigation.SHORE_D
            val west=IslandTerrain.BEACH_WEST
            val back=IslandTerrain.COVE_BACK
            val edge=IslandTerrain.OCEAN_EDGE
            // A continuous sea occupies the fore-shore and east horizon. No distant silhouettes on it.
            if(omitLand){
                top(-145f,165f,-145f,165f,.013f,-110f,0f,0x599fba)
                top(edge,165f,edge,165f,.013f,0f,shore,0x579fb8)
                top(edge,165f,edge,165f,.013f,back,IslandTerrain.OCEAN_NORTH,0x579fb8)
            }
            if(omitLand)return
            val outer=10f
            for(i in 0 until 5){
                val near=shore+(back-shore)*i/5f
                val far=shore+(back-shore)*(i+1)/5f
                val tone=intArrayOf(0x8bcbc0,0x70bbb9,0x65aeb5,0x5ca5b5,0x579fb8)[i]
                top(west,outer,west,outer,.018f,near,far,tone)
            }
            // Pale dry sand and darker sand under the foam; the paths and dock keep established positions.
            top(-6.25f,14.5f,-6.25f,17.99f,.006f,3.25f,10.65f,0xdfc390)
            top(-6.25f,17.99f,-6.25f,17.99f,.007f,10.65f,11.72f,0xd6b486)
            top(-6.25f,17.99f,-6.25f,17.99f,.008f,11.72f,shore,0xc8a788)
            for(i in 0..22){
                val x=-5.81f+i*.88f
                val d=shore+.09f+sin(i*.91f)*.10f
                block(x,.020f,d,.68f+(i%3)*.13f,.007f,.065f,if(i%4==0)0xf7eed1 else 0xc7e3d9,.012f)
            }
            for(i in 0..18){
                val x=-5.69f+i*1.06f
                val d=13.23f+sin(i*.64f)*.16f+(i%3)*.12f
                block(x,.019f,d,.41f+(i%4)*.16f,.006f,.05f,0xaad8d1,.014f)
            }
            for(i in 0..4){
                val x=5.15f+i*2.35f
                val d=15.36f+(i%2)*.44f
                block(x,.020f,d,1.14f,.005f,.042f,0x95cbcf,.012f)
            }
            for(s in listOf(-1f,1f))for(i in 0..3)
                solid(s*(1.97f+i*.37f),.003f,7.8f+i*.82f,.20f,.078f,.21f,if(i%2==0)0xd7ad91 else 0xe8cead,.049f)
        }
        fun mountain(){
            land(0xadb6a0)
            hills(HouseZone.MOUNTAIN)
            for(s in listOf(-1f,1f))for(i in 0..5){
                val x=s*(if(s<0f)5.25f+(i%3)*.42f else 1.92f+(i%3)*.37f);val d=6.4f+i*1.02f
                val y=IslandTerrain.height(HouseZone.MOUNTAIN,x,d)
                solid(x,y-.19f,d,.72f,.53f+(i%2)*.22f,.81f,0x96a497,.11f)
                if(i%2==0)block(x-.04f,y+.33f,d,.63f,.097f,.72f,0xcfddd2,.10f)
                if(s>0f&&i%3==0)tree(x+s*.57f,d+.47f,.79f,0x6f9784,true)
            }
            // Trail pavers are painted into the slope; the coloured faces and actor lift use one height function.
            val path=IslandTerrain.summitPath
            path.zipWithNext().forEach{(a,b)->
                val n=ceil(IslandNavigation.distance(a,b)/.24f).toInt()
                val run=IslandNavigation.distance(a,b)
                val ox=(b.d-a.d)/run*.22f;val od=(a.x-b.x)/run*.22f
                fun tread(t:Float,side:Float):V{
                    val x=a.x+(b.x-a.x)*t+ox*side
                    val d=a.d+(b.d-a.d)*t+od*side
                    return V(x,IslandTerrain.height(HouseZone.MOUNTAIN,x,d)+.012f,-d)
                }
                for(i in 0 until n){
                    val from=i.toFloat()/n;val to=(i+1).toFloat()/n
                    quad(tread(from,1f),tread(to,1f),tread(to,-1f),tread(from,-1f),
                        if(i%3==0)0xb6b299 else 0xa7aa93)
                }
            }
            val summit=IslandTerrain.summit
            val cairnX=summit.x-.48f
            val y=IslandTerrain.height(HouseZone.MOUNTAIN,cairnX,summit.d)
            foot(cairnX,summit.d,.32f,.31f)
            block(cairnX,y-.12f,summit.d,.33f,.25f,.30f,0x748684,.045f)
            block(cairnX+.012f,y+.13f,summit.d,.24f,.16f,.23f,0x93a29a,.032f)
            block(cairnX-.017f,y+.29f,summit.d+.012f,.14f,.14f,.15f,0xc5d0c6,.026f)
            mouth(0f,11.82f,1.04f)
        }
        fun hills(zone:HouseZone){
            for(hill in IslandTerrain.hills(zone)){
                val edges=listOf(V(hill.x+hill.radiusX,0f,-hill.d),V(hill.x,0f,-hill.d-hill.radiusD),
                    V(hill.x-hill.radiusX,0f,-hill.d),V(hill.x,0f,-hill.d+hill.radiusD))
                val center=V(hill.x,hill.height,-hill.d)
                fun radial(v:V,r:Float)=V(center.x+(v.x-center.x)*r,center.y*(1-r),center.z+(v.z-center.z)*r)
                for(i in edges.indices){
                    val a=edges[i];val b=edges[(i+1)%4]
                    if(hill.height<1f){tri(center,a,b,shade(hill.color,.94f+i*.025f));continue}
                    tri(center,radial(a,.19f),radial(b,.19f),shade(0xcad2ca,.94f+i*.025f))
                    val layer=listOf(.19f,.42f,.71f,1f)
                    for(j in 0 until layer.lastIndex){
                        val inner=layer[j];val outer=layer[j+1]
                        val color=intArrayOf(0xa4b2aa,0x8d9f97,0x97aa87)[j]
                        quad(radial(a,inner),radial(a,outer),radial(b,outer),radial(b,inner),shade(color,.94f+i*.025f))
                    }
                }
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

