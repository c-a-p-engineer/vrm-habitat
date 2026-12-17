package io.github.capengineer.vrmhabitat
import kotlin.math.*

/** Original quest props; +Z is the legible side, ground is y=0. */
internal object IslandDelightProps {
    val kinds=setOf("fruit","nuts","caught_fish","drift_bottle","drift_letter","wind_chime","gift_box","island_rod")
    fun mesh(kind:String):Geometry? {
        if(kind !in kinds)return null
        return Mesh().apply{
            when(kind){
                "island_rod" -> {
                    tube(0f,.004f,0f,.021f,.018f,.18f,0x8e5f46)
                    tube(0f,.18f,0f,.014f,.004f,.56f,0xb79463)
                    tube(.015f,.39f,.006f,.0025f,.0025f,.34f,0x9badad,5)
                    orb(.015f,.385f,.006f,.024f,.032f,.022f,0xf4978a,8,5)
                }
                "fruit" -> {
                    orb(0f,.113f,0f,.111f,.112f,.093f,0xe77466)
                    orb(-.043f,.157f,.004f,.070f,.066f,.067f,0xed8c72)
                    orb(.041f,.159f,.004f,.067f,.064f,.066f,0xe77c60)
                    tube(0f,.191f,0f,.015f,.011f,.064f,0x795d46,7)
                    leaf(.007f,.228f,.002f,.108f,.042f,.024f,0x679b53,0xa1c06c)
                }
                "nuts" -> {
                    for((x,z,h) in listOf(Triple(-.055f,.037f,.112f),Triple(.059f,-.018f,.130f))){
                        orb(x,h*.44f,z,.065f,h*.45f,.060f,0xc4885c)
                        orb(x,h*.78f,z,.071f,.043f,.065f,0x83553d)
                        tube(x,h+.007f,z,.009f,.007f,.037f,0x876143,7)
                        for(delta in listOf(-.038f,0f,.038f)){
                            orb(x+delta,h*.83f,z+.053f,.014f,.016f,.008f,0xaa7957,6,3)
                        }
                    }
                }
                "caught_fish" -> {
                    orb(-.030f,.073f,0f,.168f,.065f,.041f,0x72b6c4)
                    orb(-.043f,.049f,.002f,.132f,.036f,.039f,0xbadddc)
                    fin(P(.093f,.077f,0f),P(.240f,.146f,0f),P(.218f,.025f,0f),0x6593aa)
                    fin(P(-.026f,.121f,0f),P(.052f,.171f,0f),P(.108f,.103f,0f),0x659bb0)
                    for(side in listOf(-1,1)){
                        orb(-.137f,.091f,side*.034f,.024f,.022f,.010f,0xfbf4cc,7,4)
                        orb(-.141f,.093f,side*.042f,.013f,.013f,.007f,0x325265,7,4)
                    }
                    orb(-.182f,.065f,.006f,.012f,.007f,.013f,0x426b80,7,4)
                }
                "drift_bottle" -> {
                    // Pale sea-glass bottle with visibly white rolled paper and teal cord.
                    tube(0f,.004f,0f,.063f,.074f,.052f,0x78bab1)
                    tube(0f,.055f,0f,.074f,.074f,.108f,0xa0d1c6,14)
                    tube(0f,.164f,0f,.074f,.033f,.041f,0x9ed1c6,14)
                    tube(0f,.200f,0f,.033f,.034f,.042f,0x87c2bc,14)
                    tube(0f,.234f,0f,.042f,.041f,.020f,0x9bd8cb,14)
                    tube(0f,.247f,0f,.031f,.032f,.052f,0xc08a59,10)
                    orb(-.014f,.111f,.068f,.043f,.047f,.010f,0xffeec9,10,5)
                    orb(-.016f,.111f,.079f,.019f,.011f,.003f,0x5e8582,7,4)
                    tube(0f,.202f,0f,.036f,.037f,.016f,0x477d82,14)
                    orb(.028f,.206f,.035f,.019f,.016f,.016f,0x4a8a92,7,4)
                }
                "drift_letter" -> {
                    box(0f,.009f,0f,.246f,.157f,.016f,0xfaf0cd)
                    tri(P(-.120f,.156f,.011f),P(.120f,.156f,.011f),P(0f,.064f,.013f),0xe4c99c)
                    orb(0f,.081f,.017f,.027f,.025f,.007f,0x5f9da6,9,6)
                    leaf(-.084f,.034f,.011f,.056f,.018f,.004f,0x8caf70,0x80a968)
                }
                "wind_chime" -> {
                    tube(0f,.245f,0f,.005f,.005f,.078f,0xc19d71,6)
                    orb(0f,.201f,0f,.091f,.074f,.067f,0xa9d4d7)
                    tube(0f,.126f,0f,.086f,.083f,.021f,0x719fb9,14)
                    tube(0f,.011f,0f,.004f,.004f,.133f,0xa87959,6)
                    orb(0f,.124f,0f,.017f,.015f,.017f,0xc69672,8,4)
                    box(.014f,.001f,.014f,.044f,.084f,.009f,0xeab1aa)
                    box(.014f,.013f,.021f,.031f,.027f,.004f,0xd88283)
                }
                "gift_box" -> {
                    box(0f,0f,0f,.213f,.137f,.195f,0xe7aa8e)
                    box(0f,.126f,0f,.231f,.042f,.211f,0xf4c1a1)
                    box(0f,0f,0f,.039f,.166f,.217f,0x69abb1)
                    box(0f,.168f,0f,.238f,.012f,.045f,0x6bacb1)
                    for(x in listOf(-.046f,.046f))orb(x,.193f,0f,.052f,.022f,.034f,0x7fbcc1,10,5)
                    orb(0f,.197f,0f,.022f,.016f,.024f,0x5599a5,10,5)
                }
            }
        }.build()
    }

