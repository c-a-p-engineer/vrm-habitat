package io.github.capengineer.vrmhabitat

import android.graphics.Color
import android.opengl.GLES20.*
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** GLES2 flat geometry renderer. Mesh buffers are uploaded only on model changes. */
class GpuScene {
    private var modelProgram=0
    private var contactProgram=0
    private var vbo=0
    private var roomVbo=0
    private var roomVertices=0
    private var selectedRoomTheme=RoomTheme.ROSE
    private val toyVbos=IntArray(ToyKind.entries.size)
    private val toyVertices=IntArray(ToyKind.entries.size)
    private val actorMatrix=FloatArray(16)
    // Per-influence rest bounds are computed once at upload. Their transformed union
    // encloses positive weighted skin positions without CPU skinning each frame.
    private class Bounds {
        val lo=FloatArray(3){Float.POSITIVE_INFINITY}
        val hi=FloatArray(3){Float.NEGATIVE_INFINITY}
        fun include(xyz:FloatArray,offset:Int){
            for(k in 0..2){val v=xyz[offset+k];lo[k]=min(lo[k],v);hi[k]=max(hi[k],v)}
        }
    }
    private var actorBounds=emptyArray<Bounds>()
    private val boundActorVP=FloatArray(16)
    private val boundBoneVP=FloatArray(16)
    private var wasLockScreen=false
    private var activeRoomTheme=RoomTheme.ROSE
    private val handWorld=FloatArray(4)
    private var bgVbo=0
    private var vertices=0
    private var rig:HumanoidRig?=null
    private val identityPalette=FloatArray(HumanoidRig.COUNT*16).also{for(i in 0 until HumanoidRig.COUNT)Matrix.setIdentityM(it,i*16)}
    private val m=FloatArray(16)
    private val p=FloatArray(16)
    private val view=FloatArray(16)
    private val vp=FloatArray(16)
    private val pointIn=FloatArray(4)
    private val pointClip=FloatArray(4)
    private var glassPinned=false
    private var glassX=.5f
    private var glassY=.58f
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
        contactProgram=program(
            """attribute vec2 aPos; varying vec2 uv; void main(){gl_Position=vec4(aPos,0.0,1.0);uv=aPos*0.5+0.5;}""",
            """precision mediump float; varying vec2 uv; uniform vec2 uPoint; uniform float uAspect;
            uniform float uStrength; uniform float uTime; uniform int uEffect;
            float segment(vec2 p,vec2 a,vec2 b){
                vec2 ab=b-a;
                return length(p-a-ab*clamp(dot(p-a,ab)/max(0.00001,dot(ab,ab)),0.0,1.0));
            }
            void main(){vec2 d=(uv-uPoint)*vec2(uAspect,1.0);
              float r=length(d); float alpha;
              vec3 rgb=vec3(0.88,0.98,1.0);
              if(uEffect==1){
                float cheek1=length((d-vec2(0.045,-0.033))/vec2(0.031,0.021));
                float cheek2=length((d-vec2(-0.045,-0.033))/vec2(0.031,0.021));
                float nose=length((d-vec2(0.0,-0.019))/vec2(0.019,0.014));
                alpha=0.24*max(1.0-smoothstep(0.45,1.0,min(cheek1,cheek2)),0.68*(1.0-smoothstep(0.38,1.0,nose)));
                rgb=vec3(1.0,0.89,0.92);
              }else if(uEffect==2){
                // Screen-space illustration only. Its anchor is the moment of contact.
                float ink=1.0;
                for(int i=0;i<8;i++){
                    float j=float(i);
                    float angle=j*0.7854+0.25*sin(j*3.4);
                    vec2 v=vec2(cos(angle),sin(angle));
                    vec2 side=vec2(-v.y,v.x);
                    float len=0.082+0.045*cos(j*1.52);
                    vec2 kink=v*(len*0.52)+side*(0.008*sin(j*2.7+1.0));
                    vec2 end=v*len+side*0.011;
                    ink=min(ink,segment(d,vec2(0.0),kink));
                    ink=min(ink,segment(d,kink,end));
                    ink=min(ink,segment(d,kink,kink+v*0.025+side*0.025));
                }
                alpha=max((1.0-smoothstep(0.00065,0.0024,ink))*0.83,(1.0-smoothstep(0.0,0.019,r))*0.56);
              }else{
                float radius=0.022+0.045*fract(uTime*1.3);
                alpha=(1.0-smoothstep(0.003,0.010,abs(r-radius)))*0.62;
              }
              gl_FragColor=vec4(rgb,alpha*uStrength);}""")
        val ids=IntArray(2);glGenBuffers(2,ids,0);vbo=ids[0];bgVbo=ids[1]
        val q=buffer(8);q.put(floatArrayOf(-1f,-1f,1f,-1f,-1f,1f,1f,1f)).position(0)
        glBindBuffer(GL_ARRAY_BUFFER,bgVbo);glBufferData(GL_ARRAY_BUFFER,32,q,GL_STATIC_DRAW)
        glBindBuffer(GL_ARRAY_BUFFER,0)
        glDisable(GL_CULL_FACE)
    }
    private fun initRoom(){
        if(roomVbo!=0)return
        val ids=IntArray(1+ToyKind.entries.size);glGenBuffers(ids.size,ids,0);roomVbo=ids[0]
        roomVertices=uploadMesh(RoomMeshes.room(selectedRoomTheme),roomVbo)
        for(k in ToyKind.entries){toyVbos[k.ordinal]=ids[k.ordinal+1];if(k!=ToyKind.IMPORTED)toyVertices[k.ordinal]=uploadMesh(RoomMeshes.toy(k),toyVbos[k.ordinal])}
    }
    fun setRoomTheme(value:RoomTheme){
        activeRoomTheme=value
        if(value==selectedRoomTheme)return
        selectedRoomTheme=value
        if(roomVbo!=0)roomVertices=uploadMesh(RoomMeshes.room(value),roomVbo)
    }
    fun uploadProp(g:Geometry?){initRoom();toyVertices[ToyKind.IMPORTED.ordinal]=if(g==null)0 else uploadMesh(g.copy(rig=null,joints=null,weights=null),toyVbos[ToyKind.IMPORTED.ordinal])}
    fun upload(g:Geometry?){
        vertices=0
        rig=g?.rig
        actorBounds=if(g==null)emptyArray() else Array(if(g.rig==null)1 else HumanoidRig.COUNT){Bounds()}
        if(g==null)return
        val joints=g.joints;val weights=g.weights
        for(i in 0 until g.xyz.size/3){
            var included=false
            if(actorBounds.size>1&&joints!=null&&weights!=null){
                for(k in 0..3){
                    val j=joints[i*4+k].toInt()
                    if(j in actorBounds.indices&&weights[i*4+k]>0f){actorBounds[j].include(g.xyz,i*3);included=true}
                }
            }
            if(!included)actorBounds[0].include(g.xyz,i*3)
        }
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
    internal fun draw(w:Int,h:Int,pose:Pose,settings:SceneSettings,light:Float,time:Float,action:Action,room:RoomFrame,tumble:OrientationTumble.Frame=OrientationTumble.Frame(),lockScreen:Boolean=false){
        if(w<1||h<1)return
        val aspect=w.toFloat()/h
        glViewport(0,0,w,h)
        glClearColor(.82f*light,.70f*light,.77f*light,1f);glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);glUseProgram(modelProgram)
        val xRange=maxOf(1f,aspect);val yRange=xRange/aspect
        val distance=room.actor.d
        val near=.12f
        val layout=settings.layout()
        val camera=settings.camera.projection(xRange,yRange,near,layout.y)
        Matrix.frustumM(p,0,camera.left,camera.right,camera.bottom,camera.top,near,40f)
        Matrix.setIdentityM(view,0)
        Matrix.translateM(view,0,0f,0f,-6f)
        Matrix.rotateM(view,0,-settings.camera.pitch,1f,0f,0f)
        Matrix.rotateM(view,0,-settings.camera.yaw,0f,1f,0f)
        Matrix.translateM(view,0,0f,0f,6f)
        Matrix.multiplyMM(vp,0,p,0,view,0)
        val unit=min(xRange,yRange)
        val size=min(xRange*1.46f,yRange*1.30f)*layout.scaleFactor()*.68f
        val floor=-.64f*yRange
        val actorY=floor+RoomMeshes.rugHeight(activeRoomTheme,room.actor.x,distance)*yRange+pose.jump*size+pose.lift*.8f*yRange
        // Push in on the face during contact while keeping it above the lower-center UI.
        if(vertices>0 && action==Action.PRESS && pose.contact>.01f){
            pointIn[0]=room.actor.x*xRange;pointIn[1]=actorY+.88f*size*pose.squash
            pointIn[2]=-distance;pointIn[3]=1f
            Matrix.multiplyMV(pointClip,0,vp,0,pointIn,0)
            if(pointClip[3]>near){
                val focusX=(pointClip[0]/pointClip[3]).coerceIn(-.92f,.92f)
                val focusY=(pointClip[1]/pointClip[3]).coerceIn(-.92f,.92f)
                val mix=pose.contact.coerceIn(0f,1f)
                val halfX=(camera.right-camera.left)*.5f
                val halfY=(camera.top-camera.bottom)*.5f
                val zoomHalfX=halfX/(1f+1.45f*mix)
                val zoomHalfY=halfY/(1f+1.45f*mix)
                val cx=(camera.right+camera.left)*.5f+focusX*halfX*mix
                val cy=(camera.top+camera.bottom)*.5f+(focusY*halfY-.18f*zoomHalfY)*mix
                Matrix.frustumM(p,0,cx-zoomHalfX,cx+zoomHalfX,cy-zoomHalfY,cy+zoomHalfY,near,40f)
                Matrix.multiplyMM(vp,0,p,0,view,0)
            }
        }
        Matrix.setIdentityM(m,0)
        val rolling=tumble.radians!=0f && action!=Action.PRESS && action!=Action.GLASS_CRASH
        val rollX=if(rolling)(room.actor.x+tumble.slide).coerceIn(-.72f,.72f) else room.actor.x
        Matrix.translateM(m,0,rollX*xRange,actorY+(if(rolling)tumble.hop*size else 0f),-distance)
        if(rolling){
            Matrix.translateM(m,0,0f,.50f*size,0f)
            Matrix.rotateM(m,0,tumble.radians*180f/PI.toFloat(),0f,0f,1f)
            Matrix.translateM(m,0,0f,-.50f*size,0f)
        }
        Matrix.rotateM(m,0,pose.roll*180f/PI.toFloat(),0f,0f,1f)
        Matrix.rotateM(m,0,pose.yaw*180f/PI.toFloat()+if(rig==null)pose.gazeYaw else 0f,0f,1f,0f)
        if(rig==null)Matrix.rotateM(m,0,pose.gazePitch*.35f,1f,0f,0f)
        Matrix.scaleM(m,0,size*pose.wide,size*pose.squash,size)
        m.copyInto(actorMatrix)
        val palette=rig?.palette(time,action,pose)?:identityPalette
        if(lockScreen!=wasLockScreen){glassPinned=false;wasLockScreen=lockScreen}
        if(lockScreen&&vertices>0)fitLockScreen(palette)
        initRoom();Matrix.setIdentityM(m,0);Matrix.translateM(m,0,0f,floor,0f);Matrix.scaleM(m,0,xRange,yRange,1f)
        drawMesh(roomVbo,roomVertices,identityPalette,0,light)
        if(vertices>0){
            actorMatrix.copyInto(m)
            if(lockScreen)lockScissor(w,h)
            drawMesh(vbo,vertices,palette,settings.style.ordinal,light)
            if(lockScreen)glDisable(GL_SCISSOR_TEST)
        }
        run {
            for(item in room.items){
                val k=item.kind.ordinal;val count=toyVertices[k]
                if(count==0)continue
                Matrix.setIdentityM(m,0)
                val s=item.kind.size*unit
                if(room.held==item.id&&vertices>0){
                    val hand=rig?.handPosition(palette)?:floatArrayOf(.25f,.55f,.15f,1f)
                    Matrix.multiplyMV(handWorld,0,actorMatrix,0,hand,0)
                    Matrix.translateM(m,0,handWorld[0],handWorld[1]-s*.45f,handWorld[2]+s*.12f)
                }else Matrix.translateM(m,0,item.x*xRange,floor+RoomMeshes.rugHeight(activeRoomTheme,item.x,item.d)*yRange+item.elevation*unit,-item.d)
                Matrix.scaleM(m,0,s,s,s)
                val clipHeld=lockScreen&&room.held==item.id&&vertices>0
                if(clipHeld)lockScissor(w,h)
                drawMesh(toyVbos[k],count,identityPalette,0,light)
                if(clipHeld)glDisable(GL_SCISSOR_TEST)
            }
        }
        glDisable(GL_DEPTH_TEST)
        val faceAction=action==Action.PRESS || action==Action.GLASS_CRASH
        pointIn[0]=room.actor.x*xRange
        pointIn[1]=actorY+(if(faceAction).88f*pose.squash else .66f)*size
        pointIn[2]=-distance;pointIn[3]=1f
        Matrix.multiplyMV(pointClip,0,vp,0,pointIn,0)
        val clipW=pointClip[3]
        val onScreen=clipW>near && abs(pointClip[0])<=clipW && abs(pointClip[1])<=clipW
        val isCrack=action==Action.GLASS_CRASH
        if(!isCrack || pose.contact<=.01f)glassPinned=false
        if(isCrack && pose.contact>.01f && !glassPinned){
            glassX=if(onScreen)(.5f+.5f*pointClip[0]/clipW).coerceIn(.12f,.88f) else .5f
            glassY=if(onScreen)(.5f+.5f*pointClip[1]/clipW).coerceIn(.42f,.86f) else .58f
            if(lockScreen)glassY=glassY.coerceIn(1f-LockScreenFraming.CLIP_BOTTOM+.08f,1f-LockScreenFraming.CLIP_TOP-.08f)
            glassPinned=true
        }
        if(vertices>0 && pose.contact>.01f && (onScreen || isCrack)){
            if(lockScreen)lockScissor(w,h)
            glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA)
            glUseProgram(contactProgram);glBindBuffer(GL_ARRAY_BUFFER,bgVbo)
            val attr=glGetAttribLocation(contactProgram,"aPos");glEnableVertexAttribArray(attr);glVertexAttribPointer(attr,2,GL_FLOAT,false,8,0)
            glUniform2f(glGetUniformLocation(contactProgram,"uPoint"),if(isCrack)glassX else .5f+.5f*pointClip[0]/clipW,if(isCrack)glassY else .5f+.5f*pointClip[1]/clipW)
            glUniform1f(glGetUniformLocation(contactProgram,"uAspect"),aspect)
            glUniform1f(glGetUniformLocation(contactProgram,"uStrength"),pose.contact)
            glUniform1f(glGetUniformLocation(contactProgram,"uTime"),time)
            glUniform1i(glGetUniformLocation(contactProgram,"uEffect"),if(isCrack)2 else if(action==Action.PRESS)1 else 0)
            glDrawArrays(GL_TRIANGLE_STRIP,0,4);glDisableVertexAttribArray(attr);glBindBuffer(GL_ARRAY_BUFFER,0);glDisable(GL_BLEND)
            if(lockScreen)glDisable(GL_SCISSOR_TEST)
        }
    }
    private fun lockScissor(w:Int,h:Int){
        glEnable(GL_SCISSOR_TEST)
        glScissor(0,LockScreenFraming.scissorBottom(h),w,LockScreenFraming.scissorHeight(h))
    }
    private fun fitLockScreen(palette:FloatArray){
        Matrix.multiplyMM(boundActorVP,0,vp,0,actorMatrix,0)
        var minY=Float.POSITIVE_INFINITY;var maxY=Float.NEGATIVE_INFINITY
        for(j in actorBounds.indices){
            val b=actorBounds[j]
            if(!b.lo[0].isFinite())continue
            Matrix.multiplyMM(boundBoneVP,0,boundActorVP,0,palette,j*16)
            for(k in 0..7){
                pointIn[0]=if((k and 1)==0)b.lo[0] else b.hi[0]
                pointIn[1]=if((k and 2)==0)b.lo[1] else b.hi[1]
                pointIn[2]=if((k and 4)==0)b.lo[2] else b.hi[2]
                pointIn[3]=1f
                Matrix.multiplyMV(pointClip,0,boundBoneVP,0,pointIn,0)
                if(pointClip[3]<=.10f)return // Scissor still protects the UI for near-plane crossings.
                val y=pointClip[1]/pointClip[3]
                minY=min(minY,y);maxY=max(maxY,y)
            }
        }
        val fit=LockScreenFraming.fit(minY,maxY)
        if(fit.scale==1f&&fit.ndcY==0f)return
        // Apply to the full scene so the feet and floor stay in the same apparent position.
        for(k in 0..3){
            val col=k*4
            vp[col]*=fit.scale
            vp[col+1]=fit.scale*vp[col+1]+fit.ndcY*vp[col+3]
        }
    }
    private fun drawMesh(id:Int,count:Int,palette:FloatArray,style:Int,light:Float){
        if(count<=0)return
        Matrix.multiplyMM(mvp,0,vp,0,m,0)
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
        if(modelProgram!=0)glDeleteProgram(modelProgram)
        if(contactProgram!=0)glDeleteProgram(contactProgram)
    }
}
