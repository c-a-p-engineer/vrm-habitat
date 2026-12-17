package io.github.capengineer.vrmhabitat

import kotlin.math.*

/** Original small props. The avatar's local +Z is the side nearest the visitor. */
internal object ActivityMeshes {
    fun book(): Geometry = Builder().apply {
        // Linen cover, raised spine, ivory page edges and a tiny cloth bookmark.
        val cover=roundedRect(.205f,.133f,.025f)
        shell(cover,-.044f,.004f,.94f,0x925c7a,0xbd819a,0xb7758f)
        box(0f,-.024f,0f,.040f,.030f,.269f,0xc3869d)
        box(.05f,-.011f,.125f,.018f,.005f,.063f,0xd88796)
        for(side in listOf(-1f,1f)){
            val pageEdge=if(side<0f)0xe5cda7 else 0xf0d8ae
            box(side*.101f,-.004f,0f,.185f,.022f,.236f,pageEdge)
            for(i in 0..2)box(side*.101f,-.008f+i*.006f,.119f,.178f,.0020f,.003f,0xf8e5c4)
            val grid=Array(6){i->Array(6){j->bookPage(side,i/5f,(j/5f-.5f)*.23f)}}
            for(i in 0..4)for(j in 0..4){
                val a=grid[i][j];val b=grid[i+1][j];val c=grid[i][j+1];val d=grid[i+1][j+1]
                if(side>0f){tri(a,c,b,0xfff1d1);tri(b,c,d,0xfff1d1)}
                else{tri(a,b,c,0xffecd0);tri(b,d,c,0xffecd0)}
            }
            if(side>0f)for(i in 0..4){
                val z=-.071f+i*.028f
                val end=if(i==4).66f else .82f
                pageStripe(side,.21f,end,z,.0036f,0xc6a789)
            }else{
                // One illustrated page, one text page. Geometry is colored, not external art.
                val z=.013f
                pageStripe(side,.31f,.72f,z+.045f,.009f,0xdb9a84)
                pageStripe(side,.38f,.64f,z+.067f,.015f,0xf0ba9d)
                pageStripe(side,.486f,.536f,z-.007f,.031f,0x91a676)
                pageStripe(side,.27f,.53f,z+.003f,.009f,0xaabd8a)
                pageStripe(side,.53f,.75f,z-.014f,.010f,0xa1b583)
                for(i in 0..4){
                    val a=i*2f*PI.toFloat()/5
                    flatDisc(-.109f+.016f*cos(a),.026f,z-.046f+.015f*sin(a),.010f,0xe7a6af)
                }
                flatDisc(-.109f,.027f,z-.046f,.007f,0xeac587)
            }
        }
        box(0f,.008f,0f,.015f,.010f,.219f,0xdebf9d)
    }.build()

    fun page(): Geometry = Builder().apply {
        // The turning page hinges around x=0. The cream reverse is also visible mid-turn.
        val s=roundedRect(.086f,.116f,.010f).map{Pair(it.first-.090f,it.second)}
        shell(s,.0008f,.0054f,.99f,0xf5deb7,0xfff2d7,0xf1d5af)
        for(i in 0..4)box(-.094f,.006f,-.066f+i*.029f,if(i==4).081f else .112f,.0018f,.0036f,0xc1a17e)
    }.build()

    fun controller(): Geometry = Builder().apply {
        val base=listOf(-.161f to .044f,-.145f to .101f,-.121f to .122f,-.086f to .124f,-.063f to .107f,
            -.048f to .077f,.048f to .077f,.063f to .107f,.086f to .124f,.121f to .122f,.145f to .101f,.161f to .044f,
            .162f to -.010f,.150f to -.049f,.122f to -.071f,.084f to -.078f,-.084f to -.078f,-.122f to -.071f,
            -.150f to -.049f,-.162f to -.010f)
        // Single bevelled palm shell: soft handles with a familiar waist, no overlapping boxes.
        shell(base,-.035f,.038f,.90f,0x493e5e,0x8f88b3,0x625b7d)
        shell(base.map{Pair(it.first*.93f,it.second*.89f)},.033f,.047f,.94f,0x8781a6,0xb1a9cc,0x9b91b8)
        for(side in listOf(-1f,1f)){
            val x=side*.100f
            shell(roundedRect(.04f,.016f,.010f).map{Pair(it.first+x,it.second-.073f)},-.004f,.018f,.88f,0x514a68,0x786c94,0x6a5f86)
            for(i in 0..3)flatDisc(x+side*.007f*sin(i*.6f),.0478f,.066f+i*.011f,.006f,0xbeb1cf)
        }
        val dpad=0x4f4567
        box(-.083f,.049f,-.006f,.058f,.011f,.017f,dpad)
        box(-.083f,.050f,-.006f,.017f,.011f,.059f,dpad)
        val buttons=listOf(Triple(.087f,-.029f,0xeb92ab),Triple(.113f,-.003f,0x95cddb),
            Triple(.062f,-.003f,0xf6d995),Triple(.087f,.023f,0xa8d6b7))
        for((x,z,color) in buttons)button(x,.047f,z,.0115f,.011f,color)
        for(side in listOf(-1f,1f)){
            button(side*.041f,.048f,.033f,.0145f,.010f,0x71638c)
            flatDisc(side*.041f,.0584f,.033f,.009f,0xc7b8d9)
        }
        button(0f,.047f,-.010f,.008f,.006f,0x8f809e)
        flatDisc(0f,.0535f,-.010f,.0038f,0xf9dedb)
    }.build()

