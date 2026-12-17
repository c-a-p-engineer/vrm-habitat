package io.github.capengineer.vrmhabitat

internal object SandboxAccentProps {
    fun mesh(key:String):Geometry? {
        val p=mutableListOf<Float>();val c=mutableListOf<Int>()
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,color:Int){
            val v=Array(8){i->floatArrayOf(x+(if(i and 1==0)-w else w)/2,y+if(i and 2==0)0f else h,z+(if(i and 4==0)-d else d)/2)}
            for((k,f) in arrayOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),
                intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3)).withIndex()){
                val colorFace=if(k==5)(color+0x0d0c09).coerceAtMost(0xffffff) else color
                for(j in listOf(0,1,2,0,2,3))v[f[j]].forEach(p::add)
                repeat(2){c.add(colorFace or 0xff000000.toInt())}
            }
        }
        when(key){
            "block_cow"->{
                for(x in listOf(-.108f,.108f))for(z in listOf(-.13f,.11f)){
                    box(x,.012f,z,.071f,.16f,.083f,0xe4cbae)
                    box(x,0f,z,.071f,.045f,.091f,0x68535a)
                }
                box(0f,.145f,-.015f,.31f,.24f,.38f,0xe8d3ba)
                box(-.122f,.273f,-.064f,.071f,.11f,.18f,0x93655a)
                box(.14f,.206f,.07f,.038f,.165f,.092f,0x987068)
                box(.0f,.25f,.188f,.217f,.207f,.19f,0xf0dbc2)
                box(.0f,.269f,.298f,.189f,.083f,.048f,0xe79296)
                for(x in listOf(-.072f,.072f)){
                    box(x,.391f,.286f,.031f,.033f,.009f,0x3d3340)
                    box(x*1.85f,.408f,.193f,.068f,.047f,.076f,0xb27770)
                    box(x,.440f,.144f,.034f,.036f,.038f,0xe5bf93)
                }
                box(.021f,.233f,-.243f,.036f,.092f,.045f,0x896757)
            }
            "block_berries"->{
                box(0f,0f,0f,.18f,.04f,.14f,0x9e794b)
                for(i in -1..1)box(i*.055f,.033f,.023f,.047f,.045f,.046f,if(i==0)0xdc7a76 else 0xb45560)
                box(.015f,.071f,.010f,.061f,.015f,.032f,0x84a468)
            }
            "gift_ball"->{
                box(0f,.025f,0f,.173f,.148f,.16f,0xde9474)
                box(0f,.002f,0f,.133f,.19f,.115f,0xd99576)
                box(0f,.102f,.078f,.17f,.033f,.017f,0x76b9ae)
            }
            "clay_lump" -> {
                box(0f,0f,0f,.19f,.072f,.15f,0xaf765a)
                box(-.038f,.065f,.01f,.11f,.044f,.11f,0xbe8967)
            }
            "stone_ring", "stone_stove" -> {
                val stove=key=="stone_stove"
                for(i in -1..1)for(j in -1..1)if(i!=0||j!=0){
                    val h=if(stove&&j!=1).19f else .065f
                    box(i*.118f,0f,j*.112f,.122f,h,.112f,if((i+j)%2==0)0x8f8d80 else 0x757969)
                }
                box(0f,.004f,0f,.102f,.027f,.11f,0x59493e)
                if(stove){
                    box(0f,.19f,-.037f,.37f,.047f,.27f,0xc08765)
                    box(.091f,.23f,-.106f,.093f,.14f,.092f,0x8a6853)
                }
            }
            "hay_feed" -> {
                box(0f,0f,0f,.30f,.045f,.20f,0x896846)
                for(i in 0..6)box((i-3)*.036f,.044f,if(i%2==0).021f else -.016f,.049f,.031f,.149f,
                    if(i%2==0)0xd6b664 else 0xbaa151)
            }
            "bridge_rough" -> {
                for(i in 0..2)box(-.18f+i*.17f,.008f,.024f*(i%2),.135f,.014f,.31f,0x705245)
            }
            "bridge_stop" -> {
                for(x in listOf(-.24f,.24f))box(x,0f,0f,.071f,.36f,.067f,0x795542)
                box(0f,.22f,0f,.56f,.095f,.061f,0xbc7757)
                for(x in listOf(-.17f,0f,.17f))box(x,.223f,.032f,.056f,.09f,.016f,0xe9c093)
            }
            "wood_chip"->box(0f,0f,0f,.036f,.045f,.07f,0xc39a6f)
            else->return null
        }
        return Geometry(p.toFloatArray(),c.toIntArray())
    }
}
