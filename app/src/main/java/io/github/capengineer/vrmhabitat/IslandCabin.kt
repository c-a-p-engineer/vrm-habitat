package io.github.capengineer.vrmhabitat

/** Shared anchors for the island shelter, path and sleeping support. +Z is toward the entrance. */
internal object IslandCabin {
    const val CENTER_D=10.30f
    const val REST_D=9.50f
    const val FLOOR_TOP=.065f
    const val LEAF_TOP=.024f
    const val MAT_TOP=.041f
    const val BED_TOP=.154f
    private const val ORIGINAL_WALL_X=1.24f
    private const val ORIGINAL_DOOR_HALF=.58f
    const val BASE_WIDTH=1.22f
    const val BASE_DEPTH=1.12f
    const val WALL_X=ORIGINAL_WALL_X*BASE_WIDTH
    const val BACK_D=CENTER_D+(11.42f-CENTER_D)*BASE_DEPTH
    const val FRONT_D=CENTER_D+(9.05f-CENTER_D)*BASE_DEPTH
    const val DOOR_HALF=ORIGINAL_DOOR_HALF*BASE_WIDTH

    const val UPGRADED_WIDTH=1.32f
    fun widthScale(upgraded:Boolean)=BASE_WIDTH*(if(upgraded)UPGRADED_WIDTH else 1f)
    fun wallX(upgraded:Boolean)=ORIGINAL_WALL_X*widthScale(upgraded)
    fun doorHalf(upgraded:Boolean)=ORIGINAL_DOOR_HALF*widthScale(upgraded)
    fun localDepth(original:Float)=CENTER_D+(original-CENTER_D)*BASE_DEPTH
    const val RIDGE_Y=2.07f
    fun kind(base:String,upgraded:Boolean)=if(upgraded&&base in scalable)"wide_"+base else base

