package io.github.capengineer.vrmhabitat

import kotlin.math.sqrt

/** Original block-diorama objects. +Y is up; +Z is the legible side; y=0 is ground. */
internal object BlockIslandProps {
    val kinds = setOf("foundation","floor","walls","roof","tent","bedroll","workshop","bench","hole",
        "stone","logs","sapling","stump","axe","spade","top","flower","furrows","sprout","crop","water_can",
        "fruit","nuts","caught_fish","drift_bottle","drift_letter","wind_chime","gift_box","bridge_planks")

    private const val WOOD=0xC69B71
    private const val HONEY=0xE0B788
    private const val BARK=0x886552
    private const val CLAY=0xB87962
    private const val TEAL=0x72AE9B
    private const val SEA=0x78B5C3
    private const val LINEN=0xF0E0BC
    private const val SOIL=0x8D644E
    private const val STONE=0xA7A097
    private const val LEAF=0x86A866

    fun mesh(kind:String):Geometry? {
        if (kind !in kinds)return null
        return Mesh().apply {
            when(kind){
                "foundation","floor" -> {
                    for(x in listOf(-.46f,.46f))for(z in listOf(-.33f,.33f))
                        brick(x,0f,z,.24f,.093f,.26f,STONE,.024f)
                    brick(0f,.065f,0f,1.24f,.061f,1.03f,BARK,.017f)
                    for(i in -3..3){
                        val x=.172f*i
                        brick(x,.116f,.008f,.166f,.041f,1.012f,if(i%2==0) HONEY else WOOD,.006f)
                        if(i%2==0)for(z in listOf(-.433f,.432f))
                            brick(x,.155f,z,.023f,.004f,.023f,BARK,.001f)
                    }
                }
                "walls" -> {
                    // Independent stage: matches the floor top with no floating post.
                    for(x in listOf(-.559f,.559f))for(z in listOf(-.466f,.466f))
                        brick(x,.154f,z,.094f,.628f,.094f,BARK,.007f)
                    for(i in 0..4){
                        val y=.157f+i*.119f
                        val c=if(i%2==0) WOOD else HONEY
                        brick(0f,y,-.471f,1.07f,.117f,.074f,c,.005f)
                        for(x in listOf(-.558f,.558f))brick(x,y,0f,.075f,.117f,.89f,c,.005f)
                        for(x in listOf(-.384f,.384f)){
                            if(x<0f&&i in 2..3){
                                for(dx in listOf(-.139f,.134f))brick(x+dx,y,.467f,.103f,.117f,.075f,c,.004f)
                            }else brick(x,y,.467f,.335f,.117f,.075f,c,.005f)
                        }
                    }
                    brick(-.386f,.391f,.48f,.242f,.270f,.043f,BARK,.004f)
                    brick(-.386f,.424f,.504f,.177f,.205f,.021f,SEA,.004f)
                    brick(-.386f,.423f,.518f,.022f,.20f,.014f,LINEN,.001f)
                    brick(-.386f,.516f,.519f,.18f,.019f,.014f,LINEN,.001f)
                    brick(0f,.697f,.474f,1.11f,.091f,.088f,BARK,.008f)
                    brick(0f,.008f,.597f,.40f,.122f,.207f,HONEY,.022f)
                }
                "roof" -> {
                    // Stepped roof with closed gables. Each row slightly overhangs the one below.
                    gable(.616f,.757f,1.168f,.516f,HONEY)
                    for(j in 0..4){
                        val x=.604f-j*.127f;val y=.781f+j*.091f
                        for(side in listOf(-1,1))for(i in -2..2){
                            brick(side*x,y,i*.233f,.164f,.089f,.228f,
                                if((i+j)%2==0) TEAL else 0x639F8D,.010f)
                        }
                    }
                    brick(0f,1.232f,0f,.235f,.064f,1.20f,0x558B7E,.018f)
                }
                "tent" -> {
                    gable(.42f,.009f,.659f,.394f,TEAL)
                    gable(.18f,.014f,.373f,.412f,0x4C6A66,.386f)
                    brick(0f,.007f,.481f,.38f,.027f,.288f,CLAY,.008f)
                    brick(0f,.630f,0f,.057f,.032f,.815f,LINEN,.006f)
                }
                "bedroll" -> {
                    brick(0f,.008f,0f,.55f,.076f,.765f,0xC5A9B7,.032f)
                    brick(0f,.074f,.064f,.545f,.022f,.535f,CLAY,.009f)
                    brick(0f,.084f,-.250f,.414f,.063f,.203f,LINEN,.019f)
                }
                "workshop","bench" -> {
                    val work=kind=="workshop"
                    val y=if(work).320f else .205f
                    for(x in listOf(-.252f,.252f))for(z in listOf(-.123f,.123f))
                        brick(x,0f,z,.061f,y,.062f,BARK,.009f)
                    for(i in -1..1)brick(0f,y,i*.104f,.613f,.061f,.100f,if(i==0)HONEY else WOOD,.007f)
                    if(work){
                        brick(.119f,.383f,-.056f,.18f,.035f,.116f,LINEN,.004f)
                        brick(-.153f,.383f,.044f,.157f,.024f,.033f,BARK,.003f)
                        brick(-.22f,.405f,.045f,.061f,.040f,.079f,STONE,.004f)
                    } else{
                        for(x in listOf(-.241f,.241f))brick(x,y,-.15f,.046f,.211f,.043f,BARK,.005f)
                        brick(0f,y+.152f,-.16f,.612f,.066f,.051f,HONEY,.007f)
                    }
                }
                "bridge_planks" -> {
                    // Tied pale boards at the near bank: visually not raw logs or finished bridge.
                    for(i in -1..1)brick(0f,.006f,i*.071f,.447f,.044f,.067f,if(i==0)HONEY else WOOD,.006f)
                    brick(-.020f,.050f,-.034f,.418f,.033f,.066f,HONEY,.006f)
                    brick(.019f,.050f,.036f,.429f,.034f,.067f,WOOD,.006f)
                    for(x in listOf(-.136f,.132f))brick(x,.084f,0f,.028f,.008f,.213f,TEAL,.002f)
                }
                "logs" -> for(i in -1..1){
                    val x=i*.064f;val y=if(i==0).050f else .002f
                    brick(x,y,0f,.064f,.063f,.272f,BARK,.012f)
                    for(s in listOf(-1,1)){
                        brick(x,y+.011f,s*.138f,.05f,.042f,.012f,HONEY,.007f)
                        brick(x,y+.023f,s*.145f,.024f,.017f,.005f,WOOD,.002f)
                    }
                }
                "stone" -> {
                    brick(-.032f,0f,-.005f,.151f,.113f,.133f,STONE,.034f)
                    brick(.070f,.004f,.033f,.09f,.067f,.090f,0xB7AC9D,.021f)
                }
                "hole" -> {
                    brick(0f,.002f,0f,.354f,.021f,.265f,0x664D43,.021f)
                    for(i in 0..3)brick(.16f+(i%2)*.044f,.005f,i*.054f-.073f,.094f,.029f,.071f,SOIL,.011f)
                }
                "stump" -> {
                    brick(0f,0f,0f,.310f,.179f,.281f,BARK,.025f)
                    brick(0f,.176f,0f,.283f,.026f,.246f,HONEY,.017f)
                    brick(.025f,.201f,-.014f,.115f,.003f,.100f,WOOD,.013f)
                    brick(.023f,.203f,-.011f,.052f,.003f,.044f,LINEN,.004f)
                }
                "sapling" -> {
                    brick(0f,0f,0f,.087f,.600f,.093f,BARK,.009f)
                    brick(0f,.349f,0f,.456f,.219f,.380f,LEAF,.038f)
                    brick(-.027f,.530f,-.007f,.356f,.182f,.330f,0x96B877,.034f)
                    brick(-.030f,.691f,.005f,.220f,.165f,.214f,0xA5C282,.026f)
                }
                "axe","spade" -> {
                    brick(0f,.006f,0f,.036f,.326f,.037f,WOOD,.007f)
                    brick(0f,.010f,0f,.041f,.087f,.042f,BARK,.004f)
                    if(kind=="axe"){
                        brick(.036f,.278f,0f,.111f,.111f,.041f,STONE,.009f)
                        brick(.093f,.274f,0f,.048f,.119f,.028f,0xD7D5C4,.006f)
                    }else{
                        brick(0f,.285f,0f,.108f,.086f,.040f,STONE,.008f)
                        brick(0f,.355f,0f,.111f,.066f,.031f,0xD7D5C4,.012f)
                    }
                }
                "furrows" -> {
                    brick(0f,.001f,0f,IslandCultivation.SOIL_WIDTH,.056f,IslandCultivation.SOIL_DEPTH,SOIL,.017f)
                    for(z in listOf(-.25f,0f,.25f)){
                        brick(0f,.054f,z,1.12f,.032f,.110f,0xB4835C,.015f)
                        for(x in listOf(-.42f,-.20f,0f,.20f,.42f))
                            brick(x,.084f,z,.082f,.011f,.045f,0xC59671,.003f)
                    }
                }
                "sprout","crop","flower" -> {
                    val farm=kind!="flower"
                    val grown=kind=="crop"
                    val height=if(grown).206f else .150f
                    brick(0f,.001f,0f,.023f,height,.027f,LEAF,.003f)
                    for(s in listOf(-1,1)){
                        brick(s*.054f,height*.65f,s*.014f,.081f,.034f,.057f,if(s>0)LEAF else 0xA5BF77,.007f)
                        brick(s*.086f,height*.8f,s*.016f,.058f,.021f,.044f,LEAF,.006f)
                    }
                    if(grown){
                        brick(-.005f,.014f,.020f,.133f,.124f,.111f,0xDC9150,.023f)
                        brick(-.005f,.012f,.021f,.093f,.052f,.072f,0xEBAB66,.006f)
                    }
                    if(!farm){
                        for(s in listOf(-1,1))brick(s*.037f,.159f,0f,.059f,.037f,.082f,0xDF9C9B,.008f)
                        brick(0f,.189f,.007f,.049f,.019f,.048f,0xF1CF81,.005f)
                    }
                }
                "top" -> {
                    brick(0f,.004f,0f,.034f,.029f,.035f,BARK,.005f)
                    brick(0f,.029f,0f,.092f,.053f,.092f,WOOD,.014f)
                    brick(0f,.063f,0f,.142f,.046f,.142f,TEAL,.016f)
                    brick(0f,.107f,0f,.107f,.028f,.104f,CLAY,.012f)
                    brick(0f,.132f,0f,.027f,.048f,.027f,HONEY,.004f)
                }
                "water_can" -> {
                    brick(0f,.004f,0f,.179f,.175f,.132f,SEA,.023f)
                    brick(0f,.173f,0f,.112f,.016f,.079f,0x497D83,.004f)
                    brick(-.138f,.046f,0f,.030f,.124f,.047f,SEA,.004f)
                    for(y in listOf(.046f,.144f))brick(-.106f,y,0f,.061f,.028f,.046f,SEA,.006f)
                    for(i in 0..3)brick(.10f+i*.035f,.101f+i*.025f,0f,.042f,.042f,.042f,SEA,.008f)
                    brick(.225f,.183f,0f,.034f,.041f,.075f,0xC2DECE,.007f)
                }
                "fruit" -> {
                    brick(0f,.012f,0f,.177f,.164f,.153f,0xD97563,.033f)
                    brick(-.044f,.143f,.007f,.098f,.046f,.109f,0xE48771,.013f)
                    brick(.041f,.145f,0f,.086f,.041f,.105f,0xD97B69,.013f)
                    brick(0f,.174f,0f,.021f,.056f,.025f,BARK,.005f)
                    brick(.054f,.206f,.005f,.087f,.021f,.041f,LEAF,.005f)
                }
                "nuts" -> for(i in 0..1){
                    val x=i*.095f-.049f;val z=if(i==0).023f else -.025f;val y=i*.007f
                    brick(x,y,z,.091f,.087f,.085f,WOOD,.015f)
                    brick(x,y+.065f,z,.104f,.042f,.100f,BARK,.011f)
                    brick(x,y+.102f,z,.020f,.029f,.021f,HONEY,.005f)
                }
                "caught_fish" -> {
                    brick(-.031f,.022f,0f,.260f,.098f,.061f,SEA,.024f)
                    brick(-.048f,.014f,0f,.178f,.032f,.054f,0xAAD0CE,.009f)
                    brick(.147f,.031f,0f,.070f,.084f,.024f,0x668FA5,.009f)
                    brick(.195f,.014f,0f,.040f,.117f,.022f,0x668FA5,.008f)
                    for(s in listOf(-1,1)){
                        brick(-.120f,.079f,s*.031f,.032f,.029f,.012f,LINEN,.003f)
                        brick(-.123f,.086f,s*.038f,.015f,.015f,.005f,0x3B5963,.001f)
                    }
                }
                "drift_bottle" -> {
                    brick(0f,0f,0f,.129f,.176f,.102f,0x8FBFB4,.018f)
                    brick(0f,.156f,0f,.077f,.062f,.067f,TEAL,.012f)
                    brick(0f,.208f,0f,.056f,.052f,.052f,WOOD,.011f)
                    brick(0f,.201f,0f,.083f,.020f,.074f,0x51929A,.004f)
                    brick(-.006f,.054f,.050f,.075f,.061f,.013f,LINEN,.004f)
                    brick(-.006f,.079f,.057f,.039f,.010f,.006f,0x609193,.002f)
                }
                "drift_letter" -> {
                    brick(0f,.004f,0f,.238f,.149f,.020f,LINEN,.006f)
                    triangle(V(-.114f,.148f,.013f),V(.114f,.148f,.013f),V(0f,.059f,.013f),0xD7BA8D)
                    brick(0f,.054f,.016f,.048f,.049f,.015f,0x669FA4,.006f)
                }
                "wind_chime" -> {
                    brick(0f,.140f,0f,.149f,.102f,.136f,SEA,.025f)
                    brick(0f,.139f,0f,.164f,.019f,.146f,0x6596AF,.008f)
                    brick(0f,.236f,0f,.010f,.074f,.010f,HONEY,.002f)
                    brick(0f,.008f,.011f,.008f,.149f,.009f,BARK,.002f)
                    brick(.021f,.004f,.015f,.040f,.081f,.012f,0xD39894,.003f)
                }
                "gift_box" -> {
                    brick(0f,.001f,0f,.204f,.136f,.179f,CLAY,.015f)
                    brick(0f,.128f,0f,.223f,.034f,.194f,0xEBB497,.009f)
                    brick(0f,.004f,0f,.034f,.158f,.198f,SEA,.004f)
                    brick(0f,.157f,0f,.224f,.013f,.034f,SEA,.003f)
                    for(s in listOf(-1,1))brick(s*.038f,.170f,0f,.058f,.023f,.041f,0x8AC0C7,.006f)
                }
            }
        }.build()
    }

