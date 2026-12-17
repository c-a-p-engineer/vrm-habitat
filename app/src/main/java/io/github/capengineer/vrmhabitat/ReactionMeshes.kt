package io.github.capengineer.vrmhabitat

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Hand-built painter-ordered stickers. Use unlit material and screen facing. */
internal object ReactionMeshes {
    private data class P(val x: Float, val y: Float) {
        operator fun plus(other: P) = P(x + other.x, y + other.y)
        operator fun times(s: Float) = P(x * s, y * s)
    }
    private class Art {
        val xyz = ArrayList<Float>()
        val colors = ArrayList<Int>()
        private fun cross(a: P, b: P, c: P): Float =
            (b.x-a.x)*(c.y-a.y)-(b.y-a.y)*(c.x-a.x)
        fun triangle(a: P, b: P, c: P, color: Int) {
            if (kotlin.math.abs(cross(a, b, c)) < 1e-7f) return
            val ps = if (cross(a, b, c) > 0f) listOf(a,b,c) else listOf(a,c,b)
            for (p in ps) { xyz.add(p.x); xyz.add(p.y); xyz.add(0f) }
            colors.add(0xff000000.toInt() or color)
        }
        fun polygon(shape: List<P>, color: Int) {
            // Ear clip concave shapes, preserving the notch of the heart.
            val area = shape.indices.sumOf { i ->
                val a=shape[i]; val b=shape[(i+1)%shape.size]
                (a.x*b.y-a.y*b.x).toDouble()
            }
            val p = (if (area > 0.0) shape else shape.asReversed()).toMutableList()
            fun within(a: P, b: P, c: P, point: P) =
                cross(a,b,point)>1e-6f && cross(b,c,point)>1e-6f && cross(c,a,point)>1e-6f
            while (p.size > 3) {
                val ear = p.indices.firstOrNull { i ->
                    val before=(i+p.size-1)%p.size; val after=(i+1)%p.size
                    cross(p[before],p[i],p[after])>1e-7f && p.indices.none { j ->
                        j!=i && j!=before && j!=after && within(p[before],p[i],p[after],p[j])
                    }
                } ?: break
                triangle(p[(ear+p.size-1)%p.size],p[ear],p[(ear+1)%p.size],color)
                p.removeAt(ear)
            }
            if (p.size==3) triangle(p[0],p[1],p[2],color)
        }
        fun ellipse(x: Float,y: Float,rx: Float,ry: Float,color: Int,n: Int=14) {
            val origin = P(x,y)
            fun edge(i: Int): P {
                val a=i*(2f*PI.toFloat()/n)
                return P(x+rx*cos(a),y+ry*sin(a))
            }
            for (i in 0 until n) triangle(origin,edge(i),edge(i+1),color)
        }
        fun stroke(ps: List<P>, radius: Float, color: Int) {
            for (i in 0 until ps.size-1) {
                val a=ps[i]; val b=ps[i+1]
                val k=kotlin.math.hypot(b.x-a.x,b.y-a.y)
                if (k < 1e-6f) continue
                val n=P((a.y-b.y)/k*radius,(b.x-a.x)/k*radius)
                triangle(a+n,a+n*(-1f),b+n,color)
                triangle(a+n*(-1f),b+n*(-1f),b+n,color)
            }
            for (p in ps) ellipse(p.x,p.y,radius,radius,color,10)
        }
        fun geometry(): Geometry {
            val normals = FloatArray(xyz.size)
            for (i in 2 until normals.size step 3) normals[i] = 1f
            return Geometry(xyz.toFloatArray(), colors.toIntArray(), normals)
        }
    }
    private fun bezier(a:P,b:P,c:P,d:P,i:Int,n:Int): P {
        val t=i.toFloat()/n; val u=1f-t
        return a*(u*u*u) + b*(3f*u*u*t) + c*(3f*u*t*t) + d*(t*t*t)
    }
    private fun heartPath(): List<P> {
        val half=buildList {
            val notch=P(0f,.25f); val lobe=P(-.30f,.46f); val side=P(-.49f,.20f); val tip=P(0f,-.46f)
            for(i in 0 until 9) add(bezier(notch,P(-.09f,.43f),P(-.21f,.49f),lobe,i,9))
            for(i in 0 until 9) add(bezier(lobe,P(-.44f,.44f),P(-.51f,.32f),side,i,9))
            for(i in 0..14) add(bezier(side,P(-.46f,-.03f),P(-.18f,-.31f),tip,i,14))
        }
        return half + half.subList(1,half.size-1).asReversed().map { P(-it.x,it.y) }
    }
    private fun star(x:Float,y:Float,r:Float):List<P> =
        List(8) { i ->
            val a=PI.toFloat()/2f+i*PI.toFloat()/4f
            val ray=r*(if(i%2==0)1f else .34f)
            P(x+cos(a)*ray,y+sin(a)*ray)
        }
    private fun heart() = Art().apply {
        val heart=heartPath()
        polygon(heart.map { it*1.06f+P(.013f,-.037f) },0x9b6379)
        polygon(heart,0x702d50)
        polygon(heart.map { it*.918f+P(0f,.007f) },0xff9ab2)
        polygon(heart.map { it*.793f+P(0f,.021f) },0xf95e96)
        ellipse(-.258f,.297f,.081f,.052f,0xffe7e9)
        ellipse(-.152f,.342f,.033f,.027f,0xffedf1)
    }.geometry()
    private fun anger() = Art().apply {
        val arm=(0..8).map { i ->
            val a=P(.446f,.135f); val b=P(.21f,.100f); val c=P(.125f,.19f); val d=P(.145f,.43f)
            bezier(a,b,c,d,i,8)
        }
        for (q in 0..3) {
            val p=arm.map { a -> when(q) { 0->a; 1->P(-a.y,a.x); 2->P(-a.x,-a.y); else->P(a.y,-a.x) } }
            stroke(p,.071f,0x88334d)
            stroke(p.map { it+P(-.007f,.014f) },.048f,0xff6476)
            ellipse(p[3].x-.011f,p[3].y+.022f,.019f,.015f,0xffc3c7,10)
        }
    }.geometry()
    private fun sparkle() = Art().apply {
        polygon(star(-.075f,-.010f,.48f),0xa06838)
        polygon(star(-.075f,.008f,.422f),0xffc96a)
        polygon(star(-.083f,.026f,.286f),0xffe8a8)
        polygon(star(.359f,.314f,.144f),0xc38858)
        polygon(star(.359f,.319f,.116f),0xffe6a8)
        ellipse(.311f,-.350f,.051f,.050f,0xf5a95a,12)
    }.geometry()
    private fun snooze() = Art().apply {
        val strokes = listOf(
            listOf(P(-.48f,-.01f),P(-.18f,-.01f),P(-.47f,-.27f),P(-.16f,-.27f)),
            listOf(P(-.055f,.17f),P(.17f,.17f),P(-.046f,-.043f),P(.182f,-.043f)),
            listOf(P(.276f,.358f),P(.466f,.358f),P(.286f,.189f),P(.474f,.189f))
        )
        for ((i, z) in strokes.withIndex()) {
            val r=.055f-i*.006f
            stroke(z,r,0x525d8b)
            stroke(z.map { it+P(-.003f,.009f) },r*.66f,listOf(0xcfddff,0xdbe3ff,0xf2e9ff)[i])
        }
    }.geometry()
    fun mesh(icon: ReactionIcon): Geometry = when (icon) {
        ReactionIcon.HEART -> heart()
        ReactionIcon.ANGRY -> anger()
        ReactionIcon.SPARKLE -> sparkle()
        ReactionIcon.ZZZ -> snooze()
    }
}
