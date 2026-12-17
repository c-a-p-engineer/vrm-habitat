package io.github.capengineer.vrmhabitat

/** Small built-in props; triangles can be drawn by the same world-look pipeline. */
internal object IslandExtras {
    private class Mesh {
        val x=mutableListOf<Float>();val colors=mutableListOf<Int>();val em=mutableListOf<Int>()
        fun box(cx:Float,y:Float,cz:Float,w:Float,h:Float,d:Float,c:Int,glow:Int=0) {
            fun vertex(i:Int)=floatArrayOf(cx+(if(i and 1==0)-w else w)*.5f,y+(if(i and 2==0)0f else h),cz+(if(i and 4==0)-d else d)*.5f)
            for(f in arrayOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3))){
                for(i in intArrayOf(f[0],f[1],f[2],f[0],f[2],f[3]))for(v in vertex(i))x.add(v)
                repeat(2){colors.add(c or 0xff000000.toInt());em.add(glow)}
            }
        }
        fun done()=Geometry(x.toFloatArray(),colors.toIntArray(),emissive=em.toIntArray())
    }
    fun mesh(k:String):Geometry? {
        if(k=="island_crystal"||k=="cave_token")return IslandCave.keepsake()
        if(k=="perched_bird")return CppLife.bird().let{it.copy(xyz=it.xyz.mapIndexed{i,v-> if(i%3==1)v+.91f else v}.toFloatArray())}
        val m=Mesh()
        when(k){
            "island_lantern"->{
                m.box(0f,0f,0f,.29f,.09f,.29f,0x60443f)
                m.box(0f,.09f,0f,.23f,.22f,.23f,0xffbc79,0x925b2c)
                m.box(0f,.31f,0f,.30f,.06f,.30f,0x614544)
                for(i in listOf(-1,1))for(j in listOf(-1,1))m.box(i*.111f,.08f,j*.111f,.035f,.25f,.035f,0x7b5248)
            }
            "pasture"->{
                for(i in -2..2)m.box(i*.36f,0f,-.25f,.075f,.36f,.079f,0xbd977b)
                m.box(0f,.15f,-.25f,1.56f,.067f,.07f,0xdfb58f)
                m.box(0f,.287f,-.25f,1.56f,.065f,.07f,0xe2bd9a)
            }
            "island_pot"->{
                m.box(0f,0f,0f,.44f,.085f,.39f,0xa29b87)
                m.box(0f,.085f,0f,.35f,.24f,.29f,0xc17667)
                m.box(0f,.32f,0f,.40f,.06f,.32f,0xe5a88c)
                m.box(0f,.38f,0f,.11f,.065f,.075f,0xd3ae74)
            }
            "rain_drop"->m.box(0f,.31f,0f,.026f,.093f,.026f,0xa6d9e3,0x204047)
            "aim_star"->m.box(0f,.48f,0f,.078f,.079f,.078f,0xf7cf83,0x674d21)
            else->return null
        }
        return m.done()
    }
}