    private data class V(val x:Float,val y:Float,val z:Float){
        operator fun minus(b:V)=V(x-b.x,y-b.y,z-b.z)
        fun cross(b:V)=V(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x)
        fun unit():V{val l=sqrt(x*x+y*y+z*z).coerceAtLeast(.000001f);return V(x/l,y/l,z/l)}
    }
    private class Mesh {
        val points=ArrayList<Float>();val normals=ArrayList<Float>();val colors=ArrayList<Int>()
        fun triangle(a:V,b:V,c:V,color:Int) {
            val n=(b-a).cross(c-a).unit()
            for(v in listOf(a,b,c)){points.add(v.x);points.add(v.y);points.add(v.z);normals.add(n.x);normals.add(n.y);normals.add(n.z)}
            colors.add(color or 0xff000000.toInt())
        }
        fun quad(a:V,b:V,c:V,d:V,color:Int){triangle(a,b,c,color);triangle(a,c,d,color)}
        fun gable(hw:Float,y:Float,peak:Float,hd:Float,color:Int,back:Float=-hd){
            val a=V(-hw,y,back);val b=V(hw,y,back);val c=V(0f,peak,back)
            val d=V(-hw,y,hd);val e=V(hw,y,hd);val f=V(0f,peak,hd)
            triangle(a,c,b,tint(color,.88f));triangle(d,e,f,tint(color,1.04f))
            quad(a,d,f,c,tint(color,.96f));quad(b,c,f,e,color)
            quad(a,b,e,d,tint(color,.82f))
        }
        fun brick(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,color:Int,edge:Float){
            val r=edge.coerceAtMost(minOf(w,h,d)*.42f)
            // An eight-point XZ outline with inset top/bottom caps. 60 triangles, no texture.
            fun ring(yy:Float, inset:Float):Array<V>{
                val a=w/2-inset;val b=d/2-inset
                val e=(r-inset*.49f).coerceAtLeast(.0001f)
                return arrayOf(V(x-a+e,yy,z-b),V(x+a-e,yy,z-b),V(x+a,yy,z-b+e),V(x+a,yy,z+b-e),
                    V(x+a-e,yy,z+b),V(x-a+e,yy,z+b),V(x-a,yy,z+b-e),V(x-a,yy,z-b+e))
            }
            val rings=arrayOf(ring(y,r*.65f),ring(y+r,0f),ring(y+h-r,0f),ring(y+h,r*.65f))
            for(j in 0..2)for(i in 0..7){
                val n=(i+1)%8;val l=rings[j];val u=rings[j+1]
                val tone=when(j){0->.84f;2->1.035f;else->when(i){2,6->.93f;4->1.025f;0->.86f;else->.96f}}
                quad(l[i],u[i],u[n],l[n],tint(color,tone))
            }
            for(i in 1..6){
                triangle(rings[0][0],rings[0][i],rings[0][i+1],tint(color,.82f))
                triangle(rings[3][0],rings[3][i+1],rings[3][i],tint(color,1.10f))
            }
        }
        fun build()=Geometry(points.toFloatArray(),colors.toIntArray(),normals.toFloatArray())
    }
    private fun tint(color:Int,k:Float):Int {
        fun c(s:Int)=(((color shr s) and 255)*k+.5f).toInt().coerceIn(0,255)
        return (c(16) shl 16) or (c(8) shl 8) or c(0)
    }
}
