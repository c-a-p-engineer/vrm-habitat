package io.github.capengineer.vrmhabitat

/** Small original block props; the outdoor walking space is left clear around their anchors. */
internal object IslandLifeExtras {
    fun mesh(key:String):Geometry? {
        val pp=ArrayList<Float>();val cc=ArrayList<Int>(); val em=ArrayList<Int>()
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,color:Int,glow:Int=0, tilt:Float=0f){
            val radians=tilt*.017453293f
            val sn=kotlin.math.sin(radians); val cs=kotlin.math.cos(radians)
            val v=Array(8){i->
                val px=if(i and 1==0)-w/2f else w/2f; val py=if(i and 2==0)0f else h
                floatArrayOf(x+px*cs-py*sn,y+px*sn+py*cs,z+(if(i and 4==0)-d else d)/2f)
            }
            val faces=arrayOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),
                intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3))
            for(f in faces)for(j in listOf(0,1,2,0,2,3).chunked(3)){
                for(i in j) v[f[i]].forEach(pp::add)
                cc.add(color or 0xff000000.toInt());em.add(glow)
            }
        }
        val old=0x826354;val wood=0xa47b55;val pale=0xd1a97b
        when(key) {
            "bamboo_bundle" -> {
                // Short green culms with six pale joints, exposed ends and a fibre tie.
                for(i in -1..1) {
                    val z=i*.073f;val y=if(i==0).04f else .014f
                    box(0f,y,z,.55f,.060f,.058f,if(i==0)0x91ad62 else 0x719b50)
                    for(j in -2..2)box(j*.101f,y-.004f,z,.019f,.068f,.068f,0xb0c879)
                    for(s in listOf(-1,1))box(s*.279f,y+.012f,z,.012f,.034f,.031f,0x495035)
                }
                box(.032f,.006f,0f,.050f,.105f,.222f,0xb59765)
            }
            "open_plot" -> for(i in -2..2)box(i*.23f,.002f,0f,.212f,.012f,.88f,if(i%2==0)0xb29974 else 0xa89170)
            "leaf_lean","wing_canopy" -> {
                for(a in listOf(-.47f,.47f)){
                    box(a,0f,-.33f,.075f,.62f,.071f,old)
                    box(a,0f,.32f,.058f,.47f,.061f,wood)
                }
                for(i in -3..3)for(j in -2..2)
                    box(i*.157f,.67f-j*.035f,j*.187f,.17f,.045f,.205f,
                        if((i+j)%3==0)0x8aae74 else if((i+j)%2==0)0x638d68 else 0x73996a)
                if(key=="wing_canopy")for(i in -2..2)box(i*.18f,.02f,0f,.165f,.048f,.72f,pale)
            }
            "rain_pebble" -> {
                box(0f,0f,0f,.16f,.052f,.124f,0xa99b8b,0x6e6862,tilt=-5f)
                box(.01f,.046f,0f,.114f,.027f,.091f,0xc2b5a6)
            }
            "hand_torch" -> {
                box(0f,0f,0f,.075f,.45f,.071f,old)
                box(0f,.37f,0f,.115f,.104f,.111f,0x84624b)
                box(.005f,.46f,0f,.119f,.15f,.115f,0xe4843c,0x841e04,tilt=-8f)
                box(.015f,.49f,.012f,.076f,.17f,.072f,0xffc66d,0x995c16,tilt=12f)
                box(-.018f,.47f,.025f,.040f,.086f,.037f,0xffe7a8,0xb6945a)
            }
            "firewood","island_hearth" ->{
                for(i in 0..6){val a=i*.9f; box(kotlin.math.cos(a)*.18f,0f,kotlin.math.sin(a)*.16f,.073f,.065f,.08f,0x74666a)}
                box(0f,.02f,0f,.10f,.062f,.27f,old,tilt=-9f)
                box(0f,.040f,.018f,.24f,.052f,.06f,wood,tilt=8f)
                if(key=="island_hearth"){
                    box(0f,.067f,0f,.111f,.17f,.12f,0xd16742,0x74310d,tilt=12f)
                    box(.01f,.089f,.023f,.079f,.12f,.085f,0xe9a556,0x7f5014,tilt=-7f)
                    box(.009f,.105f,.075f,.037f,.057f,.022f,0xf5d29b,0x786235)
                }
            }
            "shore_dock" ->{
                for(x in listOf(-.29f,.29f))for(z in listOf(-.43f,.49f))box(x,-.06f,z,.082f,.19f,.079f,old)
                for(i in -4..4)box(0f,.041f,i*.13f,.62f,.048f,.12f,if(i%2==0)pale else wood)
            }
            "island_skiff" ->{
                for(i in -3..3){
                    val w=.61f-kotlin.math.abs(i)*.10f
                    box(0f,-.049f,i*.19f,w,.14f,.186f,if(i%2==0)wood else old)
                    for(sign in listOf(-1,1))box(sign*(w*.51f),.065f,i*.19f,.056f,.115f,.210f,0x6f7767)
                }
                for(z in listOf(-.27f,.27f))box(0f,.092f,z,.43f,.039f,.105f,pale)
                box(.32f,.04f,.16f,.059f,.045f,.82f,old)
            }
            "island_bee" ->{
                box(0f,.023f,0f,.083f,.074f,.118f,0xe2b659)
                box(0f,.032f,-.021f,.086f,.044f,.029f,0x514b47)
                for(x in listOf(-.068f,.068f))box(x,.079f,-.018f,.094f,.012f,.074f,0xe1ddee)
            }
            "island_crab" ->{
                box(0f,.048f,0f,.23f,.083f,.123f,0xce7d66)
                for(sign in listOf(-1,1)){
                    for(i in -1..1)box(sign*.128f,.019f,i*.045f,.077f,.026f,.029f,0xb96356)
                    box(sign*.15f,.071f,.079f,.067f,.058f,.069f,0xd58b70)
                    box(sign*.063f,.124f,.042f,.023f,.028f,.023f,0x4b3d49)
                }
            }
            "plank_supply" -> for(i in -1..1)box(i*.073f,0f,0f,.068f,.032f,.35f,pale)
            "cabin_frame" -> {
                for(x in listOf(-1.20f,1.20f))for(z in listOf(-1.08f,1.08f))
                    box(x,0f,z,.112f,1.55f,.112f,old)
                for(x in listOf(-1.20f,1.20f))box(x,1.43f,0f,.12f,.115f,2.24f,wood)
                for(z in listOf(-1.08f,1.08f))box(0f,1.44f,z,2.33f,.11f,.12f,old)
            }
            "rod_section" -> box(0f,0f,0f,1f,1f,1f,0x81583d)
            "fishing_thread" -> box(0f,0f,0f,1f,1f,1f,0xf5ebd6,0x2b2520)
            "bright_float" -> {
                box(0f,-.032f,0f,.084f,.053f,.084f,0xf5e8c9)
                box(0f,.008f,0f,.071f,.046f,.071f,0xe26e66,0x170500)
            }
            "fishing_splash" -> box(0f,0f,0f,.070f,.023f,.035f,0xceeeeb,0x183435)
            "catch_basket" -> {
                box(0f,0f,0f,.27f,.041f,.24f,old)
                for(s in listOf(-1f,1f)){
                    box(s*.123f,.030f,0f,.031f,.102f,.239f,pale)
                    box(0f,.030f,s*.106f,.24f,.101f,.034f,wood)
                }
            }
            "mud_drop" -> box(0f,0f,0f,.030f,.032f,.039f,0x755342)
            else -> return null
        }
        return Geometry(pp.toFloatArray(),cc.toIntArray(),emissive=em.toIntArray())
    }
}
