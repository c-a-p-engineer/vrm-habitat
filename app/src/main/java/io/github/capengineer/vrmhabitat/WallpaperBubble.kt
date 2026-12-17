package io.github.capengineer.vrmhabitat
import android.graphics.*
import android.opengl.GLES20.*
import android.opengl.GLUtils
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** One small cached texture, drawn after furniture/avatar passes. */
internal class WallpaperBubble {
    private var program=0
    private var tex=0
    private var cached=""
    private var pixelWidth=0
    private var pixelHeight=0
    private var attr=-1
    private var opacity=-1
    private var sampler=-1
    private val quad=ByteBuffer.allocateDirect(64).order(ByteOrder.nativeOrder()).asFloatBuffer()
    private fun init(){
        fun compile(type:Int,s:String):Int {
            val id=glCreateShader(type);glShaderSource(id,s);glCompileShader(id)
            val ok=IntArray(1);glGetShaderiv(id,GL_COMPILE_STATUS,ok,0);check(ok[0]==GL_TRUE){glGetShaderInfoLog(id)};return id
        }
        val a=compile(GL_VERTEX_SHADER,"attribute vec4 aP; varying vec2 vUV; void main(){gl_Position=vec4(aP.xy,0.,1.);vUV=aP.zw;}")
        val b=compile(GL_FRAGMENT_SHADER,"precision mediump float; varying vec2 vUV; uniform sampler2D uTex; uniform float uAlpha; void main(){gl_FragColor=texture2D(uTex,vUV)*uAlpha;}")
        program=glCreateProgram();glAttachShader(program,a);glAttachShader(program,b);glLinkProgram(program);glDeleteShader(a);glDeleteShader(b)
        val ok=IntArray(1);glGetProgramiv(program,GL_LINK_STATUS,ok,0);check(ok[0]==GL_TRUE){glGetProgramInfoLog(program)}
        attr=glGetAttribLocation(program,"aP");opacity=glGetUniformLocation(program,"uAlpha");sampler=glGetUniformLocation(program,"uTex")
        glGenTextures(1,ok,0);tex=ok[0]
    }
    private fun upload(text:String){
        val count=IslandActionEmoji.glyphCount(text)
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize=48f
            typeface=Typeface.create("sans-serif",Typeface.NORMAL)
            textAlign=Paint.Align.CENTER
        }
        val bounds=Rect()
        paint.getTextBounds(text,0,text.length,bounds)
        val fm=paint.fontMetrics
        pixelWidth=maxOf(kotlin.math.ceil(paint.measureText(text)).toInt(),bounds.width())+24
        pixelWidth=pixelWidth.coerceAtLeast(if(count==1)74 else 108)
        pixelHeight=maxOf(74,bounds.height()+16)
        val bmp=Bitmap.createBitmap(pixelWidth,pixelHeight,Bitmap.Config.ARGB_8888)
        val c=Canvas(bmp);val w=pixelWidth.toFloat();val h=pixelHeight.toFloat()
        val radius=if(count==1)h*.46f else 24f
        paint.color=0xffb593c5.toInt();c.drawRoundRect(2f,3f,w-2f,h-3f,radius,radius,paint)
        paint.color=0xfffffaf1.toInt();c.drawRoundRect(5f,6f,w-5f,h-6f,radius-3f,radius-3f,paint)
        paint.color=0xff392641.toInt()
        val centerY=if(bounds.height()>0)(bounds.top+bounds.bottom)*.5f else (fm.ascent+fm.descent)*.5f
        c.drawText(text,w*.5f,h*.5f-centerY,paint)
        glBindTexture(GL_TEXTURE_2D,tex);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GL_TEXTURE_2D,0,bmp,0);bmp.recycle();cached=text
    }
    fun draw(text:String,alpha:Float,headX:Float,headY:Float,aspect:Float){
        if(alpha<=0f||IslandActionEmoji.glyphCount(text)==0||aspect<=0f||headX !in -1f..1f||headY !in -.67f.. .79f)return
        if(program==0)init()
        glActiveTexture(GL_TEXTURE0);if(text!=cached)upload(text)
        val naturalHeight=.20f
        val width=(naturalHeight*pixelWidth/pixelHeight/aspect).coerceAtMost(.84f)
        val height=width*aspect*pixelHeight/pixelWidth
        val left=(headX-width*.5f).coerceIn(-.94f,.94f-width)
        val bottom=(headY+.12f).coerceIn(-.44f,.88f-height)
        quad.clear();quad.put(left).put(bottom).put(0f).put(1f)
            .put(left+width).put(bottom).put(1f).put(1f)
            .put(left).put(bottom+height).put(0f).put(0f)
            .put(left+width).put(bottom+height).put(1f).put(0f);quad.position(0)
        glDisable(GL_DEPTH_TEST);glEnable(GL_BLEND);glBlendFunc(GL_ONE,GL_ONE_MINUS_SRC_ALPHA);glUseProgram(program)
        glBindTexture(GL_TEXTURE_2D,tex);glUniform1i(sampler,0);glUniform1f(opacity,alpha)
        glBindBuffer(GL_ARRAY_BUFFER,0);glEnableVertexAttribArray(attr);glVertexAttribPointer(attr,4,GL_FLOAT,false,16,quad)
        glDrawArrays(GL_TRIANGLE_STRIP,0,4);glDisableVertexAttribArray(attr);glBindTexture(GL_TEXTURE_2D,0);glDisable(GL_BLEND)
    }
    fun release(){if(tex!=0)glDeleteTextures(1,intArrayOf(tex),0);if(program!=0)glDeleteProgram(program);tex=0;program=0;cached=""}
}
