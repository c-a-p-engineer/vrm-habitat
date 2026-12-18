package io.github.capengineer.vrmhabitat

import kotlin.math.*

/** Small original Geometry models; ground is y=0 and front is +Z. */
internal object IslandProps {
    val kinds = setOf("furrows", "sprout", "crop", "water_can", "sheep", "hen", "nest_box", "water_trough", "observation_jar", "target", "cow", "cow_eating", "cow_feed", "cow_fence_sound", "cow_fence_cracked", "cow_fence_hole", "cow_fence_patched")

    fun mesh(kind:String):Geometry? {
        if(kind !in kinds)return null
        return B().apply {
            when(kind) {
                "furrows" -> {
                    oval(0f,.036f,0f,.64f,.036f,.45f,0x80513f,10,4)
                    for(z in listOf(-.23f,0f,.23f)){
                        oval(0f,.040f,z,.56f,.041f,.077f,0xa97253,10,4)
                        for(x in listOf(-.36f,-.19f,.19f,.36f))
                            oval(x,.068f,z-.02f,.037f,.012f,.022f,0xc68762,6,3)
                    }
                }
                "sprout" -> plant(false)
                "crop" -> plant(true)
                "water_can" -> {
                    oval(0f,.104f,0f,.105f,.105f,.074f,0x70b9c7)
                    post(0f,.183f,0f,.053f,.055f,.023f,0xbfe3de)
                    post(0f,.207f,0f,.043f,.043f,.001f,0x42696d)
                    for(i in 0..9){
                        val a=PI.toFloat()*i/9f
                        oval(-.059f-.105f*sin(a),.105f+.086f*cos(a),0f,.022f,.022f,.025f,0x89cbd5,6,3)
                    }
                    for(i in 0..6){
                        val t=i/6f
                        oval(.081f+t*.14f,.082f+t*.124f,0f,.030f-.013f*t,.035f-.016f*t,.030f-.013f*t,0x8bcad7,6,3)
                    }
                    oval(.23f,.217f,0f,.036f,.023f,.045f,0xc1e2e0,8,4)
                }
                "sheep" -> {
                    for(x in listOf(-.118f,.118f))for(z in listOf(-.165f,.13f)){
                        post(x,.022f,z,.034f,.043f,.204f,0x6c5963,7)
                        oval(x,.028f,z+.01f,.043f,.031f,.045f,0x3b3546,7,4)
                    }
                    oval(0f,.309f,-.025f,.181f,.168f,.254f,0xf3e8d6)
                    for((i,x) in listOf(-.127f,-.066f,.065f,.124f).withIndex())for(j in 0..2)
                        oval(x,.335f+if(i in 1..2).095f else .023f,(j-1)*.138f-.027f,.081f,.087f,.090f,if((i+j)%2==0)0xfff3dd else 0xf4e4cf,8,5)
                    oval(0f,.345f,.212f,.119f,.123f,.122f,0x7a6375)
                    for(side in listOf(-1f,1f)){
                        oval(.111f*side,.367f,.225f,.067f,.030f,.053f,0x776371,8,4)
                        oval(.142f*side,.373f,.245f,.041f,.016f,.033f,0xc19198,7,3)
                        oval(.046f*side,.378f,.315f,.014f,.018f,.012f,0x272735,7,4)
                        oval(.048f*side,.384f,.323f,.005f,.005f,.005f,0xffffe0,5,3)
                    }
                    oval(0f,.306f,.321f,.062f,.045f,.060f,0x99808b,8,5)
                    oval(0f,.321f,.38f,.023f,.013f,.008f,0x523f55,6,4)
                    for(x in listOf(-.069f,0f,.069f))oval(x,.457f,.233f,.064f,.071f,.069f,0xfff1db,8,5)
                    oval(0f,.335f,-.273f,.076f,.075f,.071f,0xf2e1cd,8,4)
                }
                "hen" -> {
                    for(x in listOf(-.044f,.044f)){
                        post(x,.019f,0f,.010f,.014f,.088f,0xc7814d,6)
                        for(dx in listOf(-.016f,0f,.016f))oval(x+dx,.013f,.025f,.011f,.013f,.039f,0xd5975a,6,3)
                    }
                    oval(0f,.179f,-.029f,.101f,.112f,.138f,0xffeed3)
                    oval(0f,.273f,.062f,.064f,.070f,.061f,0xfff3db,9,5)
                    oval(0f,.265f,.125f,.028f,.016f,.035f,0xeaa34e,7,4)
                    for(i in 0..2)oval(0f,.333f+.004f*i,.025f+i*.025f,.022f,.024f+.006f*i,.019f,0xbf535b,7,4)
                    oval(0f,.227f,.105f,.027f,.031f,.017f,0xe47772,7,4)
                    for(side in listOf(-1f,1f)){
                        oval(side*.051f,.287f,.087f,.013f,.014f,.012f,0x483744,6,4)
                        oval(side*.087f,.181f,-.043f,.029f,.054f,.080f,0xe0b98b,8,4)
                        oval(side*.038f,.244f,-.141f,.028f,.076f,.058f,0xd8ad91,8,4)
                    }
                }
                "nest_box" -> {
                    box(0f,0f,0f,.068f,.55f,.084f,0x9b684f)
                    box(0f,.49f,0f,.28f,.222f,.233f,0xc49162)
                    // Vertical grain and contrasting dark circular entry on the front.
                    for(x in listOf(-.105f,.105f))box(x,.51f,.12f,.012f,.181f,.01f,0xdcaa75)
                    oval(0f,.625f,.122f,.052f,.052f,.012f,0x573638,12,5)
                    oval(0f,.559f,.153f,.017f,.018f,.066f,0xc49363,7,4)
                    roof(.18f,.701f,.816f,.15f,0x7a9a8d)
                }
                "water_trough" -> {
                    box(0f,.014f,0f,.39f,.11f,.275f,0xbd916e)
                    box(0f,.130f,0f,.335f,.008f,.214f,0x79bac6)
                    for(z in listOf(-.126f,.126f))box(0f,.108f,z,.396f,.055f,.044f,0xd8ab83)
                    for(x in listOf(-.176f,.176f))box(x,.103f,0f,.044f,.058f,.21f,0xd8ab83)
                    oval(-.057f,.14f,.022f,.09f,.002f,.009f,0xb2dcd9,7,3)
                }
                "observation_jar" -> {
                    // Soft tinted shell edge, open inset, small leaf and clear highlights.
                    post(0f,0f,0f,.094f,.096f,.025f,0xc8e4df,14)
                    post(0f,.020f,0f,.084f,.093f,.117f,0xadcdc3,14)
                    post(0f,.137f,0f,.096f,.091f,.042f,0xd39a70,14)
                    oval(0f,.183f,0f,.080f,.010f,.082f,0xe7b589,12,4)
                    oval(.022f,.082f,.092f,.042f,.013f,.010f,0xe2dfad,8,4)
                    oval(-.049f,.091f,.084f,.013f,.040f,.009f,0xe0f3e8,7,4)
                }
                "cow", "cow_eating" -> {
                    val cream=0xf7e5d0;val cocoa=0x81544f;val hoof=0x67464a
                    for(side in listOf(-1f,1f))for(z in listOf(-.164f,.119f)){
                        post(side*.106f,.018f,z,.035f,.049f,.234f,if(z<0)cocoa else cream,7)
                        oval(side*.106f,.027f,z+.015f,.044f,.030f,.050f,hoof,7,4)
                    }
                    oval(0f,.309f,-.04f,.179f,.156f,.236f,cream)
                    oval(-.135f,.346f,-.096f,.052f,.098f,.101f,cocoa,8,5)
                    oval(.146f,.307f,.033f,.046f,.080f,.083f,cocoa,8,5)
                    val bow=if(kind=="cow_eating")-.20f else 0f
                    oval(.014f,.422f+bow,.16f,.121f,.120f,.119f,cream)
                    oval(.04f,.491f+bow,.183f,.058f,.044f,.060f,cocoa,8,5)
                    oval(.006f,.365f+bow,.257f,.107f,.066f,.074f,0xea9e9d,12,6)
                    for(s in listOf(-1f,1f)){
                        oval(s*.094f,.446f+bow,.225f,.017f,.021f,.017f,0x332632,7,4)
                        oval(s*.096f,.452f+bow,.239f,.005f,.005f,.006f,0xfff4e9,5,3)
                        oval(s*.159f,.472f+bow,.167f,.060f,.029f,.046f,cocoa,8,4)
                        oval(s*.177f,.470f+bow,.189f,.031f,.014f,.024f,0xe8a3a3,7,4)
                        oval(s*.082f,.53f+bow,.148f,.025f,.046f,.024f,0xe8cdb6,7,4)
                        oval(s*.039f,.381f+bow,.323f,.013f,.008f,.007f,0x985f67,6,4)
                    }
                    for(i in 0..5)oval(.034f+i*.009f,.36f-i*.020f,-.24f-i*.008f,.023f,.022f,.024f,cocoa,6,3)
                    oval(.085f,.242f,-.283f,.030f,.042f,.026f,hoof,8,4)
                }
                "cow_feed" -> {
                    oval(0f,.038f,0f,.18f,.037f,.12f,0xcba065,10,5)
                    for(i in 0..6)oval(.11f*cos(i*2.4f),.052f,.075f*sin(i*2.4f),.05f,.034f,.043f,if(i%2==0)0xe9bf7c else 0xa9b474,7,4)
                }
                "cow_fence_sound", "cow_fence_cracked", "cow_fence_hole", "cow_fence_patched" -> {
                    val mid=(IslandCow.FRONT+IslandCow.BACK)*.5f
                    val l=IslandCow.LEFT-IslandCow.GATE;val r=IslandCow.RIGHT-IslandCow.GATE
                    val n=IslandCow.FRONT-mid;val f=IslandCow.BACK-mid
                    val g=0f;val h=IslandCow.HALF_GAP
                    val wood=0xd6a678;val postColor=0xae7959
                    fun railX(a:Float,b:Float,d:Float,c:Int=wood){for(y in listOf(.135f,.28f))box((a+b)*.5f,y,-d,b-a,.060f,.07f,c)}
                    fun railD(x:Float){for(y in listOf(.135f,.28f))box(x,y,-(n+f)*.5f,.07f,.06f,f-n,wood)}
                    fun stake(x:Float,d:Float){box(x,0f,-d,.082f,.39f,.082f,postColor);oval(x,.386f,-d,.049f,.024f,.049f,0xe1b489,7,4)}
                    railD(l);railD(r);railX(l,r,f)
                    fun rangePosts(a:Float,b:Float,put:(Float)->Unit){
                        val spans=ceil((b-a)/.90f).toInt().coerceAtLeast(1)
                        for(i in 1 until spans)put(a+(b-a)*i/spans)
                    }
                    for(x in listOf(l,r)){
                        stake(x,n);stake(x,f);rangePosts(n,f){stake(x,it)}
                    }
                    rangePosts(l,r){stake(it,f)}
                    val split=IslandCow.PARTITION-mid
                    railX(l,r,split,0xcbb582)
                    rangePosts(l,r){stake(it,split)}
                    railX(l,g-h,n);railX(g+h,r,n)
                    rangePosts(l,g-h){stake(it,n)}
                    rangePosts(g+h,r){stake(it,n)}
                    stake(g-h-.018f,n);stake(g+h+.018f,n)
                    if(kind!="cow_fence_hole")railX(g-h,g+h,n,if(kind=="cow_fence_patched")0xefd3a0 else wood)
                    if(kind=="cow_fence_cracked")for(y in listOf(.156f,.30f))for(i in 0..3)
                        box(g-.045f+i*.025f,y+(i%2)*.010f,-n+.036f,.032f,.013f,.008f,0x745548)
                    if(kind=="cow_fence_hole")for(s in listOf(-1f,1f))
                        box(g+s*.33f,.020f,-n-.107f,.104f,.042f,.08f,0xc49264)
                    if(kind=="cow_fence_patched")for(s in listOf(-1f,1f))for(y in listOf(.162f,.312f))
                        oval(g+s*.266f,y,-n+.036f,.012f,.012f,.009f,0x7b7464,6,4)
                }
                "target" -> {
                    box(0f,0f,0f,.073f,.43f,.065f,0x9a6f54)
                    box(0f,0f,0f,.244f,.043f,.16f,0xab875f)
                    for((r,depth,c) in listOf(Triple(.172f,.035f,0xe5c9a2),Triple(.132f,.052f,0xd48783),Triple(.091f,.062f,0xe9d1b0),Triple(.050f,.072f,0xcc685e)))
                        oval(0f,.463f,depth,r,r,.015f,c,18,8)
                }
            }
        }.build()
    }