    private val scalable=setOf("cabin_deck","cabin_walls","cabin_walls_cut","cabin_walls_low","cabin_roof","cabin_roof_worn","cabin_roof_leak","cabin_roof_cut","cabin_bed","cabin_mat")
    private val kinds=setOf("cabin_leaf","cabin_awning","cabin_leaf_bed","cabin_deck","cabin_walls","cabin_walls_cut","cabin_walls_low","cabin_roof","cabin_roof_worn","cabin_roof_leak","cabin_roof_cut","cabin_mat","cabin_bed")
    fun mesh(requested:String):Geometry? {
        val kind=requested.removePrefix("wide_")
        val wide=kind!=requested
        if(kind !in kinds||(wide&&kind !in scalable))return null
        val permanent=kind in scalable
        // Sleeping furniture keeps its scale and anchor as the living space grows.
        val enlarge=permanent&&kind !in setOf("cabin_bed","cabin_mat")
        val b=Builder(if(enlarge)widthScale(wide) else if(wide)UPGRADED_WIDTH else 1f,if(enlarge)BASE_DEPTH else 1f)
        with(b){
            fun corner(x:Float,z:Float,h:Float=1.48f)=box(x,FLOOR_TOP,z,.10f,h,.105f,0x6a4c3d)
            when(kind){
                "cabin_leaf"->{
                    for(x in listOf(-1.10f,1.10f)){
                        corner(x,1.07f,1.33f);corner(x,-.98f,1.07f)
                    }
                    for(i in -5..5){
                        val leaf=if(i%3==0)0x789b66 else if(i%3==1)0x638760 else 0x567854
                        roofStrip(i*.215f,.228f,1.44f,1.13f,1.23f,-1.14f,leaf)
                    }
                }
                "cabin_awning"->{
                    for(x in listOf(-1.10f,1.10f)){
                        corner(x,1.00f,1.38f);corner(x,-.95f,1.06f)
                        box(x,.95f,-.93f,.094f,.19f,.08f,0x9d744f)
                    }
                    for(i in -5..5){
                        roofStrip(i*.217f,.233f,1.51f,1.14f,1.22f,-1.12f,wood(i))
                    }
                    for(i in -4..4)box(i*.242f,.05f,-.97f,.19f,.69f,.09f,wood(i+2))
                }
                "cabin_leaf_bed"->{
                    // Attach at the resident's root; their recline extends toward local -Z.
                    for(i in 0..6)for(side in listOf(-1f,1f)){
                        val z=.10f-i*.20f
                        box(side*(.21f+.029f*(i%2)),.002f,z,.47f,LEAF_TOP-.002f,.25f,
                            if((i+side.toInt())%2==0)0x718c59 else 0x8a9c5d)
                    }
                }
                "cabin_deck"->{
                    for(i in -5..5)box(i*.231f,0f,0f,.231f,FLOOR_TOP,2.51f,wood(i))
                    box(0f,0f,1.32f,1.15f,.024f,.22f,0x8d745e)
                }
                "cabin_walls","cabin_walls_cut","cabin_walls_low"->{
                    val low=kind.endsWith("_low")
                    val cut=kind.endsWith("_cut")||low
                    for(x in listOf(-ORIGINAL_WALL_X,ORIGINAL_WALL_X)){
                        if(!low)corner(x,-1.09f)
                        if(!cut)corner(x,1.17f)
                        for(i in 0..8){
                            val y=FLOOR_TOP+i*.159f
                            if(x<0f&&(!low||i==0))box(0f,y,-1.09f,2.46f,.154f,.09f,wood(i))
                            if(i==0||!low&&(i<2||!cut)){
                                box(x,y,0f,.086f,.154f,2.24f,wood(i+2))
                            }
                            if(!cut){
                                // Front is split to preserve an open, full-height entrance.
                                box(x*.74f,y,1.17f,.665f,.154f,.087f,wood(i+1))
                            }
                        }
                    }
                    if(!cut)for(x in listOf(-.63f,.63f))corner(x,1.17f)
                    // Upper lintel belongs to the full view only.
                    if(!cut)box(0f,1.45f,1.17f,2.52f,.09f,.13f,0x725244)
                }
                "cabin_roof","cabin_roof_worn","cabin_roof_leak","cabin_roof_cut"->{
                    for(i in 0..8){
                        val z=1.39f-i*.335f
                        val c=if(kind!="cabin_roof"&&i in 2..4)0x594c43 else if(i%2==0)0x775747 else 0x89634d
                        for(side in listOf(-1f,1f)){
                            if((kind=="cabin_roof_leak"&&side>0f&&i==3)||(kind=="cabin_roof_cut"&&side>0f))continue
                            val a=floatArrayOf(0f,2.00f,z)
                            val d=floatArrayOf(0f,2.00f,z-.35f)
                            val e=floatArrayOf(1.44f*side,1.54f,z-.35f)
                            val f=floatArrayOf(1.44f*side,1.54f,z)
                            if(side==1f)quad(f,e,d,a,c) else quad(a,d,e,f,c)
                        }
                    }
                    box(0f,1.99f,0f,.10f,.08f,2.85f,0x644638)
                }
                "cabin_mat","cabin_bed"->{
                    val bed=kind=="cabin_bed"
                    // Floor/bed coordinates are shared; bottom and pillow stay away from the actor's sides.
                    val z=.14f
                    if(bed)box(0f,FLOOR_TOP,z,1.10f,.049f,1.69f,0x8f674c)
                    val bottom=if(bed).114f else .012f
                    val top=if(bed)BED_TOP else MAT_TOP
                    box(0f,bottom,z,1.03f,top-bottom,1.64f,if(bed)0xb6a48a else 0x91a66e)
                    for(x in listOf(-.45f,.45f))box(x,top-.008f,z,.042f,.008f,1.58f,if(bed)0xd1c3a6 else 0xb4bc87)
                    if(bed)box(0f,top,-.52f,.72f,.038f,.22f,0xd0baa3)
                }
            }
        }
        return b.geometry()
    }

    private fun wood(i:Int)=when(Math.floorMod(i,4)){0->0xa77c56;1->0xb88d65;2->0xad8055;else->0xba996f}
    private class Builder(private val widthScale:Float,private val depthScale:Float) {
        private val pos=ArrayList<Float>()
        private val col=ArrayList<Int>()
        private fun tri(a:FloatArray,b:FloatArray,c:FloatArray,k:Int){
            for(v in arrayOf(a,b,c)){pos.add(v[0]*widthScale);pos.add(v[1]);pos.add(v[2]*depthScale)}
            col.add(k or 0xff000000.toInt())
        }
        fun quad(a:FloatArray,b:FloatArray,c:FloatArray,d:FloatArray,k:Int){
            tri(a,b,c,k);tri(a,c,d,k)
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,k:Int){
            val v=Array(8){i->floatArrayOf(x+if(i and 1==0)-w/2f else w/2f,y+if(i and 2==0)0f else h,z+if(i and 4==0)-d/2f else d/2f)}
            for(f in FACE)quad(v[f[0]],v[f[1]],v[f[2]],v[f[3]],k)
        }
        fun roofStrip(x:Float,w:Float,foreY:Float,backY:Float,fore:Float,back:Float,color:Int){
            val a=floatArrayOf(x-w/2,foreY,fore);val b=floatArrayOf(x+w/2,foreY,fore)
            val c=floatArrayOf(x+w/2,backY,back);val d=floatArrayOf(x-w/2,backY,back)
            quad(a,b,c,d,color);quad(d,c,b,a,color)
        }
        fun geometry()=Geometry(pos.toFloatArray(),col.toIntArray())
        companion object {
            private val FACE=arrayOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3))
        }
    }
}
