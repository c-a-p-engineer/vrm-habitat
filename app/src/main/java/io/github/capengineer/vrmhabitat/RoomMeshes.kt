package io.github.capengineer.vrmhabitat
import kotlin.math.*

object RoomMeshes{
    private class Builder{
        val xyz=ArrayList<Float>();val colors=ArrayList<Int>()
        fun tri(a:FloatArray,b:FloatArray,c:FloatArray,color:Int){for(p in listOf(a,b,c))for(v in p)xyz.add(v);colors.add(color or 0xff000000.toInt())}
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,c:Int){
            val v=Array(8){i->floatArrayOf(x+if((i and 1)==0)-w/2 else w/2,y+if((i and 2)==0)0f else h,z+if((i and 4)==0)-d/2 else d/2)}
            val faces=arrayOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3))
            for(f in faces){tri(v[f[0]],v[f[1]],v[f[2]],c);tri(v[f[0]],v[f[2]],v[f[3]],c)}
        }
        fun sphere(x:Float,y:Float,z:Float,rx:Float,ry:Float,rz:Float,c:Int,stripe:Int=c){
            fun p(i:Int,j:Int):FloatArray{val a=i*PI.toFloat()/10f;val b=j*2f*PI.toFloat()/16f;return floatArrayOf(x+rx*sin(a)*cos(b),y+ry*cos(a),z+rz*sin(a)*sin(b))}
            for(i in 0 until 10)for(j in 0 until 16){val col=if(j%4==0)stripe else c;if(i!=0)tri(p(i,j),p(i+1,j),p(i,j+1),col);if(i!=9)tri(p(i,j+1),p(i+1,j),p(i+1,j+1),col)}
        }
        fun geometry()=Geometry(xyz.toFloatArray(),colors.toIntArray())
    }
    fun room():Geometry=Builder().apply{
        box(0f,-.04f,-7.35f,4.4f,.04f,10.1f,0xe2bca5)
        for(i in 0..12)box(-2.1f+i*.35f,.001f,-7.35f,.008f,.003f,10.05f,0xcaa18e)
        box(0f,0f,-12.4f,4.4f,3.8f,.10f,0xf0c6d5)
        box(-2.2f,0f,-7.55f,.09f,3.8f,9.8f,0xe8aabd);box(2.2f,0f,-7.55f,.09f,3.8f,9.8f,0xe8aabd)
        box(0f,.002f,-6.1f,1.7f,.012f,2.8f,0xbadad5);box(0f,.016f,-6.1f,1.55f,.005f,2.62f,0xcbe6e1)
        box(-1.32f,.04f,-9.25f,1.0f,.28f,2.6f,0xa68192);box(-1.32f,.32f,-9.25f,.98f,.19f,2.55f,0xfff0e5)
        box(-1.32f,.51f,-8.9f,.98f,.08f,1.85f,0xc68eb5);box(-1.32f,.51f,-10.25f,.70f,.14f,.52f,0xfff9f1)
        box(-1.32f,.04f,-10.62f,1.04f,.91f,.12f,0xbd8d9c)
        for(x in listOf(.92f,1.71f))for(z in listOf(-8.3f,-9.4f))box(x,0f,z,.08f,.72f,.10f,0xa98270)
        box(1.32f,.71f,-8.85f,1.05f,.09f,1.35f,0xf5d3ad);box(1.34f,0f,-10.55f,.95f,1.8f,.42f,0xead4bd)
        for(i in 0..2){box(1.34f,.25f+i*.52f,-10.26f,.90f,.07f,.36f,0xb78d82)
            for(j in 0..3)box(.99f+j*.17f,.32f+i*.52f,-10.22f,.11f,.30f,.19f,listOf(0xd39dbb,0x85b6c4,0xf3d490,0xc7b6dd)[j])}
        box(-.20f,1.48f,-12.31f,1.36f,1.35f,.04f,0xfff7f3);box(-.20f,1.57f,-12.27f,1.16f,1.17f,.035f,0xa5d8ef)
        box(-.20f,1.57f,-12.22f,.035f,1.17f,.025f,0xfffaf5);box(-.20f,2.13f,-12.22f,1.16f,.035f,.025f,0xfffaf5)
        box(-.97f,1.48f,-12.17f,.22f,1.5f,.06f,0xd89bc1);box(.57f,1.48f,-12.17f,.22f,1.5f,.06f,0xd89bc1)
    }.geometry()
    fun toy(kind:ToyKind):Geometry=Builder().apply{
        when(kind){
            ToyKind.BLOCK->{box(0f,0f,0f,1f,1f,1f,0xe9a05d);box(0f,.995f,0f,.78f,.006f,.78f,0xf9c97f)}
            ToyKind.BALL->sphere(0f,.5f,0f,.5f,.5f,.5f,0x78c9e2,0xffdfa0)
            ToyKind.PLUSH->{
                sphere(0f,.32f,0f,.27f,.30f,.22f,0xd7a17a);sphere(0f,.69f,0f,.32f,.28f,.24f,0xe7b991)
                for(s in listOf(-1f,1f)){sphere(s*.25f,.90f,0f,.13f,.13f,.09f,0xd7a17a);sphere(s*.29f,.32f,0f,.13f,.20f,.12f,0xe7b991)
                    sphere(s*.15f,.13f,.09f,.15f,.13f,.18f,0xd7a17a);sphere(s*.11f,.73f,.21f,.035f,.04f,.025f,0x503d43)}
                sphere(0f,.64f,.22f,.09f,.07f,.06f,0xffe5c8);sphere(0f,.68f,.27f,.035f,.025f,.02f,0x77525a)
            }
            ToyKind.IMPORTED->box(0f,0f,0f,.8f,.8f,.8f,0xb6a6d9)
        }
    }.geometry()
}