    private data class P(val x:Float,val y:Float,val z:Float){
        operator fun minus(b:P)=P(x-b.x,y-b.y,z-b.z)
        fun cross(b:P)=P(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x)
        fun unit():P{val l=sqrt(x*x+y*y+z*z).coerceAtLeast(.000001f);return P(x/l,y/l,z/l)}
    }
    private class Mesh {
        val xyz=ArrayList<Float>();val normals=ArrayList<Float>();val colors=ArrayList<Int>()
        fun tri(a:P,b:P,c:P,color:Int,na:P?=null,nb:P?=null,nc:P?=null){
            val face=(b-a).cross(c-a).unit()
            for((p,n) in listOf(a to (na?:face),b to (nb?:face),c to (nc?:face))){
                xyz.add(p.x);xyz.add(p.y);xyz.add(p.z)
                normals.add(n.x);normals.add(n.y);normals.add(n.z)
            }
            colors.add(color or 0xff000000.toInt())
        }
        fun fin(a:P,b:P,c:P,color:Int){
            // Thin bevel, not coplanar double triangles.
            val p=P((a.x+b.x+c.x)/3,(a.y+b.y+c.y)/3,.009f)
            val q=P(p.x,p.y,-p.z)
            tri(a,c,p,color);tri(c,b,p,color);tri(b,a,p,color)
            tri(a,q,c,color);tri(c,q,b,color);tri(b,q,a,color)
        }
        fun leaf(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,body:Int,vein:Int){
            val a=P(x,y,z);val b=P(x+w*.58f,y+h*.23f,z-d)
            val c=P(x+w,y+h,z);val e=P(x+w*.59f,y+h*.83f,z+d)
            val ridge=P(x+w*.48f,y+h*.52f,z+.011f)
            tri(a,ridge,b,body);tri(b,ridge,c,vein);tri(c,ridge,e,body);tri(e,ridge,a,vein)
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,color:Int){
            val p=Array(8){i->P(x+(if(i and 1==0)-w else w)/2,y+if(i and 2==0)0f else h,z+(if(i and 4==0)-d else d)/2)}
            for(f in faces){tri(p[f[0]],p[f[1]],p[f[2]],color);tri(p[f[0]],p[f[2]],p[f[3]],color)}
        }
        fun orb(x:Float,y:Float,z:Float,rx:Float,ry:Float,rz:Float,color:Int,segs:Int=12,rows:Int=7){
            val p=Array(rows+1){i->Array(segs){j->
                val a=PI.toFloat()*i/rows;val b=2f*PI.toFloat()*j/segs
                val s=if(i==0||i==rows)0f else sin(a)
                val xx=s*cos(b);val yy=cos(a);val zz=s*sin(b)
                P(x+rx*xx,y+ry*yy,z+rz*zz) to P(xx/rx,yy/ry,zz/rz).unit()
            }}
            for(i in 0 until rows)for(j in 0 until segs){
                val k=(j+1)%segs;val(a,na)=p[i][j];val(b,nb)=p[i][k];val(c,nc)=p[i+1][j];val(d,nd)=p[i+1][k]
                if(i>0)tri(a,b,c,color,na,nb,nc)
                if(i<rows-1)tri(b,d,c,color,nb,nd,nc)
            }
        }
        fun tube(x:Float,y:Float,z:Float,r:Float,s:Float,h:Float,color:Int,n:Int=10){
            fun p(r:Float,i:Int,y:Float):P{val a=2f*PI.toFloat()*i/n;return P(x+r*cos(a),y,z+r*sin(a))}
            fun nn(i:Int):P{ val a=2f*PI.toFloat()*i/n;return P(cos(a),(r-s)/h,sin(a)).unit() }
            for(i in 0 until n){
                val a=p(r,i,y);val b=p(r,i+1,y); val c=p(s,i,y+h);val d=p(s,i+1,y+h)
                val na=nn(i);val nb=nn(i+1)
                tri(a,c,b,color,na,na,nb);tri(b,c,d,color,nb,na,nb)
                tri(P(x,y,z),a,b,color);tri(P(x,y+h,z),d,c,color)
            }
        }
        fun build()=Geometry(xyz.toFloatArray(),colors.toIntArray(),normals.toFloatArray())
    }
    private val faces=arrayOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),
        intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3))
}
