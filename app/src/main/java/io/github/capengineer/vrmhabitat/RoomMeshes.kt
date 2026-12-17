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
        fun cylinder(x:Float,y:Float,z:Float,base:Float,top:Float,h:Float,c:Int,sides:Int=16){
            fun p(r:Float,k:Int,up:Float):FloatArray{val a=k*2f*PI.toFloat()/sides;return floatArrayOf(x+r*cos(a),y+up,z+r*sin(a))}
            for(i in 0 until sides){val a=p(base,i,0f);val b=p(base,i+1,0f);val d=p(top,i,h);val e=p(top,i+1,h)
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
        fun oval(x:Float,y:Float,z:Float,rx:Float,ry:Float,rz:Float,c:Int,rings:Int=6,sides:Int=10){
            fun p(i:Int,j:Int):Vertex{
                val theta=PI.toFloat()*i/rings
                val phi=2f*PI.toFloat()*(j%sides)/sides
                val a=if(i==0||i==rings)0f else sin(theta)
                val ax=a*cos(phi);val ay=cos(theta);val az=a*sin(phi)
                return Vertex(floatArrayOf(x+rx*ax,y+ry*ay,z+rz*az),unit(floatArrayOf(ax/rx,ay/ry,az/rz)))
            }
            val grid=Array(rings+1){i->Array(sides){j->p(i,j)}}
            for(i in 0 until rings)for(j in 0 until sides){
                val k=(j+1)%sides
                if(i!=0)face(grid[i][j],grid[i][k],grid[i+1][j],c)
                if(i!=rings-1)face(grid[i][k],grid[i+1][k],grid[i+1][j],c)
            }
        }
        // Revolved ceramic with no added collision footprint. A zero-radius ring is a cap.
        fun ceramic(x:Float,y:Float,z:Float,profile:Array<Pair<Float,Float>>,paint:IntArray,sides:Int=14,flute:Float=0f){
            fun p(i:Int,j:Int):Vertex{
                val a=(j%sides)*2f*PI.toFloat()/sides
                val (r,h)=profile[i]
                val before=profile[max(0,i-1)];val after=profile[min(profile.lastIndex,i+1)]
                val dy=after.second-before.second;val dr=after.first-before.first
                val radius=r*(if(j%2==0)1f else 1f-flute)
                val n=unit(floatArrayOf(dy*cos(a),-dr,dy*sin(a)))
                return Vertex(floatArrayOf(x+radius*cos(a),y+h,z+radius*sin(a)),n)
            }
            val grid=Array(profile.size){i->Array(sides){j->p(i,j)}}
            for(i in 0 until profile.lastIndex)for(j in 0 until sides){
                val k=(j+1)%sides;val c=paint[i]
                if(profile[i+1].first>0f)face(grid[i][j],grid[i+1][j],grid[i+1][k],c)
                if(profile[i].first>0f)face(grid[i][j],grid[i+1][k],grid[i][k],c)
            }
        }
        fun stripeBall(){
            val colors=intArrayOf(0x90d8e4,0xaab4e4,0xffc2c8,0xffdc8e,0x9bdac8,0x9fbfe9)
            val steps=colors.size*6;val rings=12
            fun p(i:Int,j:Int):Vertex{
                val lat=i*PI.toFloat()/rings
                val lng=(j%steps)*2f*PI.toFloat()/steps
                val r=if(i==0||i==rings)0f else sin(lat)
                val n=floatArrayOf(r*cos(lng),cos(lat),r*sin(lng))
                return Vertex(floatArrayOf(.5f*n[0],.5f+.5f*n[1],.5f*n[2]),n)
            }
            val rows=Array(rings+1){i->Array(steps){j->p(i,j)}}
            for(i in 0 until rings)for(j in 0 until steps){
                val k=(j+1)%steps
                val tint=if(i==0||i==rings-1||j%6==0)0xffedcd else colors[j/6]
                if(i!=0)face(rows[i][j],rows[i][k],rows[i+1][j],tint)
                if(i!=rings-1)face(rows[i][k],rows[i+1][k],rows[i+1][j],tint)
            }
        }
        fun puffStar(x:Float,y:Float,z:Float,r:Float,main:Int,seam:Int){
            fun p(i:Int,s:Float,depth:Float):FloatArray{
                val a=PI.toFloat()/2f+(i%10)*PI.toFloat()/5f
                val arm=if(i%2==0)r else r*.54f
                return floatArrayOf(x+cos(a)*arm*s,y+sin(a)*arm*s,z+depth)
            }
            for(i in 0 until 10){
                val a=p(i,1f,0f);val b=p(i+1,1f,0f)
                val af=p(i,.91f,r*.12f);val bf=p(i+1,.91f,r*.12f)
                val ab=p(i,.90f,-r*.12f);val bb=p(i+1,.90f,-r*.12f)
                tri(a,b,af,seam);tri(af,b,bf,seam)
                tri(b,a,ab,seam);tri(b,ab,bb,seam)
                tri(af,bf,floatArrayOf(x,y,z+r*.25f),main)
                tri(bb,ab,floatArrayOf(x,y,z-r*.23f),main)
            }
        }
        fun paw(x:Float,y:Float,z:Float,r:Float,c:Int){
            oval(x,y,z,r*.50f,r*.38f,.009f,c)
            for(i in 0..2){val dx=(i-1)*r*.44f
                oval(x+dx,y+r*(if(i==1).55f else .42f),z,r*.19f,r*.23f,.008f,c)}
        }
        fun bloom(x:Float,y:Float,z:Float,r:Float,petal:Int,center:Int){
            val green=0x769d69
            cylinder(x,y,z,r*.071f,r*.055f,r*.95f,green,6)
            oval(x-r*.28f,y+r*.39f,z,r*.32f,r*.08f,r*.11f,green,3,7)
            oval(x+r*.25f,y+r*.59f,z+.03f,r*.29f,r*.08f,r*.10f,0x91ad69,3,7)
            for(i in 0 until 5){
                val a=i*2f*PI.toFloat()/5f
                oval(x+cos(a)*r*.35f,y+r*1.09f+sin(a)*r*.35f,z,r*.25f,r*.24f,r*.10f,petal,3,6)
            }
            oval(x,y+r*1.09f,z+r*.10f,r*.20f,r*.20f,r*.10f,center,3,6)
        }
        fun mug(x:Float,y:Float,z:Float,r:Float,c:Int){
            ceramic(x,y,z,arrayOf(0f to 0f,.72f*r to 0f,.88f*r to .14f*r,
                r to 1.10f*r,.96f*r to 1.23f*r,.76f*r to 1.23f*r,
                .71f*r to .70f*r,0f to .70f*r),intArrayOf(0x9a745d,c,c,0xffedd5,0xfff1d9,0xe4cfaa,0xb08460))
            // Side handle with four softly rounded joins and an open center.
            for(i in 0..5){
                val a=(i-2.5f)*PI.toFloat()/5f
                oval(x+r*(.84f+.45f*cos(a)),y+r*(.64f+.32f*sin(a)),z,r*.17f,r*.17f,r*.12f,c,4,8)
            }
        }
        fun geometry()=Geometry(xyz.toFloatArray(),colors.toIntArray(),normals=normals.toFloatArray())
    }
    // An open play room: no furniture or decorations stand on the walking surface.
    private data class RoomPalette(
        val wall:Int,val side:Int,val panel:Int,val trim:Int,val floor:Int,val grout:Int,
        val glass:Int,val curtain:Int,val ornament:Int,val rug:Int,val rugEdge:Int)
    private fun palette(theme:RoomTheme)=when(theme){
        RoomTheme.ROSE->RoomPalette(0xf6dce4,0xf1c8d8,0xfff1eb,0xe6b4c7,0xf0d2b9,0xd8b59d,
            0xc3e4ef,0xe5a5bf,0xffd8a4,0xd0ebe5,0xb0d1cc)
        RoomTheme.MINT->RoomPalette(0xe2f2e7,0xd0e8da,0xf9fcf0,0xa9cebf,0xf6dfbe,0xdcc39f,
            0xbce3e9,0xafd3c1,0xffd2bd,0xf5d49a,0xf5d49a)
        RoomTheme.MOON->RoomPalette(0xe9e2fb,0xdbd0f2,0xf8effb,0xb9a4dc,0xe3cde1,0xc7b5d0,
            0x4e608b,0xb9a5de,0xffe4ab,0xc6bcef,0xc6bcef)
    }
    fun room(theme:RoomTheme=RoomTheme.ROSE):Geometry=Builder().apply{
        val p=palette(theme)
        // Keep the existing floor footprint, interior wall planes, and exact rug profile.
        box(0f,-.04f,-7.35f,4.4f,.04f,10.1f,p.floor)
        for(i in 0..12)box(-2.1f+i*.35f,.001f,-7.35f,.008f,.003f,10.05f,p.grout)
        box(0f,0f,-12.4f,4.4f,3.8f,.10f,p.wall)
        for(side in listOf(-1f,1f)){
            box(side*2.2f,0f,-7.55f,.09f,3.8f,9.8f,p.side)
            // Narrow painted rails remain against the walls, outside the walk bounds.
            box(side*2.14f,.05f,-7.55f,.038f,.14f,9.70f,p.trim)
            box(side*2.14f,.76f,-7.55f,.038f,.055f,9.70f,p.trim)
        }
        box(0f,.02f,-12.31f,4.38f,.17f,.078f,p.trim)
        box(0f,.19f,-12.31f,4.37f,.56f,.060f,p.panel)
        box(0f,.75f,-12.28f,4.38f,.043f,.082f,p.trim)
        for(i in 0..8)box(-1.94f+i*.485f,.19f,-12.273f,.022f,.56f,.012f,p.trim)
        // Little details live on the back wall; no new collision in the play area.
        for(side in listOf(-1f,1f)){
            val x=side*1.65f
            rounded(x,1.03f,-12.09f,.69f,.08f,.30f,.032f,p.panel)
            rounded(x-.16f,1.12f,-12.07f,.16f,.24f,.11f,.017f,p.curtain)
            rounded(x-.04f,1.12f,-12.07f,.10f,.19f,.12f,.015f,p.trim)
            box(x-.16f,1.16f,-12.012f,.075f,.10f,.005f,p.panel)
            paw(x-.16f,1.21f,-12.005f,.035f,p.curtain)
            planter(x+.18f,1.12f,-12.01f,.80f)
        }
        if(theme==RoomTheme.ROSE){
            // Low, cozy reading seat; kept within the existing left-furniture collision area.
            rounded(-1.31f,.07f,-9.38f,.92f,.27f,1.87f,.087f,0xd899ad)
            rounded(-1.31f,.31f,-9.38f,.80f,.12f,1.74f,.052f,0xf8cddd)
            rounded(-1.68f,.31f,-9.38f,.25f,.47f,1.89f,.094f,0xe8aec5)
            for(z in listOf(-10.23f,-8.54f))rounded(-1.30f,.35f,z,.88f,.26f,.24f,.062f,0xe6abc0)
            oval(-1.43f,.54f,-9.84f,.16f,.13f,.20f,0xa6d1c0)
            oval(-1.40f,.52f,-9.02f,.16f,.115f,.18f,0xf2d28e)
            rounded(1.38f,.29f,-8.91f,.72f,.105f,.83f,.049f,0xd9b498)
            for(x in listOf(1.14f,1.62f))for(z in listOf(-9.16f,-8.65f))
                cylinder(x,.005f,z,.046f,.055f,.29f,0xb38c71)
            mug(1.30f,.396f,-8.73f,.095f,0xf4c2cb)
            rounded(1.49f,.396f,-9.09f,.20f,.044f,.27f,.013f,0x8cad9b)
            rounded(1.49f,.409f,-9.091f,.182f,.021f,.256f,.008f,0xf9e8c7)
            rounded(0f,.004f,-6.1f,1.72f,.022f,2.82f,.009f,p.rugEdge)
            rounded(0f,.021f,-6.1f,1.55f,.015f,2.62f,.006f,p.rug)
            for(i in 0..13)for(sign in listOf(-1f,1f))
                box(sign*.733f,.036f,-7.23f+i*.17f,.012f,.0016f,.056f,0xf9fcdf)
        }else sphere(0f,.015f,-6.1f,.94f,.013f,1.48f,p.rug)

        // A large centered arch is the visual focal point on tall phone screens.
        arch(0f,.96f,-12.24f,2.05f,2.04f,.090f,p.panel)
        arch(0f,1.09f,-12.17f,1.77f,1.78f,.064f,p.glass)
        if(theme==RoomTheme.MOON){
            sphere(.39f,2.22f,-12.131f,.24f,.24f,.021f,p.ornament)
            for(i in 0..5)star(-.67f+i*.187f,1.61f+(i%3)*.21f,-12.114f,.046f,.022f,0xfff2cf)
        }else{
            sphere(.49f,2.30f,-12.128f,.19f,.19f,.022f,p.ornament)
            for(i in 0..2)sphere(-.57f+i*.115f,1.73f+(i%2)*.055f,-12.122f,.14f,.092f,.027f,0xfff8f0)
            for(i in 0..2)sphere(.27f+i*.11f,1.49f+(i%2)*.04f,-12.121f,.115f,.064f,.023f,0xfff8f0)
            for(i in 0..2)oval(-.47f+i*.46f,1.24f,-12.123f,.31f,.091f,.013f,if(i%2==0)0x9ebfb5 else 0xb8ceae)
        }
        box(0f,1.09f,-12.076f,.038f,1.70f,.043f,p.panel)
        box(0f,1.78f,-12.076f,1.76f,.043f,.045f,p.panel)
        rounded(0f,.91f,-12.10f,2.16f,.10f,.25f,.027f,p.panel)
        for(side in listOf(-1f,1f)){
            curtain(side*1.10f,.91f,-12.058f,1.98f,p.curtain)
            val tx=side*1.67f
            // Wall charms leave the stage clear even when toys are added.
            box(tx,2.06f,-12.25f,.018f,.36f,.025f,p.trim)
            star(tx,1.99f,-12.23f,.172f,.040f,p.ornament)
            sphere(tx+side*.18f,2.44f,-12.231f,.039f,.039f,.022f,p.ornament)
            sphere(tx-side*.14f,1.63f,-12.231f,.028f,.028f,.021f,p.curtain)
        }
    }.geometry()
    /** Common navigation footprint, unique furniture silhouettes per preset. */
    fun themed(style:HouseStyle):Geometry {
        if(style==HouseStyle.PASTEL)return room(RoomTheme.ROSE)
        return Builder().apply {
            val (floor,wall,edge,rug)=when(style){
                HouseStyle.BLUE_WOOD->listOf(0xc7996b,0xb4cddc,0x486e8d,0x648ba0)
                HouseStyle.GAMER->listOf(0x423951,0x282a43,0x454568,0x56488a)
                HouseStyle.JAPANESE->listOf(0xbea77a,0xe5d5b5,0x624431,0xab9968)
                HouseStyle.PASTEL->error("Rendered by rose")
            }
            box(0f,-.04f,-7.35f,4.4f,.04f,10.1f,floor)
            box(0f,0f,-12.4f,4.4f,3.8f,.10f,wall)
            for(side in listOf(-1f,1f)){
                box(side*2.2f,0f,-7.55f,.09f,3.8f,9.8f,wall)
                box(side*2.145f,.015f,-7.55f,.04f,.125f,9.8f,edge)
            }
            box(0f,.015f,-12.32f,4.38f,.125f,.06f,edge)
            sphere(0f,.015f,-6.1f,.94f,.013f,1.48f,rug)
            when(style){
                HouseStyle.BLUE_WOOD->{
                    for(i in 0..12)box(-2.1f+i*.35f,.0001f,-7.35f,.012f,.002f,10.05f,0x98704c)
                    box(-.64f,1.48f,-12.30f,1.76f,1.43f,.10f,0xf6e8d5)
                    box(-.64f,1.56f,-12.236f,1.60f,1.27f,.035f,0x98c7e0)
                    for(x in listOf(-.91f,-.36f))box(x,1.56f,-12.206f,.045f,1.27f,.025f,0xf6e8d5)
                    rounded(-1.31f,.065f,-9.35f,1.0f,.42f,2.12f,.08f,0x355e82)
                    rounded(-1.66f,.37f,-9.35f,.28f,.45f,2.12f,.085f,0x476c8a)
                    for(z in listOf(-9.99f,-9.44f,-8.89f))
                        rounded(-1.25f,.49f,z,.49f,.095f,.47f,.045f,0x769cb9)
                    rounded(1.31f,.58f,-8.9f,.91f,.10f,1.18f,.042f,0xe1b98d)
                    for(x in listOf(1.0f,1.62f))for(z in listOf(-9.29f,-8.53f))
                        cylinder(x,.005f,z,.039f,.056f,.575f,0x997657)
                    for(i in 0..2){
                        val x=1.24f+i*.055f;val y=.681f+i*.063f
                        rounded(x,y,-8.95f,.29f,.059f,.23f,.012f,listOf(0xcb726a,0xdfb168,0x6289a1)[i])
                        box(x,y+.014f,-8.83f,.249f,.031f,.007f,0xf9eed1)
                    }
                    mug(1.50f,.682f,-9.23f,.079f,0x9fbfd7)
                    oval(-1.39f,.61f,-9.84f,.16f,.13f,.15f,0xe8cb91)
                    oval(-1.40f,.60f,-8.86f,.13f,.12f,.15f,0xb7d5cd)
                }
                HouseStyle.GAMER->{
                    for(i in 0..7){
                        box(-1.76f+i*.50f,.01f,-12.285f,.37f,.055f,.041f,if(i%2==0)0xef74c0 else 0x60d8e0)
                        box(-2.135f,2.30f,-11.90f+i*.69f,.035f,.043f,.45f,if(i%2==0)0x74c9f5 else 0x9878e9)
                    }
                    rounded(-1.32f,.075f,-9.35f,1.0f,.45f,2.10f,.08f,0x3c3654)
                    rounded(-1.69f,.45f,-9.35f,.23f,.49f,2.11f,.07f,0x5b446a)
                    for(z in listOf(-10.23f,-8.47f))rounded(-1.30f,.43f,z,.95f,.24f,.22f,.060f,0x654c78)
                    rounded(1.30f,.35f,-8.92f,.94f,.15f,1.28f,.035f,0x272438)
                    rounded(1.55f,.501f,-9.10f,.50f,.14f,.26f,.039f,0x33374f)
                    for(i in 0..3)oval(1.37f+i*.115f,.561f,-8.967f,.018f,.010f,.004f,if(i%2==0)0x8ee0ea else 0xfaa2c7)
                    rounded(1.56f,.521f,-8.69f,.31f,.035f,.24f,.016f,0x514b6e)
                    oval(1.48f,.565f,-8.66f,.037f,.015f,.036f,0xcab0e5)
                    oval(1.63f,.565f,-8.69f,.031f,.015f,.029f,0x91d5de)
                    oval(-1.38f,.59f,-9.78f,.17f,.125f,.19f,0x8d6da3)
                    puffStar(-1.38f,.625f,-9.606f,.086f,0xdebaeb,0x9d81b9)
                    box(.44f,1.30f,-12.23f,2.03f,1.06f,.125f,0x161b2c)
                    box(.44f,1.36f,-12.156f,1.89f,.94f,.025f,0x393b67)
                    for(i in 0..8){
                        val h=.10f+((i*7)%6)*.11f
                        box(-.31f+i*.185f,1.47f,-12.135f,.135f,h,.012f,if(i%2==0)0x73d5eb else 0xa58afa)
                    }
                }
                HouseStyle.JAPANESE->{
                    for(i in 0..3)box(-2.15f+i*1.07f,.001f,-7.35f,.032f,.006f,10.05f,0x82734e)
                    for(i in 0..4)box(0f,.001f,-12.07f+i*1.93f,4.4f,.007f,.028f,0x82734e)
                    for(x in listOf(-.90f,.90f)){
                        box(x,.25f,-12.285f,1.68f,2.85f,.112f,0x6b4830)
                        box(x,.31f,-12.215f,1.56f,2.73f,.036f,0xf7e9cb)
                        for(i in 1..4)box(x,.54f+i*.44f,-12.190f,1.55f,.028f,.023f,0x8a6647)
                        for(i in -1..1)box(x+i*.383f,.31f,-12.190f,.028f,2.73f,.023f,0x8a6647)
                    }
                    rounded(-1.32f,.012f,-9.30f,.99f,.11f,1.94f,.047f,0xb5907c)
                    rounded(-1.32f,.121f,-9.30f,.90f,.11f,1.84f,.04f,0xe9d3ac)
                    rounded(-1.32f,.225f,-10.00f,.57f,.15f,.38f,.07f,0x876558)
                    for(x in listOf(.99f,1.60f))for(z in listOf(-9.24f,-8.50f))
                        box(x,.005f,z,.11f,.28f,.10f,0x624431)
                    rounded(1.30f,.285f,-8.89f,.95f,.115f,1.19f,.035f,0x93653f)
                    planter(1.47f,.402f,-9.19f,.73f)
                    ceramic(1.22f,.401f,-8.65f,arrayOf(0f to 0f,.16f to 0f,.178f to .023f,.172f to .033f,
                        .13f to .02f,0f to .02f),intArrayOf(0x976543,0xc5a171,0xe5be89,0xf4d5a6,0xcda26d))
                    mug(1.17f,.423f,-8.65f,.077f,0xabbea0)
                    oval(-1.29f,.35f,-9.999f,.27f,.026f,.17f,0xc7957c)
                    for(i in 0..7)box(-1.50f+i*.055f,.237f,-9.79f,.026f,.005f,.032f,0xf3dbb5)
                }
                HouseStyle.PASTEL->Unit
            }
        }.geometry()
    }

    fun themedRugHeight(style:HouseStyle,x:Float,depth:Float):Float =
        rugHeight(if(style==HouseStyle.PASTEL)RoomTheme.ROSE else RoomTheme.MINT,x,depth)

    private fun accent(style:HouseStyle)=when(style){
        HouseStyle.PASTEL->0xd493b5
        HouseStyle.BLUE_WOOD->0x6494af
        HouseStyle.GAMER->0x8272bd
        HouseStyle.JAPANESE->0xa6846b
    }
    private fun Builder.houseInterior(style:HouseStyle){
        val wall=when(style){
            HouseStyle.PASTEL->0xeec9d5
            HouseStyle.BLUE_WOOD->0xc1d6df
            HouseStyle.GAMER->0x39364d
            HouseStyle.JAPANESE->0xe8d8bb
        }
        box(0f,-.04f,-7.35f,4.4f,.04f,10.1f,if(style==HouseStyle.GAMER)0x4b3d55 else 0xcda879)
        box(0f,0f,-12.40f,4.4f,3.8f,.10f,wall)
        for(side in listOf(-1f,1f))box(side*2.2f,0f,-7.55f,.09f,3.8f,9.8f,wall)
        box(0f,.02f,-12.32f,4.35f,.14f,.05f,accent(style))
    }

    private const val FUTON_SUPPORT = .185f
    private const val FUTON_PILLOW_TOP = .181f
    private const val BED_SUPPORT = .62f
    private const val BED_PILLOW_TOP = .65f

    /** Height in room-local units, scaled by the same yRange as bedroom meshes. */
    fun sleepSupportHeight(style:HouseStyle):Float =
        if(style==HouseStyle.JAPANESE) FUTON_SUPPORT else BED_SUPPORT

    fun sleepPillowTop(style:HouseStyle):Float =
        if(style==HouseStyle.JAPANESE) FUTON_PILLOW_TOP else BED_PILLOW_TOP

    /**
     * Straw mat units form two offset pinwheels. Dark green cloth borders identify
     * the mats at phone size; the fine weave stays low contrast under the camera.
     */
    private fun Builder.tatamiBedroomFloor(){
        val width=1.4f;val span=1.48f
        box(0f,.001f,-7.35f,4.31f,.013f,10.02f,0x8f7250)
        val layout=listOf(intArrayOf(0,0,2,1),intArrayOf(2,0,1,2),intArrayOf(1,2,2,1),
            intArrayOf(0,1,1,2),intArrayOf(1,1,1,1))
        val straw=intArrayOf(0xcece9e,0xc5cc9b,0xd4d4a5,0xcbd09e,0xd0c99b)
        for(block in 0..1)for((i,mat) in layout.withIndex()){
            val (col,row,cols,rows)=mat
            val sx=if(block==0)col else 3-col-cols
            val sz=if(block==0)row else 3-row-rows
            val cx=-2.1f+(sx+cols*.5f)*width
            val cz=-3.31f-(block*3+sz+rows*.5f)*span
            val w=cols*width
            val d=rows*span
            box(cx,.013f,cz,w-.016f,.008f,d-.016f,straw[(i+block*2)%straw.size])
            val longX=cols>rows
            for(side in listOf(-1f,1f)){
                if(longX)box(cx,.021f,cz+side*(d*.5f-.031f),w-.030f,.002f,.046f,0x708264)
                else box(cx+side*(w*.5f-.031f),.021f,cz,.046f,.002f,d-.030f,0x708264)
            }
            for(j in 1..14){
                val p=j/15f-.5f
                val thread=if(j%3==0)0xbfbd8c else 0xd6d6a7
                if(longX)box(cx+p*w,.0213f,cz,.008f,.001f,d-.14f,thread)
                else box(cx,.0213f,cz+p*d,w-.14f,.001f,.009f,thread)
            }
        }
        rounded(0f,.015f,-3.34f,4.24f,.024f,.11f,.010f,0xa18360)
    }

    private fun Builder.shojiWindow(){
        val dark=0x715043;val cedar=0xa57556
        val left=-1.33f;val width=2.66f
        val sill=.95f;val height=1.93f;val z=-12.259f
        rounded(.0f,sill-.07f,z-.095f,width+.17f,height+.14f,.15f,.050f,dark)
        val shades=intArrayOf(0xf9e6bc,0xffefcf,0xfceccd,0xf8e5bf,0xf3dbaf)
        for(col in 0 until 6)for(row in 0 until 5){
            val w=width/6f;val h=height/5f
            val c=shades[(row+col/2).coerceAtMost(6)%shades.size]
            box(left+(col+.5f)*w,sill+row*h,z,w-.018f,h-.013f,.033f,c)
        }
        for(col in 0..6){
            val x=left+col*width/6f
            val size=if(col%3==0).053f else .024f
            box(x,sill-.025f,z+.024f,size,height+.05f,.051f,cedar)
        }
        for(row in 0..5){
            val y=sill+row*height/5f
            box(0f,y-.015f,z+.022f,width+.042f,if(row==0||row==5).051f else .026f,.054f,cedar)
        }
        rounded(0f,sill-.125f,z+.057f,width+.29f,.10f,.31f,.033f,dark)
        rounded(-1.13f,1.40f,z+.058f,.11f,.065f,.042f,.016f,dark)
        rounded(1.13f,1.40f,z+.058f,.11f,.065f,.042f,.016f,dark)
    }

    private fun Builder.plumMotif(x:Float,y:Float,z:Float,r:Float,c:Int) {
        // Embroidery silhouette in the quilt plane, not a raised obstruction.
        for(k in 0 until 5){
            val a=k*2f*PI.toFloat()/5f
            val vx=cos(a);val vz=sin(a);val sx=-vz;val sz=vx
            val base=floatArrayOf(x+vx*r*.12f,y,z+vz*r*.12f)
            val l=floatArrayOf(x+(vx*.70f+sx*.26f)*r,y,z+(vz*.70f+sz*.26f)*r)
            val tip=floatArrayOf(x+vx*r,y,z+vz*r)
            val rgt=floatArrayOf(x+(vx*.70f-sx*.26f)*r,y,z+(vz*.70f-sz*.26f)*r)
            tri(base,l,tip,c);tri(base,tip,rgt,c)
        }
        cylinder(x,y,z,r*.15f,r*.15f,.0015f,0xc18a66)
    }

    private fun Builder.japaneseFuton(){
        val x=-1.30f;val z=-9.25f
        // No risers or headboard. A layered seam and the turned quilt edge
        // identify the thin floor bedding even with the roomy framing.
        rounded(x,.021f,z,1.18f,.057f,2.70f,.024f,0xece3cc)
        rounded(x,.070f,z,1.12f,.040f,2.63f,.017f,0xf9f2de)
        rounded(x,.108f,z+.31f,1.11f,.052f,1.94f,.023f,0x91aa94)
        rounded(x,.154f,z-.574f,1.05f,.019f,.21f,.008f,0xf4ded0)
        rounded(x,.154f,z+1.177f,1.04f,.015f,.15f,.006f,0x7d9a85)
        for(j in 0..7){
            val zz=z-.37f+j*.202f
            for(side in listOf(-1f,1f)){
                box(x+side*.422f,.1605f,zz,.007f,.0009f,.153f,0xc2cbb3)
                box(x+side*.359f,.1605f,zz+.054f,.073f,.0009f,.007f,0x829b87)
            }
        }
        for(i in 0..4)plumMotif(x-.40f+i*.20f,.174f,z-.574f,.039f,
            if(i%2==0)0xc88682 else 0xd09a89)
        val pillowX=x+.016f
        rounded(pillowX,.090f,-10.15f,.73f,FUTON_PILLOW_TOP-.09f,.46f,.043f,0xffefd8)
        rounded(pillowX+.246f,.17f,-10.15f,.028f,.010f,.32f,.004f,0xead3bb)
    }

    private fun Builder.japaneseBedroomDetails(){
        // Cedar trim, a paper andon lamp, and a small rabbit-shaped keepsake.
        for(side in listOf(-1f,1f)){
            box(side*2.13f,.022f,-7.45f,.067f,.11f,9.88f,0x937255)
            box(side*1.81f,.16f,-12.288f,.073f,3.19f,.055f,0xb3926a)
        }
        box(0f,3.33f,-12.27f,4.28f,.10f,.14f,0xb3926a)
        box(0f,.145f,-12.27f,4.28f,.042f,.14f,0xc49a6d)
        val x=.80f;val z=-9.59f
        rounded(x,.025f,z,.36f,.050f,.35f,.027f,0x6c4c3b)
        rounded(x,.075f,z,.29f,.35f,.277f,.034f,0xffdb9c)
        rounded(x,.410f,z,.36f,.056f,.35f,.028f,0x896548)
        for(dx in listOf(-.146f,.146f))for(dz in listOf(-.139f,.139f))
            box(x+dx,.061f,z+dz,.028f,.372f,.026f,0x846347)
        for(y in listOf(.152f,.240f,.328f))
            box(x,y,z+.144f,.276f,.014f,.014f,0xb58851)
        // Everything other than the low lantern is tucked behind the sleep/walk lane.
        rounded(1.48f,.027f,-11.62f,.92f,.16f,.50f,.032f,0xb48b64)
        rounded(1.48f,.180f,-11.62f,.94f,.043f,.53f,.018f,0x907052)
        planter(1.73f,.223f,-11.66f,.61f)
        val rx=1.29f;val rz=-11.53f
        sphere(rx,.295f,rz,.105f,.072f,.079f,0xf1dbc1)
        sphere(rx,.365f,rz+.021f,.075f,.064f,.069f,0xffebd1)
        for(side in listOf(-1f,1f)){
            sphere(rx+side*.036f,.454f,rz,.024f,.066f,.023f,0xffebd1)
            sphere(rx+side*.035f,.368f,rz+.081f,.008f,.011f,.004f,0x6b5048)
        }
        sphere(rx,.352f,rz+.088f,.012f,.007f,.005f,0xc78980)
    }

    private fun japaneseBedroom():Geometry=Builder().apply {
        houseInterior(HouseStyle.JAPANESE)
        tatamiBedroomFloor()
        shojiWindow()
        japaneseFuton()
        japaneseBedroomDetails()
    }.geometry()

    fun bedroom(style:HouseStyle):Geometry=if(style==HouseStyle.JAPANESE) japaneseBedroom() else Builder().apply{
        houseInterior(style)
        val a=accent(style)
        val linen=if(style==HouseStyle.GAMER)0xd2cbea else 0xffeee1
        for(x in listOf(-1.68f,-.91f))for(z in listOf(-10.25f,-8.23f))
            cylinder(x,.004f,z,.046f,.069f,.16f,0x906a57)
        rounded(-1.30f,.14f,-9.25f,1.04f,.22f,2.56f,.08f,a)
        rounded(-1.30f,.34f,-9.25f,1.0f,.205f,2.51f,.085f,linen)
        quilt(-1.30f,-8.90f,.985f,1.78f,.57f,a)
        rounded(-1.30f,.53f,-10.15f,.68f,.12f,.43f,.058f,linen)
        rounded(-1.30f,.12f,-10.59f,1.04f,.88f,.12f,.042f,a)
        rounded(1.30f,.04f,-9.45f,.60f,.49f,.59f,.065f,0xc59a78)
        cylinder(1.30f,.52f,-9.45f,.13f,.11f,.046f,0xb99278)
        cylinder(1.30f,.56f,-9.45f,.026f,.022f,.24f,0xb99278)
        cylinder(1.30f,.77f,-9.45f,.20f,.135f,.23f,0xffd99a)
        arch(.23f,1.47f,-12.26f,1.42f,1.55f,.08f,0xf5e4d8)
        arch(.23f,1.53f,-12.197f,1.29f,1.42f,.04f,0x495f85)
        sphere(.50f,2.45f,-12.152f,.17f,.17f,.022f,0xffe6a0)
        curtain(-.58f,1.38f,-12.09f,1.68f,a)
        curtain(1.01f,1.38f,-12.09f,1.68f,a)
    }.geometry()

    fun kitchen(style:HouseStyle):Geometry=Builder().apply{
        houseInterior(style)
        val a=accent(style)
        rounded(1.48f,0f,-8.60f,.90f,.69f,2.20f,.035f,a)
        rounded(1.48f,.69f,-8.60f,.95f,.10f,2.25f,.026f,0xf6e3d4)
        for(i in 0..2){
            val z=-9.25f+i*.65f
            rounded(.998f,.085f,z,.042f,.48f,.61f,.015f,a)
            rounded(.975f,.151f,z,.014f,.325f,.481f,.006f,0xebc4a7)
            rounded(.958f,.47f,z,.049f,.039f,.158f,.017f,0xffe0ae)
        }
        for(i in 0..5)for(j in 0..4){
            val x=-1.04f+i*.408f
            val y=1.06f+j*.247f
            box(x,y,-12.312f,.392f,.231f,.023f,listOf(0xe2ede1,0xf3e6d6,0xe8e9da)[(i+2*j)%3])
            if((i+3*j)%8==0)oval(x,y+.115f,-12.297f,.051f,.044f,.006f,0xe1b8a6,4,8)
        }
        rounded(1.48f,1.06f,-8.85f,.77f,.073f,1.59f,.022f,0xcfa682)
        for(i in 0..2){
            val z=-9.32f+i*.40f
            val glaze=listOf(0xf3cb89,0x9bc5b2,0xd58f8e)[i]
            ceramic(1.45f,1.13f,z,arrayOf(0f to 0f,.092f to 0f,.112f to .035f,.114f to .20f,
                .087f to .236f,.087f to .253f,0f to .253f),intArrayOf(glaze,glaze,glaze,glaze,0x815c48,0xe6bb8f))
            oval(1.45f,1.391f,z,.048f,.019f,.047f,0xe5b887,4,9)
            // Off-white jar label faces the visitor rather than the wall.
            oval(1.45f,1.245f,z+.111f,.049f,.031f,.009f,0xfff1d9,4,8)
        }
        planter(1.48f,.80f,-7.75f,.72f)
        ceramic(1.47f,.79f,-8.18f,arrayOf(0f to 0f,.116f to 0f,.158f to .024f,.172f to .065f,
            .143f to .070f,.125f to .031f,0f to .031f),intArrayOf(0xb48576,a,a,0xf3dcd1,0xf5e1cd,0xf4ede1))
        for(i in 0..2)oval(1.40f+i*.061f,.843f,-8.185f+(i%2)*.04f,.052f,.018f,.046f,0xce9f70)
        mug(1.41f,.79f,-8.55f,.084f,0xaecac2)
    }.geometry()

    // The path is seated in the soil, so the nominal exposed top is at
    // most one centimeter in room units. Renderer and support use this spec.
    private const val GARDEN_PAVER_Y=.002f
    private const val GARDEN_PAVER_RY=.006f
    private const val FIELD_PAVER_Y=.001f
    private const val FIELD_PAVER_RY=.005f
    private fun gardenStoneX(i:Int)=.18f*sin(i*.72f)
    private fun gardenStoneD(i:Int)=3.65f+i*.79f
    private fun gardenStoneWidth(i:Int)=.30f+(i%3)*.023f
    private fun fieldStoneX(i:Int)=.12f*sin(i*.83f)
    private fun fieldStoneD(i:Int)=3.3f+i*.78f

    internal fun paverSupport(zone:HouseZone,x:Float,d:Float):Float {
        if(!x.isFinite()||!d.isFinite())return 0f
        val garden=zone==HouseZone.GARDEN
        if(!garden&&!FieldTravel.isOutdoor(zone))return 0f
        var high=0f
        for(i in 0..(if(garden)8 else 11)){
            val dd=(d-(if(garden)gardenStoneD(i) else fieldStoneD(i)))/(if(garden).232f else .27f)
            if(abs(dd)>1f)continue
            val dx=(x-(if(garden)gardenStoneX(i) else fieldStoneX(i)))/(if(garden)gardenStoneWidth(i)else .40f)
            val radial=dx*dx+dd*dd
            if(radial<=1f){
                val edge=(1f-radial).coerceIn(0f,1f)
                val y=(if(garden)GARDEN_PAVER_Y else FIELD_PAVER_Y)+(if(garden)GARDEN_PAVER_RY else FIELD_PAVER_RY)*sqrt(edge)
                // Small device-friendly edge blend removes a hard root step.
                high=max(high,y*min(1f,edge*18f))
            }
        }
        return high
    }
    fun garden(style:HouseStyle):Geometry=Builder().apply{
        val a=accent(style)
        box(0f,-.045f,-7.35f,4.4f,.045f,10.1f,0xa4bf7e)
        // A warm stone trail with hand-sized irregular pavers and grazing texture at the edge.
        for(i in 0..8){
            val x=gardenStoneX(i);val z=-gardenStoneD(i)
            oval(x,GARDEN_PAVER_Y,z,gardenStoneWidth(i),GARDEN_PAVER_RY,.232f, listOf(0xc6c59f,0xc8b69e,0xd4ceae)[i%3],5,11)
            for(side in listOf(-1f,1f)){
                oval(x+side*(.44f+.047f*(i%4)),.002f,z+.10f,.075f,.006f,.043f,0xb6b595,4,8)
                if(i%3==0)bloom(x+side*.57f,.006f,z+.21f,.042f,0xffe5be,0xd89c72)
            }
        }
        for(i in 0..12){
            val x=-1.98f+i*.33f
            rounded(x,.01f,-12.26f,.13f,.62f+(i%3)*.024f,.13f,.027f,if(i%3==0)0xc3a184 else 0xd3b69a)
            if(i%3==0)oval(x,.49f,-12.191f,.014f,.016f,.008f,0xb08d73,4,8)
        }
        for(y in listOf(.18f,.41f))rounded(0f,y,-12.25f,4.22f,.07f,.095f,.019f,0xdfc4a3)
        for(side in listOf(-1f,1f))for(i in 0..5){
            val x=side*(1.83f+(i%2)*.17f)
            val z=-5.25f-i*1.16f
            oval(x,.143f,z,.19f,.137f,.253f,0x77965e,5,8)
            oval(x-side*.072f,.19f,z-.08f,.136f,.14f,.15f,0x88a96a,5,8)
            oval(x+side*.065f,.159f,z+.11f,.13f,.123f,.152f,0x93b571,5,8)
            if(i%2==0)for(j in -1..1)
                bloom(x+j*.099f,.24f,z+j*.064f,.058f+abs(j)*.006f,if(j==0)0xffe5c2 else a,0xe7a66f)
        }
        ceramic(1.77f,.01f,-10.95f,arrayOf(0f to 0f,.127f to 0f,.079f to .25f,
            .066f to .74f,.045f to 1.14f,0f to 1.14f),intArrayOf(0x6f503e,0x82604c,0x8c6952,0x96725b,0x96725b))
        for(i in 0..3)oval(1.76f-i*.167f,.98f+i*.132f,-10.95f+i*.088f,
            .38f+sin(i.toFloat())*.14f,.27f+i*.031f,.40f, listOf(0x779765,0x8eaa71,0xa3bb82,0xa8bf86)[i],8,13)
    }.geometry()

    /** Wider landscape dioramas, leaving a dry unobstructed route through the centre. */
    fun outdoor(zone:HouseZone,includeBridge:Boolean=true):Geometry=Builder().apply {
        val sea=zone==HouseZone.SEA; val river=zone==HouseZone.RIVER
        val forest=zone==HouseZone.FOREST; val mountain=zone==HouseZone.MOUNTAIN
        val ground=when{sea->0xd5b68c;forest->0x8faa79;mountain->0xa7aa91;else->0x9eb479}
        box(0f,-.06f,-16f,24f,.06f,31f,ground)
        fun ridge(x:Float,z:Float,w:Float,h:Float,lit:Int,shade:Int,snow:Boolean){
            val tip=floatArrayOf(x-w*.13f,h,z-.12f)
            val rim=Array(7){i->val a=i*2f*PI.toFloat()/7f;val r=.82f+.16f*sin(i*2.47f);floatArrayOf(x+w*r*cos(a),.015f,z+w*.53f*r*sin(a))}
            for(i in rim.indices){
                val a=rim[i];val b=rim[(i+1)%rim.size];val color=if(i in 1..3)lit else shade
                if(!snow)tri(b,a,tip,color) else {
                    val p=FloatArray(3){j->tip[j]+(a[j]-tip[j])*(.29f+(i%3)*.06f)}
                    val q=FloatArray(3){j->tip[j]+(b[j]-tip[j])*(.29f+(((i+1)%rim.size)%3)*.06f)}
                    tri(b,a,p,color);tri(b,p,q,color);tri(q,p,tip,if(i in 1..3)0xf1e9d9 else 0xc7d5d8)
                }
            }
        }
        for(i in 0..6)if(!sea)ridge(-10.6f+i*3.6f,-24f+(i%2)*1.7f,3.8f,if(mountain)3.15f+(i%4)*.79f else 2.3f+(i%3)*.53f,0x9baea3,0x718b8b,mountain)
        if(mountain)for(i in 0..4)ridge(-8f+i*4.25f,-17.6f,2.9f,1.4f+(i%3)*.59f,0x9a9c89,0x75837a,i%2==0)
        if(sea){
            box(0f,-.015f,-22.42f,24f,.027f,18.02f,0x609ba9)
            box(0f,.013f,-15.2f,24f,.005f,3.60f,0x82c5ba)
            for(i in 0..32){
                val x=-11.2f+i*.69f
                oval(x,.025f,-13.52f+sin(x*1.57f)*.21f,.39f,.008f,.076f,0xf1eed4,4,8)
                if(i%3==0)oval(x,.027f,-14.66f-(i%5)*.35f,.57f,.008f,.042f,0xb5d5ca,4,8)
            }
            ridge(-2.9f,-28f,3.4f,1.35f,0x9caf9c,0x7c9791,false)
            ridge(-1.4f,-29f,2.1f,.76f,0xa5b7a0,0x7e9c91,false)
            for(i in 0..7)oval(-.88f+i*.25f,.014f,-8.5f-i*.35f,.063f,.027f,.047f,if(i%2==0)0xf9dfbc else 0xab8a7e,4,8)
        }
        if(river){
            // Bend across the distant view; shore remains right of the walking route at playable depths.
            fun bank(i:Int):Float {
                val bend=((i-9)/7f).coerceIn(0f,1f)
                return FieldLife.riverX(1.81f+.15f*sin(i*.39f)-5.3f*bend*bend*(3f-2f*bend))
            }
            for(i in 0..29){
                val z=-2f-i*.88f;val l=bank(i);val n=bank(i+1);val w=(2.02f+.25f*sin(i*.22f))*FieldLife.RIVER_SCALE
                val a=floatArrayOf(l,.012f,z);val b=floatArrayOf(l+w,.012f,z)
                val c=floatArrayOf(n,.012f,z-.88f);val e=floatArrayOf(n+w,.012f,z-.88f)
                tri(a,b,c,0x6dbab9);tri(b,e,c,0x5eaaa9)
                oval(l,.014f,z,.19f,.025f,.25f,0xc1b79e,4,8)
                if(i%2==0)oval(l+.66f,.021f,z-.16f,.28f,.007f,.045f,0xc1e0d2,4,8)
            }
        }
        for(side in listOf(-1f,1f))for(i in 0..(if(forest)16 else 7)){
            val z=-4f-i*.96f+(if(side>0f).39f else 0f)
            val x=side*((if(river&&side>0f)4.9f else 2.07f)+(i%4)*.56f)
            val s=.57f+(i%5)*.15f
            val c=intArrayOf(0x547963,0x678869,0x789569)[i%3]
            if(!sea){
                cylinder(x,.015f,z,.09f*s,.063f*s,1.05f*s,0x795f51,7)
                cylinder(x,.42f*s,z,.44f*s,.045f*s,.79f*s,c,8)
                cylinder(x,.72f*s,z,.36f*s,.034f*s,.76f*s,c,8)
                cylinder(x,1.02f*s,z,.25f*s,.018f*s,.66f*s,c,8)
            }
            if(i%2==0)oval(x*.88f,.012f,z+.34f,.19f,.094f,.23f,if(sea)0xb2a690 else 0xa9a898,5,9)
        }
        for(i in 0..11){
            val x=fieldStoneX(i);val z=-fieldStoneD(i)
            oval(x,FIELD_PAVER_Y,z,.40f,FIELD_PAVER_RY,.27f,if(sea)0xe1c6a0 else 0xccc3a4,4,9)
            if(i%3==0&&!sea)bloom(-1.75f,.01f,z+.1f,.049f,0xffe5bb,0xe9a474)
        }
    }.geometry().let { field ->
        if(zone!=HouseZone.RIVER||!includeBridge) field else CppLife.bridge().let { bridge ->
            Geometry(field.xyz+bridge.xyz,field.colors+bridge.colors,normals=requireNotNull(field.normals)+requireNotNull(bridge.normals))
        }
    }

    fun craft(kind:String):Geometry=Builder().apply {
        val wood=0xc48b62; val dark=0x885b4c; val pale=0xeac196; val pink=0xe9a2a4
        fun beam(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,c:Int=wood)=box(x,y,z,w,h,d,c)
        fun gable(x:Float,y:Float,z:Float,span:Float,h:Float,d:Float,c:Int,front:Int){
            val a=floatArrayOf(x-span/2,y,z-d/2);val b=floatArrayOf(x+span/2,y,z-d/2);val t=floatArrayOf(x,y+h,z-d/2)
            val e=floatArrayOf(x-span/2,y,z+d/2);val f=floatArrayOf(x+span/2,y,z+d/2);val q=floatArrayOf(x,y+h,z+d/2)
            tri(a,t,b,front);tri(e,f,q,front);tri(a,e,q,c);tri(a,q,t,c);tri(b,t,q,c);tri(b,q,f,c);tri(a,b,f,c);tri(a,f,e,c)
        }
        when(kind){
            "tent"->{gable(0f,.009f,0f,.84f,.65f,.79f,0x74ada7,0xd3e3c5);gable(0f,.015f,.399f,.39f,.38f,.018f,0x43696d,0x43696d);beam(0f,.014f,.47f,.39f,.022f,.26f,pink)}
            "floor"->{beam(0f,.013f,0f,1.25f,.09f,1.03f,dark);for(i in -3..3)beam(i*.173f,.093f,0f,.166f,.063f,1.01f,if(i%2==0)pale else wood)}
            "walls"->{
                beam(0f,.156f,-.47f,1.16f,.63f,.082f,pale)
                for(x in listOf(-.565f,.565f)){beam(x,.156f,0f,.086f,.63f,.96f,pale);beam(x,.158f,.482f,.10f,.63f,.085f,dark)}
                for(x in listOf(-.39f,.39f))beam(x,.156f,.46f,.37f,.63f,.058f,pale)
                beam(0f,.69f,.473f,1.19f,.096f,.078f,wood)
                beam(-.39f,.417f,.501f,.24f,.24f,.028f,dark);beam(-.39f,.445f,.52f,.184f,.184f,.018f,0xaed5d2)
                beam(-.39f,.445f,.532f,.021f,.185f,.015f,pale);beam(-.39f,.529f,.532f,.188f,.02f,.015f,pale)
                beam(.012f,.014f,.598f,.49f,.108f,.24f,wood)
            }
            "roof"->{gable(0f,.775f,0f,1.36f,.43f,1.19f,0xc17881,0xe0ae8c);beam(0f,1.178f,0f,.046f,.035f,1.19f,0xa96072);beam(.345f,.913f,-.22f,.128f,.28f,.127f,0x976b63);beam(.345f,1.18f,-.22f,.16f,.038f,.155f,0x81575a)}
            "workshop","bench"->{
                val work=kind=="workshop";val height=if(work).32f else .20f
                for(x in listOf(-.24f,.24f))for(z in listOf(-.127f,.127f))beam(x,.01f,z,.064f,height,.067f,dark)
                for(i in -1..1)beam(0f,height,i*.108f,.61f,.06f,.10f,if(i==0)pale else wood)
                if(work){beam(.12f,.38f,-.063f,.20f,.044f,.12f,0xeed6ae);beam(-.15f,.381f,.04f,.15f,.023f,.04f,dark);beam(-.219f,.403f,.037f,.048f,.033f,.087f,0x788585)}
                else{for(x in listOf(-.23f,.23f))beam(x,.2f,-.16f,.046f,.22f,.046f,dark);beam(0f,.345f,-.162f,.61f,.072f,.045f,pale)}
            }
            "stump"->{cylinder(0f,.008f,0f,.172f,.123f,.18f,dark,10);cylinder(0f,.183f,0f,.124f,.123f,.012f,pale,12);cylinder(.014f,.196f,-.007f,.070f,.070f,.003f,wood,12);cylinder(.014f,.20f,-.007f,.056f,.056f,.003f,pale,12)}
            "sapling"->{cylinder(0f,.009f,0f,.051f,.035f,.6f,dark,7);cylinder(0f,.34f,0f,.29f,.04f,.48f,0x6aac76,9);cylinder(0f,.53f,0f,.22f,.015f,.42f,0x89be86,9)}
            "hole"->{oval(0f,.017f,0f,.198f,.025f,.147f,0x795b4f,5,10);for(i in 0..4)oval(.18f+i*.022f,.026f,-.062f+i*.034f,.041f,.029f,.034f,0xb3886a,4,8);oval(-.11f,.029f,.041f,.055f,.037f,.044f,0x9d9f9d,4,7)}
            "stone"->{oval(0f,.008f,0f,.106f,.078f,.09f,0xa19fa5,5,8);oval(.09f,.015f,.054f,.068f,.052f,.057f,0xc2bab1,5,8)}
            "flower"->{for(i in -1..1){val h=.12f+(1-abs(i))*.067f;val x=i*.055f;cylinder(x,.002f,0f,.008f,.006f,h,0x628b66,6);bloom(x,h,0f,.038f,if(i==0)0xffebbb else pink,0xe0a65f)}}
            "logs"->{for(i in -1..1){val y=.036f+if(i==0).057f else 0f;val x=i*.062f;beam(x,y,0f,.066f,.065f,.27f,dark);for(z in listOf(-.139f,.139f))beam(x,y+.006f,z,.054f,.052f,.011f,pale)}}
            "top"->{cylinder(0f,.008f,0f,.012f,.061f,.055f,wood,12);cylinder(0f,.063f,0f,.061f,.078f,.028f,0x68a9ae,12);cylinder(0f,.091f,0f,.078f,.037f,.033f,pink,12);cylinder(0f,.124f,0f,.014f,.013f,.055f,pale,8)}
            "bedroll"->{beam(0f,.02f,0f,.54f,.065f,.75f,0xc6adcb);beam(0f,.083f,-.25f,.44f,.042f,.18f,0xf5ddcb)}
            "axe","spade"->{beam(0f,.009f,0f,.037f,.34f,.034f,dark);beam(if(kind=="axe").06f else 0f,.307f,0f,if(kind=="axe").15f else .12f,.105f,.047f,0x9aa9aa)}
        }
    }.geometry()

    fun butterfly():Geometry=Builder().apply{
        sphere(0f,0f,0f,.026f,.018f,.079f,0x6b454f)
        for(side in listOf(-1f,1f)){
            sphere(side*.080f,0f,-.026f,.088f,.016f,.069f,0xffb760,0xf17b76)
            sphere(side*.057f,0f,.057f,.060f,.015f,.047f,0xffd57c,0xf48d7e)
        }
    }.geometry()

    /** A copper-green leaf on a tiny host-placed saucer; room units, y=0. */
    fun leafSouvenir():Geometry=Builder().apply{
        ceramic(0f,.003f,0f,arrayOf(0f to 0f,.15f to 0f,.218f to .026f,.204f to .044f,
            .187f to .043f,.171f to .023f,0f to .023f),intArrayOf(0xb7856c,0xdfb095,0xe9c9ac,0xffe5c3,0xf1d4ad,0xf8edce),20)
        // A leaf with a cambered spine and small veins, rather than a green oval decal.
        fun leaf(t:Float,u:Float,rise:Float=0f):FloatArray{
            val spread=.093f*sin(PI.toFloat()*t).coerceAtLeast(0f).pow(.77f)
            val width=if(u<0f).89f else 1.08f
            return floatArrayOf(.030f*sin(t*PI.toFloat())+u*spread*width,
                .038f+.022f*sin(t*PI.toFloat())-.007f*abs(u)+rise,-.145f+.316f*t)
        }
        for(i in 0..7){
            val t=i/8f;val nt=(i+1)/8f
            for(side in listOf(-1f,1f)){
                val c=if(side<0f)0xa7b96f else 0xc6ce7e
                val a=leaf(t,0f);val b=leaf(nt,0f);val l=leaf(t,side);val n=leaf(nt,side)
                if(side<0f){if(i>0)tri(a,l,b,c);if(i<7)tri(l,n,b,c)}
                else{if(i>0)tri(a,b,l,c);if(i<7)tri(l,b,n,c)}
            }
            val vein=0xd5d79a
            if(i in 1..6){
                tri(leaf(t,-.042f,.0015f),leaf(nt,-.042f,.0015f),leaf(t,.042f,.0015f),vein)
                tri(leaf(t,.042f,.0015f),leaf(nt,-.042f,.0015f),leaf(nt,.042f,.0015f),vein)
                if(i%2!=0)for(side in listOf(-1f,1f))
                    tri(leaf(t,0f,.002f),leaf(nt,side*.8f,.002f),leaf(t+.015f,0f,.002f),vein)
            }
        }
        oval(0f,.039f,-.156f,.009f,.004f,.025f,0x9a8963,4,7)
    }.geometry()

    fun toy(kind:ToyKind):Geometry=Builder().apply{
        when(kind){
            ToyKind.BLOCK->{
                rounded(0f,0f,0f,1f,1f,1f,.15f,0xe9a971)
                rounded(0f,.981f,0f,.67f,.019f,.67f,.008f,0xf9cc91)
                rounded(0f,.211f,.495f,.59f,.596f,.018f,.008f,0xffdfaa)
                puffStar(0f,.51f,.511f,.217f,0xefa2a0,0xe5a481)
                for(i in 0..3)oval(-.21f+i*.14f,.289f,.512f,.018f,.017f,.005f,0xeac392,4,7)
            }
            ToyKind.BALL->stripeBall()
            ToyKind.PLUSH->{
                sphere(0f,.32f,0f,.27f,.30f,.22f,0xd7a17a);sphere(0f,.69f,0f,.32f,.28f,.24f,0xe7b991)
                for(s in listOf(-1f,1f)){sphere(s*.25f,.90f,0f,.13f,.13f,.09f,0xd7a17a);sphere(s*.29f,.32f,0f,.13f,.20f,.12f,0xe7b991)
                    sphere(s*.15f,.13f,.09f,.15f,.13f,.18f,0xd7a17a);sphere(s*.11f,.73f,.21f,.035f,.04f,.025f,0x503d43)}
                sphere(0f,.64f,.22f,.09f,.07f,.06f,0xffe5c8);sphere(0f,.68f,.27f,.035f,.025f,.02f,0x77525a)
                for(s in listOf(-1f,1f)){
                    sphere(s*.18f,.675f,.196f,.049f,.023f,.026f,0xf2a9a3)
                    sphere(s*.084f,.45f,.213f,.091f,.055f,.036f,0xd685a9)
                }
                sphere(0f,.46f,.24f,.047f,.040f,.029f,0xffc5d4)
                for(side in listOf(-1f,1f)){
                    oval(side*.251f,.918f,.068f,.076f,.069f,.021f,0xedb68c)
                    oval(side*.104f,.752f,.255f,.015f,.016f,.008f,0xfff5db,4,8)
                    oval(side*.15f,.092f,.250f,.079f,.049f,.022f,0xeebf9f)
                }
                oval(0f,.24f,.206f,.148f,.136f,.029f,0xf9dcae)
                puffStar(0f,.23f,.237f,.054f,0xe7a8b8,0xf5c5c5)
            }
            ToyKind.CUPCAKE->{
                ceramic(0f,0f,0f,arrayOf(0f to 0f,.321f to 0f,.35f to .055f,.419f to .31f,
                    .431f to .371f,.408f to .394f,0f to .394f),intArrayOf(0xba765f,0xcd8b75,0xe1a88c,0xf1b69a,0xffd6ad,0xf8d2a8),24,.059f)
                sphere(0f,.428f,0f,.45f,.205f,.45f,0xf6a8c0)
                sphere(0f,.596f,0f,.34f,.162f,.34f,0xffc6d7)
                sphere(0f,.737f,0f,.208f,.124f,.205f,0xffe2e4)
                oval(.018f,.875f,.011f,.100f,.080f,.088f,0xe8859d,8,13)
                oval(.036f,.903f,.078f,.033f,.014f,.013f,0xffc8d4,4,8)
                val sprinkles=intArrayOf(0xffe5aa,0xa4d3c1,0xbca9d7)
                for(i in 0..8){
                    val a=i*2f*PI.toFloat()/9f
                    oval(.341f*cos(a),.566f,.341f*sin(a),.025f,.013f,.018f,sprinkles[i%3],4,7)
                }
            }
            ToyKind.DUCK->{
                sphere(0f,.29f,0f,.38f,.28f,.32f,0xffd471)
                sphere(0f,.37f,-.25f,.25f,.18f,.20f,0xffcc64)
                sphere(0f,.60f,.15f,.27f,.27f,.24f,0xffe69d)
                sphere(0f,.51f,.397f,.17f,.08f,.13f,0xf7a780)
                for(s in listOf(-1f,1f)){
                    sphere(s*.29f,.31f,-.04f,.135f,.15f,.22f,0xf8b862)
                    oval(s*.344f,.33f,.042f,.088f,.087f,.095f,0xffd67f)
                    sphere(s*.11f,.64f,.36f,.026f,.037f,.023f,0x382d46)
                    oval(s*.104f,.658f,.382f,.010f,.010f,.007f,0xfffaec,4,7)
                    oval(s*.164f,.563f,.304f,.038f,.020f,.015f,0xf3a68f)
                }
                oval(0f,.486f,.424f,.112f,.026f,.096f,0xf19b78)
                oval(0f,.747f,.22f,.064f,.016f,.050f,0xffe9b7)
            }
            ToyKind.STAR->{
                puffStar(0f,.368f,0f,.454f,0xffd884,0xe5ae78)
                for(s in listOf(-1f,1f)){
                    oval(s*.103f,.418f,.106f,.024f,.033f,.017f,0x584754)
                    oval(s*.103f-.005f,.431f,.122f,.009f,.010f,.006f,0xffefdb,4,7)
                    oval(s*.155f,.362f,.100f,.032f,.016f,.012f,0xf4a0a0)
                }
                oval(0f,.347f,.111f,.025f,.017f,.013f,0x744c55,5,9)
            }
            ToyKind.GIFT->{
                rounded(0f,0f,0f,.82f,.65f,.82f,.064f,0xb6abed);rounded(0f,.645f,0f,.88f,.139f,.88f,.049f,0xd0bef6)
                for(sign in listOf(-1f,1f)){
                    rounded(0f,.024f,sign*.414f,.126f,.630f,.016f,.007f,0xffdad2)
                    rounded(sign*.414f,.024f,0f,.016f,.630f,.126f,.007f,0xffdad2)
                    rounded(0f,.643f,sign*.442f,.121f,.124f,.015f,.006f,0xffe0d7)
                    rounded(sign*.442f,.643f,0f,.015f,.124f,.121f,.006f,0xffe0d7)
                    oval(sign*.147f,.840f,-.009f,.153f,.070f,.09f,0xe5a9c1)
                    oval(sign*.16f,.868f,.046f,.091f,.025f,.033f,0xffd2dd)
                }
                rounded(0f,.777f,0f,.125f,.015f,.88f,.006f,0xffe0d7)
                rounded(0f,.777f,0f,.88f,.015f,.125f,.006f,0xffe0d7)
                oval(0f,.863f,.024f,.078f,.060f,.078f,0xf8bccb)
                rounded(.223f,.536f,.423f,.183f,.112f,.015f,.007f,0xffefd9)
                paw(.223f,.585f,.434f,.044f,0xcf9caa)
            }
            ToyKind.IMPORTED->box(0f,0f,0f,.8f,.8f,.8f,0xb6a6d9)
        }
    }.geometry()
}
