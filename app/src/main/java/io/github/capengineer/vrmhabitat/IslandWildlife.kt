package io.github.capengineer.vrmhabitat

import kotlin.math.*

internal object IslandWildlife {
    data class Animal(val key:String,val x:Float,val d:Float,val y:Float,val scale:Float,val yaw:Float,val spread:Float=1f)
    fun isGroundAnimal(key:String):Boolean =
        key=="wild_rabbit"||key=="wild_deer"||key=="wild_boar"||key=="wild_crab"
    fun frame(zone:HouseZone,seconds:Float,minute:Int,seed:Long,wet:Boolean):List<Animal>{
        val t=(seconds.takeIf{it.isFinite()}?:0f).coerceAtLeast(0f)%1200f
        val dawn=minute in 280..570
        val daylight=minute in 280..1120
        val p=Math.floorMod(seed,61L).toFloat()*.09f
        fun fish(key:String,x:Float,d:Float,i:Int,scale:Float):Animal {
            val a=t*(1.05f+.23f*i)+p+i*1.8f
            val breach=((t+i*2.39f+p)%11f-9.8f).coerceIn(0f,1.2f)/1.2f
            return Animal(key,x+.12f*sin(a),d+.30f*cos(a),.035f+.13f*sin(breach*PI.toFloat()),scale,
                -90f+16f*sin(a)+(if(cos(a)<0f)180f else 0f),.89f+.11f*sin(a*7f))
        }
        fun bird(key:String,cx:Float,cd:Float,y:Float,i:Int,scale:Float):Animal {
            val a=t*(.61f+i*.08f)+p+i*1.27f
            val dive=if(key=="wild_kingfisher")max(0f,sin(a*.66f)).pow(14)*.71f else 0f
            return Animal(key,cx+sin(a)*.93f,cd+cos(a)*.54f,y+.13f*sin(a*1.8f)-dive,scale,
                a*57.2958f,.53f+.47f*abs(sin(t*(5.6f+i*.65f)+i)))
        }
        return when(zone){
            HouseZone.RIVER -> buildList {
                add(fish("wild_trout",FieldLife.riverX(2.38f),6.8f,0,.88f))
                add(fish("wild_trout",FieldLife.riverX(2.64f),6.38f,1,.67f))
                if(daylight&&!wet)add(bird("wild_kingfisher",1.34f,6.5f,.90f,1,.82f))
            }
            HouseZone.SEA -> buildList{
                add(fish("wild_sardine",-.37f,13.85f,0,.82f))
                add(fish("wild_sardine",-.01f,14.12f,1,.71f))
                add(fish("wild_sardine",.27f,14.32f,2,.74f))
                if(daylight&&!wet){add(bird("wild_gull",-.42f,11.10f,1.53f,0,1.11f));add(bird("wild_gull",.79f,11.76f,1.68f,1,.92f))}
                if(!wet)add(Animal("wild_crab",1.13f+.27f*sin(t*1.7f),11.66f,.015f,.82f,if(cos(t*1.7f)>0f)12f else -12f))
            }
            HouseZone.FOREST -> if(wet||!daylight)emptyList() else buildList {
                add(bird("wild_sparrow",.25f,7.64f,.96f,0,.72f))
                if(dawn)add(bird("wild_sparrow",-.45f,8.45f,1.28f,1,.64f))
                val a=t*.81f+p
                add(Animal("wild_rabbit",.86f+.28f*sin(a),7.57f+.32f*cos(a),
                    .002f+.086f*abs(sin(a*3.5f)),1.14f,if(cos(a)>0f)36f else -36f))
                if(minute in 370..575||minute in 960..1090){
                    val stroll=t*.21f+p
                    add(Animal("wild_deer",-1.19f+.22f*sin(stroll),9.48f+.32f*cos(stroll),
                        .002f,1.22f,12f+18f*sin(stroll)))
                }
            }
            HouseZone.MOUNTAIN->if(daylight&&!wet)listOf(bird("wild_kite",-.19f,11.70f,2.29f,0,1.42f))else emptyList()
            HouseZone.GARDEN->if(dawn&&!wet)listOf(bird("wild_sparrow",-.54f,7.64f,.69f,0,.68f))else emptyList()
            else->emptyList()
        }
    }
    fun mesh(key:String):Geometry?{
        val b=B()
        with(b){when(key){
            "wild_trout","wild_sardine"->{
                val trout=key=="wild_trout"; val c=if(trout)0x678b84 else 0x76a6bf
                box(0f,.032f,0f,.117f,.080f,.250f,c);box(0f,.010f,.036f,.091f,.036f,.202f,0xc8d6cf)
                box(0f,.054f,.124f,.078f,.043f,.081f,0xb1c7c2);box(0f,.031f,-.15f,.042f,.061f,.061f,c)
                box(0f,.048f,-.192f,.024f,.123f,.071f,c);box(0f,.105f,-.014f,.034f,.049f,.103f,c)
                for(s in listOf(-1f,1f)){box(s*.040f,.081f,.14f,.012f,.018f,.017f,0x313746)
                    if(trout)for(j in 0..2)box(s*.058f,.065f,-.06f+j*.051f,.005f,.011f,.015f,0xbc826d)}
            }
            "wild_sparrow","wild_gull","wild_kite","wild_kingfisher"->{
                val gull=key=="wild_gull";val kite=key=="wild_kite";val king=key=="wild_kingfisher";val span=if(kite).64f else if(gull).54f else .30f
                val body=if(king)0x408f98 else if(gull)0xf4eddf else if(kite)0x936952 else 0xb99574
                val wing=if(king)0x467587 else if(gull)0xbec8c9 else if(kite)0x6e514b else 0x856b5b
                box(0f,0f,0f,.13f,.11f,.31f,body);box(0f,.055f,.147f,.112f,.107f,.104f,body)
                box(0f,.061f,.224f,.046f,.041f,if(king).11f else .065f,if(gull||kite||king)0xdca466 else 0x76534b)
                box(0f,.024f,-.188f,.088f,.030f,.117f,wing)
                for(s in listOf(-1f,1f)){
                    box(s*span*.274f,.053f,-.015f,span*.54f,.034f,.175f,wing)
                    box(s*span*.591f,.060f,-.076f,span*.24f,.031f,.114f,if(gull)0x595b66 else wing)
                    box(s*.058f,.12f,.173f,.008f,.019f,.018f,0x302d38)
                }
            }
            "wild_rabbit"->{
                box(0f,.04f,-.04f,.24f,.19f,.30f,0xbcae9b);box(0f,.13f,.133f,.167f,.152f,.159f,0xcbbdaa)
                box(0f,.075f,-.22f,.086f,.082f,.082f,0xddcebd)
                for(s in listOf(-1f,1f)){box(s*.054f,.253f,.132f,.065f,.191f,.055f,0xb9a28f);box(s*.054f,.279f,.162f,.031f,.133f,.006f,0xda9b99);box(s*.078f,.209f,.176f,.013f,.017f,.017f,0x594753);box(s*.095f,.012f,.084f,.068f,.061f,.153f,0xb09b87)}
            }
            "wild_crab"->{
                box(0f,.027f,0f,.213f,.091f,.137f,0xbc654c)
                for(s in listOf(-1f,1f)){for(j in 0..2)box(s*.133f,.012f,-.046f+j*.049f,.082f,.026f,.025f,0xa3594a);box(s*.118f,.049f,.093f,.079f,.053f,.072f,0xd48963);box(s*.056f,.099f,.040f,.024f,.040f,.024f,0x4c494a)}
            }
            "wild_boar","wild_deer"->{
                val deer=key=="wild_deer"
                val body=if(deer)0xb17d59 else 0x745747
                val base=if(deer).35f else .14f
                val head=if(deer).51f else .177f
                box(0f,base,-.032f,if(deer).29f else .37f,.30f,.53f,body)
                box(0f,base,.20f,.169f,if(deer).29f else .16f,.147f,body)
                box(0f,head,.225f,.221f,.177f,.251f,body)
                box(0f,head,.387f,.161f,.075f,.108f,if(deer)0xd2af88 else 0xad7b6c)
                box(0f,base+.13f,-.31f,.055f,.076f,.119f,body)
                for(s in listOf(-1f,1f)){
                    box(s*.102f,head+.168f,.208f,if(deer).13f else .076f,.084f,.072f,body)
                    box(s*.115f,head+.092f,.337f,.026f,.021f,.019f,0x332d32)
                    for(z in listOf(-.198f,.173f))box(s*.117f,.012f,z,.059f,base+.06f,.067f,0x685649)
                }
            }
            else->return null
        }}
        return Geometry(b.p.toFloatArray(),b.c.toIntArray())
    }
    private class B{
        val p=ArrayList<Float>();val c=ArrayList<Int>()
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,k:Int){
            val v=Array(8){i->floatArrayOf(x+(if(i and 1==0)-w else w)*.5f,y+(if(i and 2==0)0f else h),z+(if(i and 4==0)-d else d)*.5f)}
            for(f in faces)for(j in listOf(intArrayOf(0,1,2),intArrayOf(0,2,3))){for(i in j)v[f[i]].forEach(p::add);c.add(k or -0x1000000)}
        }
        companion object {val faces=arrayOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3))}
    }
}