    private class B{
        val xyz=ArrayList<Float>()
        val norm=ArrayList<Float>()
        val colors=ArrayList<Int>()
        private data class P(val x:Float,val y:Float,val z:Float){
            operator fun minus(p:P)=P(x-p.x,y-p.y,z-p.z)
            fun cross(p:P)=P(y*p.z-z*p.y,z*p.x-x*p.z,x*p.y-y*p.x)
            fun unit():P{val d=sqrt(x*x+y*y+z*z).coerceAtLeast(1e-8f);return P(x/d,y/d,z/d)}
        }
        private fun triangle(a:P,b:P,c:P,color:Int,na:P?=null,nb:P?=null,nc:P?=null){
            val n=if(na==null)(b-a).cross(c-a).unit() else na
            for((p,g) in listOf(a to n,b to (nb?:n),c to (nc?:n))){
                xyz.add(p.x);xyz.add(p.y);xyz.add(p.z);norm.add(g.x);norm.add(g.y);norm.add(g.z)
            }
            colors.add(color or 0xff000000.toInt())
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,c:Int){
            val p=Array(8){i->P(x+(if(i and 1==0)-w else w)/2,y+if(i and 2==0)0f else h,z+(if(i and 4==0)-d else d)/2)}
            for(f in listOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3))){
                triangle(p[f[0]],p[f[1]],p[f[2]],c);triangle(p[f[0]],p[f[2]],p[f[3]],c)
            }
        }
        fun oval(x:Float,y:Float,z:Float,rx:Float,ry:Float,rz:Float,c:Int,u:Int=12,v:Int=7){
            val q=Array(v+1){i->Array(u){j->
                val a=PI.toFloat()*i/v;val b=2f*PI.toFloat()*j/u
                val s=if(i==0||i==v)0f else sin(a)
                val xx=s*cos(b);val yy=cos(a);val zz=s*sin(b)
                P(x+rx*xx,y+ry*yy,z+rz*zz) to P(xx/rx,yy/ry,zz/rz).unit()
            }}
            for(i in 0 until v)for(j in 0 until u){
                val k=(j+1)%u
                val (a,na)=q[i][j];val(b,nb)=q[i][k];val(d,nd)=q[i+1][j];val(e,ne)=q[i+1][k]
                if(i!=0)triangle(a,b,d,c,na,nb,nd)
                if(i!=v-1)triangle(b,e,d,c,nb,ne,nd)
            }
        }
        fun post(x:Float,y:Float,z:Float,r0:Float,r1:Float,h:Float,c:Int,sides:Int=10){
            fun corner(r:Float,k:Int,dy:Float):P{val a=2f*PI.toFloat()*k/sides;return P(x+r*cos(a),y+dy,z+r*sin(a))}
            for(i in 0 until sides){
                val a=corner(r0,i,0f);val b=corner(r0,i+1,0f);val d=corner(r1,i,h);val e=corner(r1,i+1,h)
                triangle(a,d,b,c);triangle(b,d,e,c)
                triangle(P(x,y,z),a,b,c);triangle(P(x,y+h,z),e,d,c)
            }
        }
        fun roof(hw:Float,base:Float,ridge:Float,hd:Float,c:Int){
            val l0=P(-hw,base,-hd);val r0=P(hw,base,-hd);val p0=P(0f,ridge,-hd)
            val l1=P(-hw,base,hd);val r1=P(hw,base,hd);val p1=P(0f,ridge,hd)
            triangle(l0,p0,l1,c);triangle(l1,p0,p1,c)
            triangle(p0,r0,p1,c);triangle(r0,r1,p1,c)
            triangle(l1,r1,p1,0xc89667);triangle(l0,p0,r0,0xad7957)
        }
        fun plant(mature:Boolean){
            post(0f,.01f,0f,.014f,.009f,if(mature).219f else .134f,0x59805a,7)
            for(side in listOf(-1f,1f)){
                val dx=side*(if(mature).11f else .070f)
                val y=if(mature).172f else .115f
                val root=P(0f,y-.046f,0f);val tip=P(dx,y+.051f,side*.032f)
                val mid=P(dx*.50f,y+.029f,side*.059f);val outer=P(dx*.66f,y+.012f,side*(-.031f))
                triangle(root,tip,mid,0x8abf65);triangle(root,outer,tip,0x5b9756)
            }
            if(mature){
                oval(0f,.103f,.015f,.083f,.096f,.073f,0xe89954)
                oval(-.022f,.115f,.058f,.039f,.060f,.047f,0xf7b96d,8,5)
                oval(.027f,.110f,.046f,.040f,.055f,.043f,0xed9d54,8,5)
            }
        }
        fun build()=Geometry(xyz.toFloatArray(),colors.toIntArray(),norm.toFloatArray())
    }
}
