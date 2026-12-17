package io.github.capengineer.vrmhabitat

import kotlin.math.*

/** Distinct, grounded building silhouettes. Zero translation in model units; +Z faces the resident. */
internal object StarterProps {
    enum class Kind(val key:String){ SITE("site_markers"), POSTS("shelter_posts"), SHELTER("rain_shelter") }
    fun mesh(kind:String):Geometry? {
        val key=Kind.entries.firstOrNull{it.key==kind}?:return null
        return Mesh().apply{
            when(key) {
                Kind.SITE -> {
                    // Amber stakes around the selected footprint, not a wall or a roof.
                    for(x in listOf(-.41f,.41f))for(z in listOf(-.31f,.31f)){
                        box(x,0f,z,.046f,.116f,.046f,0x9c6346)
                        box(x,.083f,z,.052f,.030f,.052f,0xf0ba61)
                    }
                    for(side in listOf(-1,1)) {
                        box(side*.41f,.030f,0f,.010f,.011f,.62f,0xeabb72)
                        box(0f,.031f,side*.31f,.82f,.011f,.010f,0xeabb72)
                    }
                    val sx=-.18f
                    box(sx,0f,.40f,.035f,.217f,.031f,0x86594f)
                    box(sx,.138f,.416f,.23f,.115f,.037f,0xf3d49d)
                    box(sx,.176f,.439f,.144f,.036f,.005f,0x5b8875)
                    box(sx,.147f,.439f,.067f,.014f,.005f,0x9c7653)
                }
                Kind.POSTS,Kind.SHELTER -> {
                    val done=key==Kind.SHELTER
                    // Split-height four-post silhouette; raised front keeps the occupant visible.
                    for(side in listOf(-1,1))for(front in listOf(false,true)){
                        val x=side*.34f;val h=if(front).715f else .479f
                        val z=if(front).28f else -.29f
                        box(x,0f,z,.039f,h,.040f,0x9c7255)
                        box(x,h-.095f,z,.047f,.035f,.047f,0xcfa575)
                    }
                    box(0f,.662f,.28f,.77f,.038f,.039f,0xbb8d66)
                    box(0f,.432f,-.29f,.77f,.038f,.039f,0xbb8d66)
                    if(done){
                        for(i in 0..8){
                            val l=-.45f+.1f*i;val r=l+.1f
                            fun edge(x:Float,z:Float,y:Float)=P(x,y-.034f*(1f-cos(x/.45f*PI.toFloat()/2f)),z)
                            val a=edge(l,-.386f,.48f);val b=edge(r,-.386f,.48f)
                            val c=edge(l,.374f,.733f);val d=edge(r,.374f,.733f)
                            val color=when(i){0,8->0xf8deb1; in 3..5->0x7bbdb7;else->0xa2d6c4}
                            tri(a,c,b,color);tri(b,c,d,color)
                            // One cloth surface with a rolled fabric lip beneath the leading edge.
                            val e=P(c.x,c.y-.054f,c.z+.012f);val f=P(d.x,d.y-.054f,d.z+.012f)
                            tri(c,e,d,0x51958e);tri(d,e,f,0x51958e)
                        }
                        // A slate drip strip and dry ground tucked beneath the fabric exclude walls.
                        box(.06f,.004f,.012f,.65f,.009f,.49f,0xb7ab87)
                        box(.00f,.003f,-.367f,.80f,.014f,.045f,0x9fb2ab)
                    }
                }
            }
        }.geometry()
    }

    private data class P(val x:Float,val y:Float,val z:Float){
        operator fun minus(b:P)=P(x-b.x,y-b.y,z-b.z)
        fun cross(b:P)=P(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x)
    }
    private class Mesh{
        val coordinates=ArrayList<Float>()
        val colors=ArrayList<Int>()
        val normals=ArrayList<Float>()
        fun tri(a:P,b:P,c:P,color:Int){
            val n=(b-a).cross(c-a)
            val length=sqrt(n.x*n.x+n.y*n.y+n.z*n.z).coerceAtLeast(.000001f)
            for(p in listOf(a,b,c)){
                coordinates.add(p.x);coordinates.add(p.y);coordinates.add(p.z)
                normals.add(n.x/length);normals.add(n.y/length);normals.add(n.z/length)
            }
            colors.add(color or 0xff000000.toInt())
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,c:Int){
            val v=Array(8){i->P(x+(if(i and 1==0)-w else w)/2,y+if(i and 2==0)0f else h,z+(if(i and 4==0)-d else d)/2)}
            for(f in BOX_FACES){tri(v[f[0]],v[f[1]],v[f[2]],c);tri(v[f[0]],v[f[2]],v[f[3]],c)}
        }
        fun geometry()=Geometry(coordinates.toFloatArray(),colors.toIntArray(),normals.toFloatArray())
    }
    private val BOX_FACES=arrayOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),
        intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3))
}
