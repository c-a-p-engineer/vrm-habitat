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
        val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=34f;typeface=Typeface.create("sans-serif",Typeface.BOLD)}
        val s=text.replace(Regex("[\\r\\n\\t]+")," ").trim().take(120)
        val first=paint.breakText(s,true,490f,null).coerceAtLeast(1).coerceAtMost(s.length)
        val lines=mutableListOf(s.take(first));val tail=s.drop(first).trimStart()
        if(tail.isNotEmpty()){
            val len=paint.breakText(tail,true,456f,null)
            lines+=if(len<tail.length)tail.take(len)+"…" else tail
        }
        pixelWidth=(lines.maxOf{paint.measureText(it)}+56).toInt().coerceIn(120,560)
        pixelHeight=if(lines.size==1)82 else 126
        val bmp=Bitmap.createBitmap(pixelWidth,pixelHeight,Bitmap.Config.ARGB_8888)
        val c=Canvas(bmp);val w=pixelWidth.toFloat();val h=pixelHeight.toFloat()
        paint.color=0xffb593c5.toInt();c.drawRoundRect(2f,4f,w-2f,h-3f,25f,25f,paint)
        paint.color=0xfffffaf1.toInt();c.drawRoundRect(5f,7f,w-5f,h-7f,22f,22f,paint)
        paint.color=0xff392641.toInt();lines.forEachIndexed{i,line->c.drawText(line,28f,49f+43f*i,paint)}
        glBindTexture(GL_TEXTURE_2D,tex);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GL_TEXTURE_2D,0,bmp,0);bmp.recycle();cached=text
    }
    fun draw(text:String,alpha:Float,headX:Float,headY:Float,aspect:Float){
        if(alpha<=0f||text.isBlank()||aspect<=0f||headX !in -1f..1f||headY !in -.67f.. .79f)return
        if(program==0)init()
        glActiveTexture(GL_TEXTURE0);if(text!=cached)upload(text)
        val width=(.27f*pixelWidth/pixelHeight/aspect).coerceIn(.38f,1.64f);val height=width*aspect*pixelHeight/pixelWidth
        val left=(headX-width*.5f).coerceIn(-.94f,.94f-width)
        val bottom=(headY+.15f).coerceAtLeast(-.44f)
        if(bottom+height>.88f)return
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
