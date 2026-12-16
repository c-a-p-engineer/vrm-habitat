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
        fun cylinder(x:Float,y:Float,z:Float,base:Float,top:Float,h:Float,c:Int){
            fun p(r:Float,k:Int,up:Float):FloatArray{val a=k*2f*PI.toFloat()/16f;return floatArrayOf(x+r*cos(a),y+up,z+r*sin(a))}
            for(i in 0 until 16){val a=p(base,i,0f);val b=p(base,i+1,0f);val d=p(top,i,h);val e=p(top,i+1,h)
                tri(a,b,d,c);tri(b,e,d,c);tri(floatArrayOf(x,y+h,z),d,e,c);tri(floatArrayOf(x,y,z),b,a,c)}
        }
        fun star(x:Float,y:Float,z:Float,r:Float,thickness:Float,c:Int){
            fun p(i:Int,d:Float):FloatArray{val a=PI.toFloat()/2f+i*PI.toFloat()/5f;val aR=if(i%2==0)r else r*.52f;return floatArrayOf(x+cos(a)*aR,y+sin(a)*aR,d)}
            val front=z+thickness/2f;val back=z-thickness/2f
            for(i in 0 until 10){val a=p(i,front);val b=p(i+1,front);val d=p(i,back);val e=p(i+1,back)
                tri(floatArrayOf(x,y,front),a,b,c);tri(floatArrayOf(x,y,back),e,d,c);tri(a,d,b,c);tri(b,d,e,c)}
        }
        fun geometry()=Geometry(xyz.toFloatArray(),colors.toIntArray())
    }
    private fun rose():Geometry=Builder().apply{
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
    fun room(theme:RoomTheme=RoomTheme.ROSE):Geometry{
        if(theme==RoomTheme.ROSE)return rose()
        val tea=theme==RoomTheme.MINT
        return Builder().apply{
            val wall=if(tea)0xdaf1e4 else 0xdedbfa; val trim=if(tea)0x8abdb1 else 0x9b8dc8
            val carpet=if(tea)0xf5d49a else 0xc6bcef
            box(0f,-.04f,-7.35f,4.4f,.04f,10.1f,if(tea)0xf1d5ad else 0xc9aec2)
            for(i in 0..12)box(-2.1f+i*.35f,.001f,-7.35f,.008f,.003f,10.05f,if(tea)0xd3ae89 else 0xb396ae)
            box(0f,0f,-12.4f,4.4f,3.8f,.10f,wall)
            for(side in listOf(-1f,1f))box(side*2.2f,0f,-7.55f,.09f,3.8f,9.8f,trim)
            box(0f,.08f,-12.32f,4.4f,.17f,.06f,trim)
            sphere(0f,.015f,-6.1f,.94f,.013f,1.48f,carpet)
            box(.03f,1.60f,-12.27f,1.49f,1.24f,.06f,0xfff8ec)
            if(tea){
                box(.03f,1.69f,-12.22f,1.32f,1.04f,.035f,0xb1dce8)
                box(.03f,2.17f,-12.17f,1.32f,.04f,.02f,0xfff8ec)
                for(i in 0..6)box(-.59f+i*.20f,2.65f,-12.04f,.21f,.18f,.21f,if(i%2==0)0xf2aaac else 0xfff5df)
                box(-1.31f,.02f,-9.35f,.98f,.54f,2.1f,0xa9b8a2)
                box(-1.31f,.54f,-9.35f,1.0f,.10f,2.13f,0xffede4)
                box(-1.31f,.58f,-10.31f,.99f,.40f,.16f,0xf1b3b3)
                cylinder(1.31f,.04f,-8.96f,.37f,.14f,.53f,0xa47865)
                cylinder(1.31f,.57f,-8.96f,.48f,.48f,.09f,0xffe7b9)
                for(i in 0..1){val x=1.18f+i*.28f;cylinder(x,.66f,-8.92f,.11f,.13f,.025f,0xfff5e9)
                    cylinder(x,.685f,-8.92f,.063f,.086f,.12f,if(i==0)0xf0a9b4 else 0x9dd1c4)
                    cylinder(x,.807f,-8.92f,.066f,.068f,.005f,0xa97d64)}
            }else{
                box(.03f,1.69f,-12.22f,1.32f,1.04f,.035f,0x303c66)
                sphere(.32f,2.32f,-12.16f,.21f,.21f,.025f,0xffe5a3)
                for(i in 0..5)star(-.45f+i*.183f,1.86f+(i%3)*.19f,-12.13f,.045f,.02f,0xffefbb)
                box(-1.31f,0f,-9.70f,1.02f,1.64f,.64f,0xbda5d5)
                for(i in 0..2){val y=.23f+i*.47f;box(-1.31f,y,-9.30f,.96f,.07f,.45f,0xd4bde7)
                    for(j in 0..4)box(-1.69f+j*.17f,y+.07f,-9.23f,.116f,.26f+(j%2)*.09f,.27f,listOf(0xf1bdc6,0x85bcc1,0xeac88e,0xb2a2d3,0xda95ac)[j])}
                box(1.31f,.02f,-8.86f,.98f,.40f,1.36f,0xa897c4)
                box(1.31f,.42f,-8.86f,.94f,.12f,1.3f,0xc4b2dd)
                box(1.31f,.48f,-9.44f,.95f,.47f,.15f,0xb09dc8)
                star(1.37f,.70f,-9.26f,.16f,.08f,0xffda97)
                cylinder(1.61f,.02f,-10.16f,.17f,.16f,.06f,0xb89483)
                cylinder(1.61f,.08f,-10.16f,.027f,.027f,1.1f,0xb89483)
                cylinder(1.61f,1.13f,-10.16f,.23f,.13f,.30f,0xffdfa7)
            }
        }.geometry()
    }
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
            ToyKind.CUPCAKE->{
                cylinder(0f,0f,0f,.34f,.43f,.38f,0xc88471)
                for(i in 0 until 12){val a=i*2f*PI.toFloat()/12f;box(cos(a)*.365f,.07f,sin(a)*.365f,.036f,.26f,.036f,0xe6ad88)}
                sphere(0f,.44f,0f,.45f,.22f,.45f,0xffbad0);sphere(0f,.62f,0f,.34f,.16f,.34f,0xffd3e3)
                sphere(0f,.75f,0f,.20f,.11f,.20f,0xffe7f1);sphere(0f,.88f,0f,.09f,.085f,.09f,0xe8708b)
            }
            ToyKind.DUCK->{
                sphere(0f,.29f,0f,.38f,.28f,.32f,0xffd471)
                sphere(0f,.60f,.15f,.27f,.27f,.24f,0xffe69d)
                sphere(0f,.51f,.397f,.17f,.08f,.13f,0xf7a780)
                for(s in listOf(-1f,1f)){
                    sphere(s*.29f,.31f,-.04f,.135f,.15f,.22f,0xf8b862)
                    sphere(s*.11f,.64f,.36f,.026f,.037f,.023f,0x382d46)
                }
            }
            ToyKind.STAR->{
                star(0f,.43f,0f,.46f,.21f,0xf7c975)
                for(s in listOf(-1f,1f)){sphere(s*.12f,.49f,.111f,.025f,.035f,.017f,0x523f52);sphere(s*.18f,.41f,.111f,.04f,.022f,.016f,0xfda3a7)}
                sphere(0f,.397f,.113f,.031f,.018f,.016f,0x63434f)
            }
            ToyKind.GIFT->{
                box(0f,0f,0f,.82f,.65f,.82f,0xb6abed);box(0f,.65f,0f,.88f,.13f,.88f,0xd0bef6)
                box(0f,.002f,.416f,.125f,.77f,.012f,0xffdad2)
                box(0f,.778f,0f,.125f,.012f,.88f,0xffe0d7);box(0f,.778f,0f,.88f,.012f,.125f,0xffe0d7)
                for(s in listOf(-1f,1f))sphere(s*.16f,.84f,0f,.17f,.075f,.07f,0xf1a7b4)
                sphere(0f,.85f,0f,.077f,.063f,.068f,0xffc5c9)
            }
            ToyKind.IMPORTED->box(0f,0f,0f,.8f,.8f,.8f,0xb6a6d9)
        }
    }.geometry()
}
