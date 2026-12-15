package io.github.capengineer.vrmhabitat

import android.graphics.Bitmap
import android.graphics.Color
import android.opengl.GLES20.*
import android.opengl.GLUtils
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** GLES2 flat geometry renderer. Mesh buffers are uploaded only on model changes. */
class GpuScene {
    private var modelProgram=0
    private var bgProgram=0
    private var contactProgram=0
    private var modelRadius=.4f
    private var vbo=0
    private var roomVbo=0
    private var roomVertices=0
    private val toyVbos=IntArray(ToyKind.entries.size)
    private val toyVertices=IntArray(ToyKind.entries.size)
    private val actorMatrix=FloatArray(16)
    private val handWorld=FloatArray(4)
    private var bgVbo=0
    private var texture=0
    private var vertices=0
    private var rig:HumanoidRig?=null
    private val identityPalette=FloatArray(HumanoidRig.COUNT*16).also{for(i in 0 until HumanoidRig.COUNT)Matrix.setIdentityM(it,i*16)}
    private var imageAspect=1f
    private val m=FloatArray(16)
    private val p=FloatArray(16)
    private val mvp=FloatArray(16)
    private fun shader(kind:Int,source:String):Int{
        val id=glCreateShader(kind);glShaderSource(id,source);glCompileShader(id)
        val result=IntArray(1);glGetShaderiv(id,GL_COMPILE_STATUS,result,0)
        check(result[0]==GL_TRUE){glGetShaderInfoLog(id)}
        return id
    }
    private fun program(v:String,f:String):Int{
        val a=shader(GL_VERTEX_SHADER,v);val b=shader(GL_FRAGMENT_SHADER,f)
        val id=glCreateProgram();glAttachShader(id,a);glAttachShader(id,b);glLinkProgram(id)
        val ok=IntArray(1);glGetProgramiv(id,GL_LINK_STATUS,ok,0)
        glDeleteShader(a);glDeleteShader(b);check(ok[0]==GL_TRUE){glGetProgramInfoLog(id)}
        return id
    }
    private fun buffer(n:Int)=ByteBuffer.allocateDirect(n*4).order(ByteOrder.nativeOrder()).asFloatBuffer()
    fun init(){
        modelProgram=program(
            """attribute vec3 aPos; attribute vec3 aNorm; attribute vec3 aColor;
            attribute vec4 aJoint; attribute vec4 aWeight; attribute vec3 aEmission;
            uniform mat4 uMvp; uniform mat4 uModel; uniform mat4 uBones[22];
            varying vec3 vNorm; varying vec3 vColor; varying vec3 vEmission;
            void main(){mat4 skin=uBones[int(aJoint.x)]*aWeight.x+uBones[int(aJoint.y)]*aWeight.y+uBones[int(aJoint.z)]*aWeight.z+uBones[int(aJoint.w)]*aWeight.w;
            gl_Position=uMvp*skin*vec4(aPos,1.0);vNorm=(uModel*skin*vec4(aNorm,0.0)).xyz;vColor=aColor;vEmission=aEmission;}""",
            """precision mediump float; varying vec3 vNorm; varying vec3 vColor; varying vec3 vEmission;
            uniform int uStyle; uniform float uLight;
            void main(){vec3 n=normalize(vNorm);if(!gl_FrontFacing)n=-n;
              vec3 c=clamp(vColor,0.0,1.0);
              vec3 base=pow(c,vec3(2.2));
              vec3 l=normalize(vec3(-0.55,0.65,0.85));
              float ndl=max(dot(n,l),0.0);
              float front=clamp(n.z,0.0,1.0);
              vec3 shaded=base;
              if(uStyle==0){
                // Clearly separated cel bands, cool shadows, warm highlights.
                float b1=smoothstep(0.27,0.31,ndl);
                float b2=smoothstep(0.69,0.73,ndl);
                vec3 shade=mix(vec3(0.42,0.47,0.65),vec3(0.74,0.78,0.91),b1);
                shade=mix(shade,vec3(1.09,1.03,0.96),b2);
                shaded=base*shade*(0.92+0.08*front);
              }else if(uStyle==1){
                // Diffuse matte: continuous broad shading, muted pigments, no specular.
                float grey=dot(c,vec3(0.2126,0.7152,0.0722));
                vec3 matte=pow(mix(c,vec3(grey),0.20),vec3(2.2));
                float diffuse=0.34+0.62*ndl+0.16*front;
                shaded=matte*diffuse*vec3(0.96,0.99,1.04);
              }else if(uStyle==2){
                // Gloss: a narrow specular highlight and a soft rim on the same diffuse base.
                vec3 h=normalize(l+vec3(0.0,0.0,1.0));
                float spec=pow(max(dot(n,h),0.0),26.0);
                float rim=pow(1.0-front,3.0);
                shaded=base*(0.58+0.42*ndl)+vec3(0.68*spec+0.07*rim);
              }
              // Flat is genuinely unlit: original material color, no directional shading.
              float exposure=uStyle==3?1.0:(0.84+0.16*uLight);
              vec3 linear=shaded*exposure+pow(clamp(vEmission,0.0,1.0),vec3(2.2));
              gl_FragColor=vec4(pow(clamp(linear,0.0,1.0),vec3(1.0/2.2)),1.0);}""")
        bgProgram=program(
            """attribute vec2 aPos; varying vec2 uv; void main(){gl_Position=vec4(aPos,0.0,1.0);uv=aPos*0.5+0.5;}""",
            """precision mediump float; varying vec2 uv; uniform int uPreset; uniform float uLight;
            uniform sampler2D uImage; uniform vec2 uCrop; uniform int uHasImage;
            void main(){vec3 c=mix(vec3(0.98,0.94,0.78),vec3(0.62,0.88,0.92),uv.y);
              if(uPreset==0){float ground=0.25+0.05*sin(uv.x*9.0);if(uv.y<ground)c=mix(vec3(0.37,0.69,0.50),vec3(0.67,0.85,0.59),uv.y/ground);}
              if(uPreset==1){c=vec3(0.94,0.83,0.74);if(uv.y<0.25)c=mix(vec3(0.48,0.30,0.21),vec3(0.74,0.57,0.39),uv.y*4.0);else if(uv.x>0.60&&uv.x<0.89&&uv.y>0.58&&uv.y<0.83)c=vec3(0.61,0.82,0.92);}
              if(uPreset==2){c=mix(vec3(0.20,0.11,0.34),vec3(0.03,0.05,0.16),uv.y);vec2 cell=floor(uv*vec2(47.0,73.0));float h=fract(sin(dot(cell,vec2(127.1,311.7)))*43758.54);if(h>0.96&&length(fract(uv*vec2(47.0,73.0))-0.5)<0.10)c=vec3(0.96,0.94,0.83);}
              if(uPreset==3){c=mix(vec3(1.0,0.65,0.34),vec3(0.43,0.38,0.74),uv.y);if(uv.y<0.23)c=vec3(0.38,0.31,0.42);}
              if(uHasImage==1){vec2 q=vec2((uv.x-0.5)*uCrop.x+0.5,1.0-uv.y*uCrop.y);c=texture2D(uImage,q).rgb;}
              if(uPreset!=2)c=mix(vec3(0.07,0.10,0.25),c,uLight);
              gl_FragColor=vec4(c,1.0);}""")
        contactProgram=program(
            """attribute vec2 aPos; varying vec2 uv; void main(){gl_Position=vec4(aPos,0.0,1.0);uv=aPos*0.5+0.5;}""",
            """precision mediump float; varying vec2 uv; uniform vec2 uPoint; uniform float uAspect;
            uniform float uStrength; uniform float uTime; uniform int uPress;
            void main(){vec2 d=(uv-uPoint)*vec2(uAspect,1.0);
              float r=length(d); float a;
              if(uPress==1){vec2 q=d/vec2(0.045,0.075);
                float r1=length(q-vec2(1.3,0.0));float r2=length(q+vec2(1.3,0.0));
                a=0.18*max(1.0-smoothstep(0.45,1.0,r1),1.0-smoothstep(0.45,1.0,r2));}
              else {float radius=0.022+0.045*fract(uTime*1.3);
                a=(1.0-smoothstep(0.003,0.010,abs(r-radius)))*0.62;}
              gl_FragColor=vec4(0.88,0.98,1.0,a*uStrength);}""")
        val ids=IntArray(2);glGenBuffers(2,ids,0);vbo=ids[0];bgVbo=ids[1]
        val q=buffer(8);q.put(floatArrayOf(-1f,-1f,1f,-1f,-1f,1f,1f,1f)).position(0)
        glBindBuffer(GL_ARRAY_BUFFER,bgVbo);glBufferData(GL_ARRAY_BUFFER,32,q,GL_STATIC_DRAW)
        glBindBuffer(GL_ARRAY_BUFFER,0)
        glDisable(GL_CULL_FACE)
    }
    private fun initRoom(){
        if(roomVbo!=0)return
        val ids=IntArray(1+ToyKind.entries.size);glGenBuffers(ids.size,ids,0);roomVbo=ids[0]
        roomVertices=uploadMesh(RoomMeshes.room(),roomVbo)
        for(k in ToyKind.entries){toyVbos[k.ordinal]=ids[k.ordinal+1];if(k!=ToyKind.IMPORTED)toyVertices[k.ordinal]=uploadMesh(RoomMeshes.toy(k),toyVbos[k.ordinal])}
    }
    fun uploadProp(g:Geometry?){initRoom();toyVertices[ToyKind.IMPORTED.ordinal]=if(g==null)0 else uploadMesh(g.copy(rig=null,joints=null,weights=null),toyVbos[ToyKind.IMPORTED.ordinal])}
    fun upload(g:Geometry?){
        vertices=0
        rig=g?.rig
        if(g==null)return
        val a=g.xyz
        modelRadius=.1f
        for(i in a.indices step 3)modelRadius=max(modelRadius,sqrt(a[i]*a[i]+a[i+2]*a[i+2]))
        vertices=uploadMesh(g,vbo)
    }
    private fun uploadMesh(g:Geometry,bufferId:Int):Int{
        val a=g.xyz
        val b=buffer(g.triangleCount*60)
        for(i in 0 until g.triangleCount){
            val k=i*9
            val ux=a[k+3]-a[k];val uy=a[k+4]-a[k+1];val uz=a[k+5]-a[k+2]
            val vx=a[k+6]-a[k];val vy=a[k+7]-a[k+1];val vz=a[k+8]-a[k+2]
            val x=uy*vz-uz*vy;val y=uz*vx-ux*vz;val z=ux*vy-uy*vx
            val len=sqrt(x*x+y*y+z*z).coerceAtLeast(1e-12f)
            val col=g.colors[i]
            for(j in 0..2){
                val v=k+j*3;val q=(i*3+j)*4
                b.put(a[v]);b.put(a[v+1]);b.put(a[v+2])
                val n=g.normals
                val usable=n!=null&&n[v].isFinite()&&n[v+1].isFinite()&&n[v+2].isFinite()&&(n[v]*n[v]+n[v+1]*n[v+1]+n[v+2]*n[v+2])>1e-10f
                if(usable&&n!=null){b.put(n[v]);b.put(n[v+1]);b.put(n[v+2])}else{b.put(x/len);b.put(y/len);b.put(z/len)}
                b.put(Color.red(col)/255f);b.put(Color.green(col)/255f);b.put(Color.blue(col)/255f)
                for(h in 0..3)b.put(g.joints?.get(q+h)?.toFloat()?:0f)
                for(h in 0..3)b.put(g.weights?.get(q+h)?:if(h==0)1f else 0f)
                val e=g.emissive?.get(i)?:0
                b.put(Color.red(e)/255f);b.put(Color.green(e)/255f);b.put(Color.blue(e)/255f)
            }
        }
        b.position(0);glBindBuffer(GL_ARRAY_BUFFER,bufferId);glBufferData(GL_ARRAY_BUFFER,b.capacity()*4,b,GL_STATIC_DRAW)
        glBindBuffer(GL_ARRAY_BUFFER,0)
        check(glGetError()==GL_NO_ERROR){"GPU model upload failed"}
        return g.triangleCount*3
    }
    fun uploadImage(bitmap:Bitmap?){
        if(texture!=0){glDeleteTextures(1,intArrayOf(texture),0);texture=0}
        if(bitmap==null)return
        val ids=IntArray(1);glGenTextures(1,ids,0);texture=ids[0]
        imageAspect=bitmap.width.toFloat()/bitmap.height
        glBindTexture(GL_TEXTURE_2D,texture)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MIN_FILTER,GL_LINEAR);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_MAG_FILTER,GL_LINEAR)
        glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_S,GL_CLAMP_TO_EDGE);glTexParameteri(GL_TEXTURE_2D,GL_TEXTURE_WRAP_T,GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GL_TEXTURE_2D,0,bitmap,0);glBindTexture(GL_TEXTURE_2D,0)
    }
    fun draw(w:Int,h:Int,pose:Pose,settings:SceneSettings,light:Float,time:Float,action:Action,room:RoomFrame?=null){
        if(w<1||h<1)return
        val aspect=w.toFloat()/h
        glViewport(0,0,w,h);glClearColor(0f,0f,0f,1f);glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glDisable(GL_DEPTH_TEST);glUseProgram(bgProgram);glBindBuffer(GL_ARRAY_BUFFER,bgVbo)
        val a=glGetAttribLocation(bgProgram,"aPos");glEnableVertexAttribArray(a);glVertexAttribPointer(a,2,GL_FLOAT,false,8,0)
        glUniform1i(glGetUniformLocation(bgProgram,"uPreset"),settings.backdrop.ordinal)
        glUniform1f(glGetUniformLocation(bgProgram,"uLight"),light)
        glUniform1i(glGetUniformLocation(bgProgram,"uHasImage"),if(texture!=0)1 else 0)
        glActiveTexture(GL_TEXTURE0);glBindTexture(GL_TEXTURE_2D,texture);glUniform1i(glGetUniformLocation(bgProgram,"uImage"),0)
        val cropX=min(1f,aspect/imageAspect);val cropY=min(1f,imageAspect/aspect)
        glUniform2f(glGetUniformLocation(bgProgram,"uCrop"),cropX,cropY)
        glDrawArrays(GL_TRIANGLE_STRIP,0,4);glDisableVertexAttribArray(a)
        glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);glUseProgram(modelProgram)
        val xRange=maxOf(1f,aspect);val yRange=xRange/aspect
        val distance=room?.actor?.d?:6f/HabitatSpace.perspectiveScale(pose.depth)
        val factor=6f/distance
        val near=.12f
        Matrix.frustumM(p,0,-xRange*near/6f,xRange*near/6f,-yRange*near/6f,yRange*near/6f,near,40f)
        Matrix.setIdentityM(m,0)
        val layout=settings.layout()
        val unit=min(xRange,yRange)
        val size=min(xRange*1.46f,yRange*1.30f)*layout.scaleFactor()*(if(room!=null).68f else 1f)
        val floor=-.64f*yRange
        if(room!=null){
            initRoom();Matrix.setIdentityM(m,0);Matrix.translateM(m,0,0f,floor,0f);Matrix.scaleM(m,0,xRange,yRange,1f)
            drawMesh(roomVbo,roomVertices,identityPalette,0,light)
        }
        Matrix.setIdentityM(m,0)
        val projectedRadius=modelRadius*size*factor/(2f*xRange)
        val cx=HabitatSpace.centerX(layout.centerX(pose.x),pose.edge,projectedRadius)
        val foot=HabitatSpace.footY(layout.footY(),pose.depth,pose.lift)
        if(room!=null)Matrix.translateM(m,0,room.actor.x*xRange,floor+pose.jump*size+pose.lift*.8f*yRange,-distance)
        else Matrix.translateM(m,0,cx*xRange*2f/factor,(1f-2f*foot)*yRange/factor+pose.jump*size,-distance)
        Matrix.rotateM(m,0,pose.roll*180f/PI.toFloat(),0f,0f,1f)
        Matrix.rotateM(m,0,pose.yaw*180f/PI.toFloat()+if(rig==null)pose.gazeYaw else 0f,0f,1f,0f)
        if(rig==null)Matrix.rotateM(m,0,pose.gazePitch*.35f,1f,0f,0f)
        Matrix.scaleM(m,0,size*pose.wide,size*pose.squash,size)
        m.copyInto(actorMatrix)
        val palette=rig?.palette(time,action,pose)?:identityPalette
        if(vertices>0)drawMesh(vbo,vertices,palette,settings.style.ordinal,light)
        if(room!=null){
            for(item in room.items){
                val k=item.kind.ordinal;val count=toyVertices[k]
                if(count==0)continue
                Matrix.setIdentityM(m,0)
                val s=item.kind.size*unit
                if(room.held==item.id&&vertices>0){
                    val hand=rig?.handPosition(palette)?:floatArrayOf(.25f,.55f,.15f,1f)
                    Matrix.multiplyMV(handWorld,0,actorMatrix,0,hand,0)
                    Matrix.translateM(m,0,handWorld[0],handWorld[1]-s*.45f,handWorld[2]+s*.12f)
                }else Matrix.translateM(m,0,item.x*xRange,floor+item.elevation*unit,-item.d)
                Matrix.scaleM(m,0,s,s,s)
                drawMesh(toyVbos[k],count,identityPalette,0,light)
            }
        }
        glDisable(GL_DEPTH_TEST)
        if(pose.contact>.01f){
            glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA)
            glUseProgram(contactProgram);glBindBuffer(GL_ARRAY_BUFFER,bgVbo)
            val attr=glGetAttribLocation(contactProgram,"aPos");glEnableVertexAttribArray(attr);glVertexAttribPointer(attr,2,GL_FLOAT,false,8,0)
            glUniform2f(glGetUniformLocation(contactProgram,"uPoint"),(.5f+cx).coerceIn(.03f,.97f),(1f-foot+size*factor/(2f*yRange)*.66f).coerceIn(.07f,.93f))
            glUniform1f(glGetUniformLocation(contactProgram,"uAspect"),aspect)
            glUniform1f(glGetUniformLocation(contactProgram,"uStrength"),pose.contact)
            glUniform1f(glGetUniformLocation(contactProgram,"uTime"),time)
            glUniform1i(glGetUniformLocation(contactProgram,"uPress"),if(action==Action.PRESS)1 else 0)
            glDrawArrays(GL_TRIANGLE_STRIP,0,4);glDisableVertexAttribArray(attr);glBindBuffer(GL_ARRAY_BUFFER,0);glDisable(GL_BLEND)
        }
    }
    private fun drawMesh(id:Int,count:Int,palette:FloatArray,style:Int,light:Float){
        if(count<=0)return
        Matrix.multiplyMM(mvp,0,p,0,m,0)
        glUniformMatrix4fv(glGetUniformLocation(modelProgram,"uMvp"),1,false,mvp,0)
        glUniformMatrix4fv(glGetUniformLocation(modelProgram,"uModel"),1,false,m,0)
        glUniform1i(glGetUniformLocation(modelProgram,"uStyle"),style)
        glUniform1f(glGetUniformLocation(modelProgram,"uLight"),light)
        glBindBuffer(GL_ARRAY_BUFFER,id)
        glUniformMatrix4fv(glGetUniformLocation(modelProgram,"uBones[0]"),HumanoidRig.COUNT,false,palette,0)
        val attrs=arrayOf("aPos","aNorm","aColor","aJoint","aWeight","aEmission").map{glGetAttribLocation(modelProgram,it)}
        val offsets=intArrayOf(0,12,24,36,52,68)
        for(i in attrs.indices){glEnableVertexAttribArray(attrs[i]);glVertexAttribPointer(attrs[i],if(i==3||i==4)4 else 3,GL_FLOAT,false,80,offsets[i])}
        glDrawArrays(GL_TRIANGLES,0,count)
        for(id in attrs)glDisableVertexAttribArray(id)
        glBindBuffer(GL_ARRAY_BUFFER,0)
    }
    fun release(){
        if(vbo!=0)glDeleteBuffers(2,intArrayOf(vbo,bgVbo),0)
        if(roomVbo!=0){glDeleteBuffers(1,intArrayOf(roomVbo),0);glDeleteBuffers(toyVbos.size,toyVbos,0)}
        if(texture!=0)glDeleteTextures(1,intArrayOf(texture),0)
        if(modelProgram!=0)glDeleteProgram(modelProgram)
        if(bgProgram!=0)glDeleteProgram(bgProgram)
        if(contactProgram!=0)glDeleteProgram(contactProgram)
    }
}
