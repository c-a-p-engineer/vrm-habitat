package io.github.capengineer.vrmhabitat
import kotlin.math.*

object RoomMeshes{
    /** Top of the thin rug in room-local units; used for grounded actors and toys. */
    fun rugHeight(theme:RoomTheme,x:Float,depth:Float):Float{
        val z=abs(depth-6.1f)
        return if(theme==RoomTheme.ROSE){
            if(abs(x)>.86f||z>1.41f)0f
            else if(abs(x)<=.775f&&z<=1.31f).036f else .026f
        }else{
            val radial=(x/.94f)*(x/.94f)+(z/1.48f)*(z/1.48f)
            if(radial>=1f)0f else .015f+.013f*sqrt(1f-radial)
        }
    }

    private data class Vertex(val p:FloatArray,val n:FloatArray)
    private class Builder{
        val xyz=ArrayList<Float>();val colors=ArrayList<Int>();val normals=ArrayList<Float>()
        fun unit(p:FloatArray):FloatArray {
            val length=sqrt(p.sumOf{(it*it).toDouble()}).toFloat().coerceAtLeast(1e-10f)
            return FloatArray(3){p[it]/length}
        }
        fun face(a:Vertex,b:Vertex,d:Vertex,color:Int){
            for(v in listOf(a,b,d)){for(q in v.p)xyz.add(q);for(q in v.n)normals.add(q)}
            colors.add(color or 0xff000000.toInt())
        }
        fun tri(a:FloatArray,b:FloatArray,d:FloatArray,color:Int){
            val u=FloatArray(3){b[it]-a[it]};val v=FloatArray(3){d[it]-a[it]}
            val normal=unit(floatArrayOf(u[1]*v[2]-u[2]*v[1],u[2]*v[0]-u[0]*v[2],u[0]*v[1]-u[1]*v[0]))
            face(Vertex(a,normal),Vertex(b,normal),Vertex(d,normal),color)
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,c:Int){
            val v=Array(8){i->floatArrayOf(x+if((i and 1)==0)-w/2 else w/2,y+if((i and 2)==0)0f else h,z+if((i and 4)==0)-d/2 else d/2)}
            val faces=arrayOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3))
            for(f in faces){tri(v[f[0]],v[f[1]],v[f[2]],c);tri(v[f[0]],v[f[2]],v[f[3]],c)}
        }
        fun sphere(x:Float,y:Float,z:Float,rx:Float,ry:Float,rz:Float,c:Int,stripe:Int=c){
            fun p(i:Int,j:Int):Vertex{
                val a=i*PI.toFloat()/10f;val b=(j%16)*2f*PI.toFloat()/16f
                val sx=if(i%10==0)0f else sin(a)*cos(b)
                val sy=cos(a);val sz=if(i%10==0)0f else sin(a)*sin(b)
                return Vertex(floatArrayOf(x+rx*sx,y+ry*sy,z+rz*sz),unit(floatArrayOf(sx/rx,sy/ry,sz/rz)))
            }
            val rows=Array(11){i->Array(16){j->p(i,j)}}
            for(i in 0 until 10)for(j in 0 until 16){
                val k=(j+1)%16;val col=if(j%4==0)stripe else c
                if(i!=0)face(rows[i][j],rows[i][k],rows[i+1][j],col)
                if(i!=9)face(rows[i][k],rows[i+1][k],rows[i+1][j],col)
            }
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
        // Project each face grid onto a rounded cuboid. The middle quads remain planar;
        // only the strip at each edge is subdivided. Normals are continuous at seams.
        fun rounded(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,radius:Float,c:Int){
            val half=floatArrayOf(w/2f,h/2f,d/2f)
            val r=min(radius,half.min()*.90f)
            val center=floatArrayOf(x,y+half[1],z)
            val core=FloatArray(3){half[it]-r}
            fun axisSamples(axis:Int)=if(r<.045f)
                floatArrayOf(-half[axis],-core[axis],core[axis],half[axis])
            else floatArrayOf(-half[axis],-half[axis]+r*.38f,-core[axis],core[axis],half[axis]-r*.38f,half[axis])
            for(axis in 0..2)for(side in listOf(-1f,1f)){
                val ua=(axis+1)%3;val va=(axis+2)%3
                val u=axisSamples(ua);val v=axisSamples(va)
                val grid=Array(u.size){i->Array(v.size){j->
                    val p=FloatArray(3);p[axis]=side*half[axis];p[ua]=u[i];p[va]=v[j]
                    val nearest=FloatArray(3){p[it].coerceIn(-core[it],core[it])}
                    val n=unit(FloatArray(3){p[it]-nearest[it]})
                    Vertex(FloatArray(3){center[it]+nearest[it]+r*n[it]},n)
                }}
                for(i in 0 until u.lastIndex)for(j in 0 until v.lastIndex){
                    val a=grid[i][j];val b=grid[i+1][j];val e=grid[i][j+1];val t=grid[i+1][j+1]
                    if(side>0f){face(a,b,t,c);face(a,t,e,c)}
                    else{face(a,t,b,c);face(a,e,t,c)}
                }
            }
        }
        // Low-poly cloth profile: roll over the mattress edges, soften the front hem
        // and expose an accent band without floating coplanar rectangles.
        fun quilt(x:Float,z:Float,w:Float,d:Float,top:Float,c:Int){
            val across=floatArrayOf(-.53f,-.49f,-.40f,-.20f,0f,.20f,.40f,.49f,.53f)
            val along=floatArrayOf(0f,.06f,.20f,.40f,.60f,.81f,.93f,1f)
            val edge=floatArrayOf(.20f,.08f,.016f,.006f,0f,.006f,.016f,.08f,.20f)
            val low=0xc383a2;val band=0xeeb9c9
            val rows=Array(along.size){j->Array(across.size){i->
                val t=along[j];val u=across[i]
                val sag=if(t>.9f)(t-.9f)*1.2f else 0f
                floatArrayOf(x+u*w,top-edge[i]-sag+sin(i*1.9f+j*.37f)*.013f,z-d*.5f+t*d)
            }}
            for(j in 0 until along.lastIndex)for(i in 0 until across.lastIndex){
                val a=rows[j][i];val b=rows[j][i+1];val e=rows[j+1][i];val t=rows[j+1][i+1]
                val color=when{j==5->band;i==0||i==across.lastIndex-1->low;else->c}
                tri(a,e,b,color);tri(b,e,t,color)
            }
        }
        fun arch(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,c:Int){
            // Filled half-circle crown, stacked above a straight-sided panel.
            val r=w/2f
            box(x,y,z,w,h-r,d,c)
            val cy=y+h-r;val f=z+d/2f;val b=z-d/2f
            for(i in 0 until 14){
                fun p(j:Int,k:Float):FloatArray {
                    val a=PI.toFloat()*j/14f
                    return floatArrayOf(x+r*cos(a),cy+r*sin(a),k)
                }
                val a=p(i,f);val t=p(i+1,f);val e=p(i,b);val q=p(i+1,b)
                tri(floatArrayOf(x,cy,f),a,t,c);tri(floatArrayOf(x,cy,b),q,e,c)
                tri(a,e,t,c);tri(t,e,q,c)
            }
        }
        fun planter(x:Float,y:Float,z:Float,s:Float){
            cylinder(x,y,z,.115f*s,.16f*s,.19f*s,0xd48979)
            cylinder(x,y+.17f*s,z,.168f*s,.170f*s,.038f*s,0xf3ad95)
            cylinder(x,y+.207f*s,z,.148f*s,.148f*s,.007f*s,0x754b4c)
            for(i in 0..4){
                val a=i*PI.toFloat()*2f/5f
                val radius=if(i%2==0).110f else .075f
                sphere(x+cos(a)*radius*s,y+(.30f+i*.037f)*s,z+sin(a)*radius*s,.087f*s,.157f*s,.073f*s,
                    if(i%2==0)0x75a979 else 0x9dc48e)
            }
        }
        fun curtain(x:Float,y:Float,z:Float,h:Float,c:Int){
            // Shallow fabric pleats instead of a tall flat cuboid.
            val strip=Array(13){i->
                val t=i/12f;val fold=sin(t*PI.toFloat()*6f)*.035f
                arrayOf(floatArrayOf(x+(t-.5f)*.31f,y+h,z+fold),
                    floatArrayOf(x+(t-.5f)*.19f,y+h*.37f,z+fold*.55f),
                    floatArrayOf(x+(t-.5f)*.37f,y+.015f*cos(t*2f*PI.toFloat()),z+fold))
            }
            for(i in 0 until strip.lastIndex)for(j in 0..1){
                tri(strip[i][j],strip[i][j+1],strip[i+1][j],c)
                tri(strip[i+1][j],strip[i][j+1],strip[i+1][j+1],c)
            }
            rounded(x,y+h*.37f-.015f,z+.034f,.22f,.038f,.052f,.018f,0xffd9ba)
        }
        fun geometry()=Geometry(xyz.toFloatArray(),colors.toIntArray(),normals=normals.toFloatArray())
    }
    private fun rose():Geometry=Builder().apply{
        box(0f,-.04f,-7.35f,4.4f,.04f,10.1f,0xe2bca5)
        for(i in 0..12)box(-2.1f+i*.35f,.001f,-7.35f,.008f,.003f,10.05f,0xcaa18e)
        box(0f,0f,-12.4f,4.4f,3.8f,.10f,0xf0c6d5)
        for(side in listOf(-1f,1f))box(side*2.2f,0f,-7.55f,.09f,3.8f,9.8f,0xe8aabd)
        rounded(0f,.025f,-12.31f,4.38f,.16f,.085f,.013f,0xe7aebd)
        rounded(0f,.004f,-6.1f,1.72f,.022f,2.82f,.009f,0xb0d1cc)
        rounded(0f,.021f,-6.1f,1.55f,.015f,2.62f,.006f,0xd0ebe5)
        for(x in listOf(-1.72f,-.92f))for(z in listOf(-10.35f,-8.15f))
            cylinder(x,.004f,z,.054f,.072f,.19f,0xa47a78)
        rounded(-1.32f,.135f,-9.25f,1.0f,.22f,2.6f,.073f,0xb98598)
        rounded(-1.32f,.32f,-9.25f,.99f,.23f,2.55f,.095f,0xfff4ea)
        rounded(-1.32f,.345f,-9.25f,1f,.044f,2.55f,.018f,0xf6dedb)
        arch(-1.32f,.13f,-10.57f,1.04f,1.0f,.13f,0xb47c94)
        arch(-1.32f,.34f,-10.48f,.91f,.72f,.10f,0xd99fb4)
        for(i in 0..2){
            val dx=(i-1)*.22f
            sphere(-1.32f+dx,.77f+(1-abs(i-1))*.065f,-10.415f,.024f,.024f,.019f,0xe8b9cb)
        }
        rounded(-1.35f,.495f,-10.24f,.66f,.22f,.60f,.10f,0xfffbf3)
        sphere(-1.67f,.62f,-10.0f,.105f,.10f,.12f,0xeab3bd)
        quilt(-1.32f,-8.93f,.99f,1.91f,.59f,0xd898b1)
        for(x in listOf(.92f,1.71f))for(z in listOf(-8.3f,-9.4f))
            cylinder(x,.004f,z,.042f,.068f,.72f,0xa98270)
        rounded(1.32f,.68f,-8.85f,1.05f,.13f,1.34f,.047f,0xf4d3ac)
        rounded(1.32f,.54f,-8.80f,.87f,.15f,1.1f,.031f,0xd8a591)
        rounded(1.32f,.558f,-8.23f,.65f,.097f,.055f,.024f,0xf1bdba)
        sphere(1.32f,.611f,-8.183f,.05f,.024f,.027f,0xab706e)
        planter(1.62f,.811f,-9.19f,.74f)
        rounded(1.15f,.811f,-8.59f,.26f,.051f,.37f,.019f,0xca99bc)
        rounded(1.15f,.819f,-8.569f,.233f,.030f,.343f,.009f,0xfff3da)
        for(x in listOf(.90f,1.78f))rounded(x,0f,-10.55f,.092f,1.81f,.43f,.025f,0xdfb796)
        rounded(1.34f,.06f,-10.74f,.91f,1.70f,.052f,.018f,0xc99484)
        rounded(1.34f,1.75f,-10.54f,1.00f,.10f,.46f,.030f,0xf2cfaa)
        for(i in 0..2){
            val y=.25f+i*.52f
            rounded(1.34f,y,-10.55f,.91f,.07f,.44f,.015f,0xe5b99b)
            for(j in 0..3){
                val x=1.02f+j*.18f
                val h=.25f+(j%3)*.04f
                rounded(x,y+.07f,-10.50f,.126f,h,.24f,.014f,listOf(0xd39dbb,0x85b6c4,0xf3d490,0xc7b6dd)[j])
                box(x,y+.11f,-10.373f,.082f,.021f,.009f,0xffead8)
            }
        }
        arch(-.20f,1.45f,-12.29f,1.43f,1.45f,.08f,0xfff6e9)
        arch(-.20f,1.56f,-12.22f,1.24f,1.25f,.055f,0xb0daeb)
        box(-.20f,1.56f,-12.178f,.039f,1.19f,.034f,0xfff6e9)
        box(-.20f,2.12f,-12.178f,1.23f,.042f,.034f,0xfff6e9)
        rounded(-.20f,1.41f,-12.17f,1.57f,.089f,.22f,.027f,0xffede1)
        for(x in listOf(-.99f,.59f))curtain(x,1.37f,-12.10f,1.53f,0xce90ab)
        star(.86f,2.28f,-12.26f,.12f,.04f,0xf2be8b)
        star(.98f,2.52f,-12.27f,.075f,.04f,0xeaa2b1)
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
            arch(.03f,1.60f,-12.26f,1.49f,1.47f,.095f,0xfff8ec)
            if(tea){
                arch(.03f,1.69f,-12.18f,1.32f,1.27f,.050f,0xb1dce8)
                box(.03f,2.17f,-12.17f,1.32f,.04f,.02f,0xfff8ec)
                for(i in 0..6){
                    val x=-.57f+i*.20f
                    rounded(x,2.81f,-12.065f,.21f,.16f,.21f,.036f,if(i%2==0)0xf2aaac else 0xfff5df)
                }
                for(z in listOf(-10.19f,-8.53f))for(x in listOf(-1.63f,-.98f))
                    cylinder(x,.004f,z,.048f,.078f,.21f,0xa98971)
                rounded(-1.31f,.16f,-9.35f,.98f,.38f,2.1f,.11f,0x8eb1a0)
                rounded(-1.31f,.44f,-9.45f,.94f,.18f,1.91f,.079f,0xc8dcc3)
                rounded(-1.70f,.27f,-9.35f,.22f,.70f,2.08f,.083f,0x9abdac)
                for(z in listOf(-10.28f,-8.44f))rounded(-1.29f,.40f,z,.97f,.33f,.25f,.093f,0x9abdac)
                rounded(-1.52f,.59f,-9.99f,.34f,.32f,.46f,.115f,0xf3babf)
                rounded(-1.52f,.59f,-9.26f,.35f,.31f,.47f,.10f,0xffecd1)
                cylinder(1.31f,.04f,-8.96f,.37f,.14f,.53f,0xa47865)
                cylinder(1.31f,.56f,-8.96f,.45f,.48f,.025f,0xcba480)
                cylinder(1.31f,.585f,-8.96f,.48f,.46f,.065f,0xffe7b9)
                planter(1.48f,.650f,-9.17f,.67f)
                for(i in 0..1){val x=1.18f+i*.28f;cylinder(x,.66f,-8.92f,.11f,.13f,.025f,0xfff5e9)
                    cylinder(x,.685f,-8.92f,.063f,.086f,.12f,if(i==0)0xf0a9b4 else 0x9dd1c4)
                    cylinder(x,.807f,-8.92f,.066f,.068f,.005f,0xa97d64)
                    sphere(x-.071f,.746f,-8.90f,.036f,.044f,.026f,if(i==0)0xf0a9b4 else 0x9dd1c4)}
            }else{
                arch(.03f,1.69f,-12.18f,1.32f,1.27f,.050f,0x303c66)
                sphere(.32f,2.32f,-12.131f,.21f,.21f,.023f,0xffe5a3)
                for(i in 0..5)star(-.45f+i*.183f,1.86f+(i%3)*.19f,-12.128f,.045f,.02f,0xffefbb)
                arch(-1.31f,.04f,-9.70f,1.02f,1.68f,.63f,0xad94ca)
                arch(-1.31f,.19f,-9.365f,.89f,1.46f,.052f,0x8c73a8)
                for(i in 0..2){
                    val y=.23f+i*.40f
                    rounded(-1.31f,y,-9.41f,.96f,.074f,.46f,.024f,0xcdb4e0)
                    for(j in 0..4){
                        val x=-1.67f+j*.18f
                        val h=.23f+(j%2)*.085f
                        rounded(x,y+.074f,-9.31f,.124f,h,.30f,.014f,listOf(0xf1bdc6,0x85bcc1,0xeac88e,0xb2a2d3,0xda95ac)[j])
                        box(x,y+.115f,-9.154f,.076f,.021f,.010f,0xffeefa)
                    }
                }
                star(-1.31f,1.515f,-9.306f,.085f,.045f,0xffdba5)
                for(x in listOf(.97f,1.66f))for(z in listOf(-9.38f,-8.36f))
                    cylinder(x,.004f,z,.054f,.074f,.20f,0xa47f91)
                rounded(1.31f,.17f,-8.86f,.98f,.25f,1.36f,.09f,0xa897c4)
                rounded(1.31f,.39f,-8.86f,.96f,.17f,1.31f,.077f,0xd4c1e7)
                rounded(1.31f,.45f,-9.40f,.95f,.49f,.29f,.102f,0xb09dc8)
                rounded(1.25f,.50f,-9.21f,.37f,.33f,.24f,.093f,0xe2b5cc)
                star(1.37f,.68f,-9.053f,.16f,.08f,0xffda97)
                cylinder(1.61f,.02f,-10.16f,.17f,.16f,.06f,0xb89483)
                cylinder(1.61f,.08f,-10.16f,.027f,.027f,1.1f,0xb89483)
                cylinder(1.61f,1.13f,-10.16f,.23f,.13f,.30f,0xffdfa7)
                cylinder(1.61f,1.13f,-10.16f,.236f,.226f,.032f,0xe9b48e)
            }
        }.geometry()
    }
    fun toy(kind:ToyKind):Geometry=Builder().apply{
        when(kind){
            ToyKind.BLOCK->{rounded(0f,0f,0f,1f,1f,1f,.13f,0xe9a05d);rounded(0f,.990f,0f,.70f,.015f,.70f,.006f,0xf9c97f);star(0f,.52f,.507f,.235f,.020f,0xfee6ab)}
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
                sphere(0f,.37f,-.25f,.25f,.18f,.20f,0xffcc64)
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
                rounded(0f,0f,0f,.82f,.65f,.82f,.064f,0xb6abed);rounded(0f,.645f,0f,.88f,.139f,.88f,.049f,0xd0bef6)
                box(0f,.002f,.416f,.125f,.77f,.012f,0xffdad2)
                box(0f,.778f,0f,.125f,.012f,.88f,0xffe0d7);box(0f,.778f,0f,.88f,.012f,.125f,0xffe0d7)
                for(s in listOf(-1f,1f))sphere(s*.16f,.84f,0f,.17f,.075f,.07f,0xf1a7b4)
                sphere(0f,.85f,0f,.077f,.063f,.068f,0xffc5c9)
            }
            ToyKind.IMPORTED->box(0f,0f,0f,.8f,.8f,.8f,0xb6a6d9)
        }
    }.geometry()
}