    private fun roundedRect(w:Float,d:Float,r:Float):List<Pair<Float,Float>> =
        List(16){i->
            val face=i/4;val angle=(face+i%4/3f)*PI.toFloat()/2f
            val ox=if(face in 1..2)r-w else w-r
            val oz=if(face in 0..1)d-r else r-d
            Pair(ox+r*cos(angle),oz+r*sin(angle))
        }

    private fun bookPage(side:Float,t:Float,z:Float,raise:Float=0f):FloatArray=
        floatArrayOf(side*(.017f+t*.177f),.012f+.0115f*sin(t*PI.toFloat())+.004f*t+raise,z)

    private class Builder {
        private val xyz = ArrayList<Float>()
        private val colors = ArrayList<Int>()
        fun tri(a:FloatArray,b:FloatArray,c:FloatArray,color:Int){
            for(p in listOf(a,b,c))for(v in p)xyz.add(v)
            colors.add(color or 0xff000000.toInt())
        }
        fun pageStripe(side:Float,start:Float,end:Float,z:Float,half:Float,c:Int) {
            val a=bookPage(side,start,z-half,.0015f);val b=bookPage(side,end,z-half,.0015f)
            val d=bookPage(side,start,z+half,.0015f);val e=bookPage(side,end,z+half,.0015f)
            if(side>0){tri(a,d,b,c);tri(b,d,e,c)}else{tri(a,b,d,c);tri(b,e,d,c)}
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,color:Int) {
            val p=Array(8){i->floatArrayOf(x+(if(i and 1 == 0)-w else w)*.5f,
                y+(if(i and 2 == 0)-h else h)*.5f,z+(if(i and 4 == 0)-d else d)*.5f)}
            val faces=intArrayOf(0,2,3,1,4,5,7,6,0,4,6,2,1,3,7,5,0,1,5,4,2,6,7,3)
            for(i in faces.indices step 4){
                val a=faces[i];val b=faces[i+1];val c=faces[i+2];val f=faces[i+3]
                tri(p[a],p[b],p[c],color);tri(p[a],p[c],p[f],color)
            }
        }
        fun shell(outline:List<Pair<Float,Float>>,bottom:Float,top:Float,edgeScale:Float,lower:Int,face:Int,bevel:Int){
            // Sort orientation just once. Positive area is anticlockwise in XZ, so reverse for an up-facing Y normal.
            val orientation=outline.indices.sumOf{i->
                val (x,z)=outline[i];val (nx,nz)=outline[(i+1)%outline.size]
                (x*nz-z*nx).toDouble()
            }
            val ordered=if(orientation>0)outline else outline.reversed()
            val dy=(top-bottom)*.25f
            val meanX=ordered.map{it.first}.average().toFloat()
            val meanZ=ordered.map{it.second}.average().toFloat()
            fun p(i:Int,y:Float,scale:Float):FloatArray{
                val (x,z)=ordered[i%ordered.size]
                return floatArrayOf(meanX+(x-meanX)*scale,y,meanZ+(z-meanZ)*scale)
            }
            for(i in ordered.indices){
                val n=i+1
                val a=p(i,bottom,edgeScale);val b=p(n,bottom,edgeScale)
                val e=p(i,bottom+dy,1f);val f=p(n,bottom+dy,1f)
                val g=p(i,top-dy,1f);val h=p(n,top-dy,1f)
                val j=p(i,top,edgeScale);val k=p(n,top,edgeScale)
                tri(floatArrayOf(meanX,bottom,meanZ),a,b,lower)
                tri(floatArrayOf(meanX,top,meanZ),k,j,face)
                tri(a,e,b,lower);tri(b,e,f,lower)
                tri(e,g,f,bevel);tri(f,g,h,bevel)
                tri(g,j,h,face);tri(h,j,k,face)
            }
        }
        fun button(x:Float,y:Float,z:Float,r:Float,h:Float,c:Int){
            shell(List(12){i->val a=i*2f*PI.toFloat()/12f;Pair(x+r*cos(a),z+r*sin(a))},y,y+h,.83f,c,c,c)
        }
        fun flatDisc(x:Float,y:Float,z:Float,r:Float,color:Int){
            for(i in 0 until 9){
                val a=i*2f*PI.toFloat()/9f;val b=(i+1)*2f*PI.toFloat()/9f
                tri(floatArrayOf(x,y,z),floatArrayOf(x+r*cos(b),y,z+r*sin(b)),floatArrayOf(x+r*cos(a),y,z+r*sin(a)),color)
            }
        }
        fun build()=Geometry(xyz.toFloatArray(),colors.toIntArray())
    }
}
