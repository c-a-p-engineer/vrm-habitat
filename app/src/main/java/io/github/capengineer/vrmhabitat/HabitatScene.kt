package io.github.capengineer.vrmhabitat

import android.graphics.*
import kotlin.math.*

/** CPU raster preview: orthographic projection and depth-sorted flat triangles. */
class HabitatScene {
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val path=Path()
    private var model:Geometry?=null
    private var sx=FloatArray(0);private var sy=FloatArray(0);private var z=FloatArray(0)
    private var order=IntArray(0)
    private var shade=IntArray(0)
    fun setModel(value:Geometry?){
        model=value
        val n=value?.triangleCount?:0
        sx=FloatArray(n*3);sy=FloatArray(n*3);z=FloatArray(n)
        order=IntArray(n){it};shade=IntArray(n)
    }
    fun draw(c:Canvas,seconds:Float,sinceTouch:Float){
        val w=c.width.toFloat();val h=c.height.toFloat()
        if(w<=0||h<=0)return
        paint.shader=LinearGradient(0f,0f,0f,h,0xffd9f4f0.toInt(),0xfff8eedc.toInt(),Shader.TileMode.CLAMP)
        c.drawRect(0f,0f,w,h,paint);paint.shader=null
        val floor=h*.82f
        paint.color=0xff9acfc0.toInt();c.drawOval(-w*.25f,floor-h*.11f,w*1.25f,h*1.1f,paint)
        val size=min(w*.55f,h*.49f)
        val p=Behavior.pose(seconds,sinceTouch)
        val cx=w*(.5f+p.x)
        paint.color=0x350f4540;c.drawOval(cx-size*.36f,floor-size*.055f,cx+size*.36f,floor+size*.055f,paint)
        val g=model
        if(g==null){
            paint.color=0xff368f80.toInt();paint.textAlign=Paint.Align.CENTER;paint.textSize=min(w*.045f,36f)
            c.drawText("VRM Habitat",w*.5f,h*.5f,paint)
            return
        }
        val cosY=cos(p.yaw);val sinY=sin(p.yaw)
        val a=g.xyz
        for(i in 0 until g.triangleCount){
            val k=i*9
            var depth=0f
            for(j in 0..2){
                val x=a[k+j*3];val y=a[k+j*3+1]*p.squash;val zz=a[k+j*3+2]
                val rx=x*cosY+zz*sinY;val rz=-x*sinY+zz*cosY
                sx[i*3+j]=cx+rx*size
                sy[i*3+j]=floor-(y+p.jump)*size+rz*size*.10f
                depth+=rz
            }
            z[i]=depth
            val x1=sx[i*3+1]-sx[i*3];val y1=sy[i*3+1]-sy[i*3]
            val x2=sx[i*3+2]-sx[i*3];val y2=sy[i*3+2]-sy[i*3]
            val light=if(x1*y2-y1*x2<0) .94f else .78f
            val col=g.colors[i]
            shade[i]=Color.rgb((Color.red(col)*light).toInt(),(Color.green(col)*light).toInt(),(Color.blue(col)*light).toInt())
            order[i]=i
        }
        sort(0,order.lastIndex)
        for(i in order){
            val k=i*3
            path.reset();path.moveTo(sx[k],sy[k]);path.lineTo(sx[k+1],sy[k+1]);path.lineTo(sx[k+2],sy[k+2]);path.close()
            paint.color=shade[i];c.drawPath(path,paint)
        }
    }
    private fun sort(lo:Int,hi:Int){
        if(lo>=hi)return
        var i=lo;var j=hi;val pivot=z[order[(lo+hi) ushr 1]]
        while(i<=j){
            while(z[order[i]]<pivot)i++
            while(z[order[j]]>pivot)j--
            if(i<=j){val t=order[i];order[i]=order[j];order[j]=t;i++;j--}
        }
        if(lo<j)sort(lo,j)
        if(i<hi)sort(i,hi)
    }
}