internal object IslandBoar {
    const val DURATION=8f
    enum class Phase { RUSTLE,RETREAT,PEEK,CLEAR }
    data class Frame(val phase:Phase,val resident:RoomPoint,val animal:IslandWildlife.Animal?)
    fun shouldStart(zone:HouseZone,beat:Long,seed:Long,origin:RoomPoint) = zone==HouseZone.FOREST && beat>=18 &&
        origin.d in 6.30f..8.65f && abs(origin.x)<=.95f && Math.floorMod((beat xor (seed*1009L))*137L,43L)==0L
    fun frame(origin:RoomPoint,seconds:Float):Frame {
        val t=(seconds.takeIf{it.isFinite()}?:0f).coerceAtLeast(0f)
        val side=if(origin.x>0f)-1f else 1f
        val safe=RoomPoint((origin.x-side*.56f).coerceIn(-1.18f,1.18f),(origin.d-.62f).coerceAtLeast(5.78f))
        val phase=when{ t<1.8f->Phase.RUSTLE;t<4.3f->Phase.RETREAT;t<6.9f->Phase.PEEK;else->Phase.CLEAR }
        val q=(t-4.15f).coerceIn(0f,3.15f)/3.15f
        val animal=if(t !in 1.35f..7.35f)null else IslandWildlife.Animal("wild_boar",side*(1.36f+.80f*q),origin.d+.68f+1.22f*q,.027f+.022f*abs(sin(t*7f)),.95f,35f*side+110f*q*side)
        return Frame(phase,if(phase==Phase.RUSTLE)origin else safe,animal)
    }
}
