package io.github.capengineer.vrmhabitat

import android.graphics.Color
import android.opengl.GLES20.*
import android.opengl.Matrix
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

/** GLES2 flat geometry renderer. Mesh buffers are uploaded only on model changes. */
class GpuScene {
    private val islandSightline=IslandSightline()
    private val islandTreeCamera=IslandTreeCamera()
    private var treeFadeUniform=-1
    private val surfaceTrees=ArrayList<IslandTreeCamera.Obstacle>()
    private val cabinAvoidance=CinematicCamera.CabinAvoidance()
    private val islandActorFollow=IslandActorFollow()
    private var modelProgram=0
    private var blinkVbo=0
    private var blinkNormAvailable=false
    private var blinkBinary=false
    private var blinkPosAttr=-1
    private var blinkNormAttr=-1
    private var blinkUniform=-1
    private var contactProgram=0
    private var footprintProgram=0
    private var footprintLocations=IntArray(6)
    private var skyProgram=0
    private var torchUniform=-1
    private var fogUniform=-1
    private var rainProgram=0
    private val skyLocations=IntArray(9)
    private var worldLookUniform=-1
    private var viewEyeUniform=-1
    private var lineBoilUniform=-1
    private var lineViewportUniform=-1

    private var vbo=0
    private var roomVbo=0
    private var roomVertices=0
    private var selectedRoomTheme=RoomTheme.ROSE
    private val activityVbos=IntArray(3)
    private val activityVertices=IntArray(3)
    private val leftHandWorld=FloatArray(4)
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
            attribute vec3 aBlink; attribute vec3 aBlinkNormal;
            uniform mat4 uMvp; uniform mat4 uModel; uniform mat4 uBones[22]; uniform float uBlink;
            uniform mediump vec3 uLineBoil; uniform vec2 uLineViewport;
            varying vec3 vNorm; varying vec3 vColor; varying vec3 vEmission; varying vec3 vHabitatPos;
            varying vec3 vWorld; varying float vDepth;
            void main(){mat4 skin=uBones[int(aJoint.x)]*aWeight.x+uBones[int(aJoint.y)]*aWeight.y+uBones[int(aJoint.z)]*aWeight.z+uBones[int(aJoint.w)]*aWeight.w;
            gl_Position=uMvp*skin*vec4(aPos+aBlink*uBlink,1.0);vNorm=(uModel*skin*vec4(aNorm+aBlinkNormal*uBlink,0.0)).xyz;vColor=aColor;vEmission=aEmission;vHabitatPos=aPos;
            vWorld=(uModel*skin*vec4(aPos+aBlink*uBlink,1.0)).xyz;vDepth=gl_Position.w;
            if(uLineBoil.x>0.5){
              vec4 delta=uMvp*skin*vec4(aNorm+aBlinkNormal*uBlink,0.0);
              vec2 ray=delta.xy-delta.w*gl_Position.xy/max(gl_Position.w,0.001);
              vec2 dir=ray/max(length(ray),0.0001);
              float phase=uLineBoil.y*0.3926991;
              float jitter=0.38*sin(dot(aPos,vec3(11.0,15.0,8.0))+phase)
                         +0.24*sin(dot(aPos,vec3(-19.0,13.0,9.0))-phase*3.0);
              gl_Position.xy+=dir*(1.45+jitter)*gl_Position.w*uLineViewport;
            }}""",
            """precision mediump float; varying vec3 vNorm; varying vec3 vColor; varying vec3 vEmission;
            varying vec3 vHabitatPos; varying vec3 vWorld; varying float vDepth;
            uniform vec4 uTorch; uniform vec4 uIslandFog; uniform vec3 uViewEye; uniform mediump vec3 uLineBoil;
            uniform int uStyle; uniform float uLight; uniform float uTreeFade;
            ${WorldLookShader.surface}
            void main(){
              if(uLineBoil.x>0.5){gl_FragColor=vec4(0.15,0.125,0.17,1.0);return;}
              // Stable screen-door coverage keeps opaque depth and does not touch blend state.
              if(uTreeFade>0.0){
                vec2 cell=mod(floor(gl_FragCoord.xy),4.0);
                float coverage=mod((cell.x+cell.y*4.0)*9.0,16.0);
                if((coverage+0.5)/16.0<uTreeFade)discard;
              }
              vec3 n=normalize(vNorm);if(!gl_FrontFacing)n=-n;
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
              if (uWorldLook > 0.5) {
                vec3 neutral = c * (0.62 + 0.38 * ndl);
                vec3 themed = habitatLook(c,neutral,n,normalize(uViewEye-vWorld),vHabitatPos,ndl);
                linear = pow(themed,vec3(2.2))*(0.39+0.61*uLight)+pow(clamp(vEmission,0.0,1.0),vec3(2.2));
              }
              if(uTorch.w>0.0){
                vec3 delta=uTorch.xyz-vWorld;
                float radius2=dot(delta,delta);
                float lit=(1.0-smoothstep(0.35,7.4,radius2))*uTorch.w;
                float orient=max(0.24,dot(n,delta*inversesqrt(max(radius2,0.02))));
                linear+=vec3(1.0,.57,.24)*(lit*(.11+.89*orient))*(.22+.78*base);
              }
              vec3 outColor=pow(clamp(linear,0.0,1.0),vec3(1.0/2.2));
              float summit=smoothstep(0.5,4.5,vWorld.y);
              float mist=uIslandFog.a*smoothstep(18.0,37.0+summit*54.0,vDepth)*(1.0-0.23*summit);
              gl_FragColor=vec4(habitatFinish(mix(outColor,uIslandFog.rgb,mist)),1.0);}""")
        blinkPosAttr=glGetAttribLocation(modelProgram,"aBlink")
        blinkNormAttr=glGetAttribLocation(modelProgram,"aBlinkNormal")
        blinkUniform=glGetUniformLocation(modelProgram,"uBlink")
        worldLookUniform=glGetUniformLocation(modelProgram,"uWorldLook")
        viewEyeUniform=glGetUniformLocation(modelProgram,"uViewEye")
        lineBoilUniform=glGetUniformLocation(modelProgram,"uLineBoil")
        lineViewportUniform=glGetUniformLocation(modelProgram,"uLineViewport")
        torchUniform=glGetUniformLocation(modelProgram,"uTorch")
        fogUniform=glGetUniformLocation(modelProgram,"uIslandFog")
        treeFadeUniform=glGetUniformLocation(modelProgram,"uTreeFade")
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
        skyProgram=program(
            """attribute vec2 aPos; varying vec2 uv; void main(){gl_Position=vec4(aPos,0.0,1.0);uv=aPos*0.5+0.5;}""",
            """precision mediump float; varying vec2 uv;
            uniform vec3 uTop; uniform vec3 uHorizon; uniform vec2 uBody;
            uniform float uAspect; uniform float uMoon; uniform float uStars; uniform float uBodyVisibility;
            ${WorldLookShader.sky}
            void main(){
              vec3 sky=mix(uHorizon,uTop,smoothstep(0.26,1.0,uv.y));
              // Soft high clouds use a little contrast even in a clear midday sky.
              float band=0.67+0.09*sin(uv.x*6.9+0.8)+0.022*sin(uv.x*19.0);
              float wisp=(1.0-smoothstep(.015,.086,abs(uv.y-band)))*
                  smoothstep(-.05,.80,sin(uv.x*10.6+.5))*(1.0-uMoon)*uBodyVisibility;
              sky=mix(sky,vec3(.97,.98,1.0),wisp*.21);
              vec2 grid=uv*vec2(24.0,24.0/uAspect);
              vec2 cell=floor(grid);
              float n=fract(sin(mod(dot(cell,vec2(37.3,47.7)),6.28318))*17.7);
              float star=step(.91,n)*(1.0-smoothstep(.033,.120,length(fract(grid)-vec2(.5,.5))));
              sky+=vec3(.46,.56,.66)*star*uStars*smoothstep(.41,.88,uv.y);
              vec2 d=(uv-uBody)*vec2(uAspect,1.0)/min(1.0,uAspect);
              float r=length(d);
              float disc=1.0-smoothstep(.034,.040,r);
              float crescent=disc*smoothstep(.030,.035,length(d-vec2(.019,.009)));
              float glow=(1.0-smoothstep(.035,.108,r))*(1.0-.65*uMoon);
              vec3 sun=mix(vec3(1.0,.77,.48),vec3(1.0,.95,.68),smoothstep(.59,.88,uBody.y));
              vec3 col=mix(sun,vec3(.91,.94,1.0),uMoon);
              sky=mix(sky,col,.29*glow*uBodyVisibility);
              gl_FragColor=vec4(habitatFinish(habitatSkyLook(mix(sky,col,mix(disc,crescent,uMoon)*uBodyVisibility),uv)),1.0);
            }""")
        skyLocations[0]=glGetAttribLocation(skyProgram,"aPos")
        for((i,name) in listOf("uTop","uHorizon","uBody","uAspect","uMoon","uStars","uWorldLook","uBodyVisibility").withIndex())
            skyLocations[i+1]=glGetUniformLocation(skyProgram,name)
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
        habitatKey=null
        activeRoomTheme=value
        if(value==selectedRoomTheme)return
        selectedRoomTheme=value
        if(roomVbo!=0)roomVertices=uploadMesh(RoomMeshes.room(value),roomVbo)
    }
    private val reactionVbos=IntArray(ReactionIcon.entries.size)
    private val reactionVertices=IntArray(ReactionIcon.entries.size)
    private val bubble=WallpaperBubble()
    private val traceVbos=IntArray(RoomTraceKind.entries.size)
    private val traceVertices=IntArray(RoomTraceKind.entries.size)
    private var residentHit:FloatArray?=null
    fun isResidentHit(x:Float,y:Float):Boolean{
        val b=residentHit?:return false
        return ((x-b[0])/b[2]).pow(2)+((y-b[1])/b[3]).pow(2)<=1f
    }
    private var leafVbo=0
    private var leafVertices=0
    private val savedReactionVp=FloatArray(16)
    private var viewportLeft=0
    private var viewportBottom=0
    private var butterflyVbo=0
    private var butterflyVertices=0
    private var habitatKey: Pair<HouseZone,HouseStyle>? = null
    private var bareHabitat=false
    private var bridgeVisible=true
    private var blockTerrain=false
    private var shownCaveStage=0
    private var islandCenter:RoomPoint?=null
    private var cabinCache:Pair<HouseZone?,Float?>?=null
    private var scenicVbo=0
    private var meadowVbo=0
    private var scenicVertices=0
    private var meadowVertices=0
    private var scenicFlags=0
    internal fun setScenery(lowTide:Boolean,afterRain:Boolean){
        val flags=(if(lowTide)1 else 0)+(if(afterRain)2 else 0)
        if(scenicVbo==0){
            val ids=IntArray(2);glGenBuffers(2,ids,0);scenicVbo=ids[0];meadowVbo=ids[1]
            meadowVertices=uploadMesh(BlockIslandMeshes.scenicSurface(false,false,meadowOnly=true),meadowVbo)
        }
        if(flags!=scenicFlags){
            scenicFlags=flags
            scenicVertices=if(flags==0)0 else uploadMesh(BlockIslandMeshes.scenicSurface(lowTide,afterRain),scenicVbo)
        }
    }

    fun setHabitat(zone:HouseZone, style:HouseStyle, bare:Boolean=false,bridgeBuilt:Boolean=true,sandboxWorld:Boolean=false,caveStage:Int=0,
        surfaceCenter:RoomPoint?=null,cabinZone:HouseZone?=null,cabinX:Float?=null){
        val surface=surfaceCenter?.takeIf{sandboxWorld&&IslandSurface.isSurface(zone)}
        val oldSurface=islandCenter!=null
        islandCenter=surface
        val cabinKey=cabinZone to cabinX
        val cStage=if(zone==HouseZone.CAVE&&sandboxWorld)caveStage else 0
        val key=Pair(zone,style)
        if(surface!=null&&oldSurface&&habitatKey?.second==style&&bridgeVisible==bridgeBuilt&&cabinCache==cabinKey){
            habitatKey=key
            return
        }
        if(oldSurface==(surface!=null)&&habitatKey==key&&bareHabitat==bare&&bridgeVisible==bridgeBuilt&&blockTerrain==sandboxWorld&&shownCaveStage==cStage&&cabinCache==cabinKey)return
        initRoom()
        surfaceTrees.clear()
        val roomMesh=(if(surface!=null)BlockIslandMeshes.surface(bridgeBuilt,cabinZone,cabinX,surfaceTrees) else if(sandboxWorld&&zone==HouseZone.HIDDEN_GROVE)IslandCave.hiddenGrove() else if(sandboxWorld&&zone==HouseZone.CAVE)IslandCave.expansion(cStage) else if(sandboxWorld)BlockIslandMeshes.mesh(zone,bridgeBuilt) else null)?:when(zone){
            HouseZone.CAVE->IslandCave.inside()
            HouseZone.MOUNTAIN->mergeField(RoomMeshes.outdoor(zone),IslandCave.mountainGate())
            HouseZone.LIVING->RoomMeshes.themed(style)
            HouseZone.BEDROOM->RoomMeshes.bedroom(style)
            HouseZone.KITCHEN->RoomMeshes.kitchen(style)
            HouseZone.GARDEN->if(bare)RoomMeshes.outdoor(zone) else RoomMeshes.garden(style)
            else->RoomMeshes.outdoor(zone,includeBridge=bridgeBuilt)
        }
        roomVertices=uploadMesh(roomMesh,roomVbo)
        habitatKey=key
        cabinCache=cabinKey
        bareHabitat=bare
        bridgeVisible=bridgeBuilt
        blockTerrain=sandboxWorld
        shownCaveStage=cStage
    }
    private fun mergeField(a:Geometry,b:Geometry)=Geometry(a.xyz+b.xyz,a.colors+b.colors,
        emissive=(a.emissive?:IntArray(a.triangleCount))+(b.emissive?:IntArray(b.triangleCount)))
    fun uploadProp(g:Geometry?){initRoom();toyVertices[ToyKind.IMPORTED.ordinal]=if(g==null)0 else uploadMesh(g.copy(rig=null,joints=null,weights=null),toyVbos[ToyKind.IMPORTED.ordinal])}
    fun canCloseEyes()=blinkVbo!=0
    fun upload(g:Geometry?){
        if(blinkVbo!=0){
            glDeleteBuffers(1,intArrayOf(blinkVbo),0)
            blinkVbo=0
        }
        blinkNormAvailable=false;blinkBinary=false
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
        // Additional attributes are optional (only the actor, only authored morphs).
        // GLES 2 guarantees eight active attributes; these occupy slots seven and eight.
        val blink=g.blinkDelta
        if(blink!=null){
            val id=IntArray(1)
            glGenBuffers(1,id,0);blinkVbo=id[0]
            val normal=g.blinkNormal
            blinkNormAvailable=normal!=null;blinkBinary=g.blinkBinary
            val d=buffer(blink.size*(if(normal==null)1 else 2))
            for(i in blink.indices step 3){
                d.put(blink,i,3)
                if(normal!=null)d.put(normal,i,3)
            }
            d.position(0)
            glBindBuffer(GL_ARRAY_BUFFER,blinkVbo)
            glBufferData(GL_ARRAY_BUFFER,d.capacity()*4,d,GL_STATIC_DRAW)
            glBindBuffer(GL_ARRAY_BUFFER,0)
            if(glGetError()!=GL_NO_ERROR){
                glDeleteBuffers(1,id,0);blinkVbo=0;blinkNormAvailable=false
            }
        }
    }
    private fun uploadMesh(g:Geometry,bufferId:Int):Int{
        val a=g.xyz
        // Keep native staging bounded; the vertex layout and the VBO remain the same.
        val chunked=g.triangleCount>16_384
        val b=buffer(minOf(g.triangleCount,16_384)*60)
        var writtenBytes=0
        fun flush(){
            val size=b.position()*4
            b.flip()
            glBufferSubData(GL_ARRAY_BUFFER,writtenBytes,size,b)
            writtenBytes+=size
            b.clear()
        }
        glBindBuffer(GL_ARRAY_BUFFER,bufferId)
        if(chunked)glBufferData(GL_ARRAY_BUFFER,g.triangleCount*240,null,GL_STATIC_DRAW)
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
            if(chunked&&!b.hasRemaining())flush()
        }
        if(chunked){if(b.position()>0)flush()}else{
            b.position(0);glBufferData(GL_ARRAY_BUFFER,b.capacity()*4,b,GL_STATIC_DRAW)
        }
        glBindBuffer(GL_ARRAY_BUFFER,0)
        check(glGetError()==GL_NO_ERROR){"GPU model upload failed"}
        return g.triangleCount*3
    }
    internal fun draw(w:Int,h:Int,pose:Pose,settings:SceneSettings,light:Float,time:Float,action:Action,room:RoomFrame,tumble:OrientationTumble.Frame=OrientationTumble.Frame(),lockScreen:Boolean=false,autoFraming:AutomaticCamera.Frame=AutomaticCamera.Frame(settings.camera),bedside:Float=0f,fixedHigh:Boolean=false,activity:ActivityPose?=null,viewport:WallpaperViewport?=null,reclined:Boolean=false,butterfly:Boolean=false,restAmount:Float=1f,reaction:ReactionCue?=null,leaf:Boolean=false,blink:Float=0f,trace:RoomTrace?=null,speechCue:SpeechCue?=null,sleepTime:Float=0f,craft:CraftWorld.State?=null,craftAction:CraftWorld.State?=null,
                      campRest:Boolean=false,useBench:Boolean=false,useTop:Boolean=false,skyFrame:DaySky.Frame?=null,fieldTime:Float=0f,sleepShake:Float=0f,
                      farm:IslandLife.State=IslandLife.State(),farmWork:IslandLife.Phase?=null,ranch:Boolean=false,
                      keepsake:Boolean=false,observed:Int=0,targets:Boolean=false,wetness:Float=0f,rainShelter:Boolean=false,powerLantern:Boolean=false,settlement:IslandSettlement.State?=null,cowFrame:IslandCow.Frame?=null,
                      founding:IslandFounding.State?=null,food:IslandForage.State?=null,drift:Boolean=false,readingDrift:Boolean=false,
                      windChime:Boolean=false,giftBox:Boolean=false,thinking:Boolean=false,ballGift:Boolean=false,
                      sandbox:IslandSandbox.State?=null,sandboxWork:Boolean=false,
                      aboard:Boolean=false,islandInsideSleep:Boolean=false,islandMatSleep:Boolean=false,fishingVisual:IslandFishing.Frame?=null,islandEncounter:IslandProvisions.Event?=null,encounterSeconds:Float=0f,wildAnimals:List<IslandWildlife.Animal> = emptyList(),islandFootprints:List<IslandFootprints.Mark> = emptyList(),islandTorch:Boolean=false,islandRainPlay:Float=-1f,islandShallowDip:Float=0f){
        if(w<1||h<1)return
        val playing=activity?.copy(handless=activity.handless || rig?.hasHands()!=true)
        val aspect=w.toFloat()/h
        viewportLeft=viewport?.left?:0
        viewportBottom=viewport?.glBottom?:0
        glViewport(viewportLeft,viewportBottom,w,h)
        // Start each frame with a full backdrop; a previous lock-screen pass may have clipped drawing.
        glDisable(GL_SCISSOR_TEST);glDepthMask(true)
        val sky=when(habitatKey?.first){
            HouseZone.SEA->0xc8e3e3
            HouseZone.RIVER->0xc9dcd1
            HouseZone.MOUNTAIN->0xcfdce9
            HouseZone.CAVE->0x292738
            HouseZone.HIDDEN_GROVE->0xbad7bd
            HouseZone.FOREST->0xd7dfcf
            else->0xd1b3c4
        }
        glClearColor(((sky shr 16) and 255)*light/255f,((sky shr 8) and 255)*light/255f,(sky and 255)*light/255f,1f)
        glClear(GL_COLOR_BUFFER_BIT or GL_DEPTH_BUFFER_BIT)
        if(skyFrame!=null&&habitatKey?.first?.let(FieldTravel::isOutdoor)==true)drawSky(skyFrame,aspect,settings.worldLook.shaderId)
        glEnable(GL_DEPTH_TEST);glDepthFunc(GL_LEQUAL);glUseProgram(modelProgram)
        glUniform1f(worldLookUniform,settings.worldLook.shaderId)
        val xRange=maxOf(1f,aspect);val yRange=xRange/aspect
        val distance=room.actor.d
        val near=.12f
        val far=if(islandCenter!=null&&!lockScreen)96f else 40f
        val layout=settings.layout()
        val activeCamera=if(lockScreen)settings.camera else autoFraming.camera
        val camera=activeCamera.projection(xRange,yRange,near,layout.y).let { viewWindow ->
            if(playing?.carryLogs!=true||lockScreen) viewWindow else {
                val padX=(viewWindow.right-viewWindow.left)*.09f
                val padY=(viewWindow.top-viewWindow.bottom)*.09f
                viewWindow.copy(left=viewWindow.left-padX,right=viewWindow.right+padX,
                    bottom=viewWindow.bottom-padY*1.25f,top=viewWindow.top+padY*.75f)
            }
        }
        Matrix.frustumM(p,0,camera.left,camera.right,camera.bottom,camera.top,near,far)
        Matrix.setIdentityM(view,0)
        Matrix.translateM(view,0,0f,0f,-6f)
        Matrix.rotateM(view,0,-activeCamera.pitch,1f,0f,0f)
        Matrix.rotateM(view,0,-activeCamera.yaw,0f,1f,0f)
        Matrix.translateM(view,0,0f,0f,6f)
        val high=fixedHigh&&!lockScreen
        if(high){
            val b=BedsideCamera.highAngle()
            Matrix.setLookAtM(view,0,b.eye.x,b.eye.y,b.eye.z,b.target.x,b.target.y,b.target.z,0f,1f,0f)
            val hw=xRange*near/6f*1.52f
            val hh=yRange*near/6f*1.52f
            Matrix.frustumM(p,0,-hw,hw,-hh,hh,near,40f)
        }
        Matrix.multiplyMM(vp,0,p,0,view,0)
        val unit=min(xRange,yRange)
        val posedSize=min(xRange*1.46f,yRange*1.30f)*layout.scaleFactor()*.68f
        val rest=if(reclined)restAmount.coerceIn(0f,1f)else 0f
        val size=posedSize+(min(posedSize,1.12f)-posedSize)*rest
        val floor=-.64f*yRange
        val terrain=if(sandbox!=null){
            when {
                sandbox.houseStage>=1&&sandbox.site?.zone==habitatKey?.first&&
                    kotlin.math.abs(room.actor.x-IslandSandbox.siteX(sandbox))<=IslandCabin.wallX(sandbox.upgraded)&&
                    distance in IslandCabin.FRONT_D..IslandCabin.BACK_D -> IslandCabin.FLOOR_TOP
                islandCenter!=null -> {
                    val center=requireNotNull(islandCenter)
                    val at=RoomPoint(room.actor.x+center.x,distance+center.d)
                    max(IslandTerrain.worldHeight(at.x,at.d),IslandNavigation.bridgeHeight(at,bridgeVisible))
                }
                habitatKey?.first==HouseZone.RIVER -> FieldLife.bridgeHeight(room.actor.x,distance,bridgeVisible)
                else -> habitatKey?.first?.let{IslandTerrain.height(it,room.actor.x,distance)}?:0f
            }
        }else habitatKey?.let{(zone,style)->when(zone){
            HouseZone.LIVING -> RoomMeshes.themedRugHeight(style,room.actor.x,distance)
            HouseZone.GARDEN -> if(bareHabitat)0f else FieldLife.surfaceHeight(zone,room.actor.x,distance,bridgeVisible)
            else -> FieldLife.surfaceHeight(zone,room.actor.x,distance,bridgeVisible)
        }}
            ?:RoomMeshes.rugHeight(activeRoomTheme,room.actor.x,distance)
        val benchSit=useBench&&action==Action.IDLE
        val support=if(campRest)if(sandbox!=null)if(islandInsideSleep)IslandCabin.BED_TOP else if(islandMatSleep)IslandCabin.MAT_TOP else IslandCabin.LEAF_TOP else if(settlement?.isNew==true||founding!=null).008f else .134f else RoomMeshes.sleepSupportHeight(settings.houseStyle)
        val actorY=floor+(terrain+(support-terrain)*rest+if(benchSit).215f else 0f)*yRange+pose.jump*size+pose.lift*.8f*yRange+if(aboard).10f*yRange else 0f
        val landscapeCenter=islandCenter
        val orbit=autoFraming.islandOrbit?.takeIf {
            sandbox!=null&&landscapeCenter!=null&&!lockScreen&&!high&&!reclined&&bedside<.01f
        }
        var glanceX=room.actor.x*xRange
        var glanceY=actorY+.47f*size
        var glanceZ=-distance
        if(orbit!=null){
            // Move the actual eye behind/beside the subject; yawing the old camera
            // around the room could never show those angles.
            val focusX=room.actor.x*xRange
            val focusY=actorY+orbit.heightFraction*size
            val focusZ=-distance
            val q=orbit.blend
            val ex=-(view[0]*view[12]+view[1]*view[13]+view[2]*view[14])
            val ey=-(view[4]*view[12]+view[5]*view[13]+view[6]*view[14])
            val ez=-(view[8]*view[12]+view[9]*view[13]+view[10]*view[14])
            val oldDistance=kotlin.math.hypot(ex-focusX,ez-focusZ).coerceAtLeast(2.4f)
            val orbitRadius=maxOf(5.7f,size*4.65f)*orbit.radiusScale
            val radius=oldDistance+(orbitRadius-oldDistance)*q
            val cameraY=ey+(focusY+(.54f+orbit.lift)*yRange-ey)*q
            val legacy=kotlin.math.atan2(ex-focusX,ez-focusZ)
            val angle=legacy+IslandOrbit.difference(legacy,orbit.bearing)*q
            val oldX=ex-view[2]*oldDistance;val oldY=ey-view[6]*oldDistance;val oldZ=ez-view[10]*oldDistance
            val aheadX=focusX+kotlin.math.sin(orbit.lookYaw)*orbit.lookAhead*xRange
            val aheadZ=focusZ+kotlin.math.cos(orbit.lookYaw)*orbit.lookAhead
            glanceX=oldX+(aheadX-oldX)*q
            glanceY=oldY+(focusY-oldY)*q
            glanceZ=oldZ+(aheadZ-oldZ)*q
            Matrix.setLookAtM(view,0,focusX+kotlin.math.sin(angle)*radius,cameraY,focusZ+kotlin.math.cos(angle)*radius,
                glanceX,glanceY,glanceZ,0f,1f,0f)
            val lens=1f+(orbit.lensWide-1f)*q
            Matrix.frustumM(p,0,camera.left*lens,camera.right*lens,camera.bottom*lens,camera.top*lens,near,far)
            Matrix.multiplyMM(vp,0,p,0,view,0)
        }
        if(sandbox!=null&&landscapeCenter!=null&&!lockScreen&&!high&&!reclined&&bedside<.01f){
            val ex=-(view[0]*view[12]+view[1]*view[13]+view[2]*view[14])
            val ey=-(view[4]*view[12]+view[5]*view[13]+view[6]*view[14])
            val ez=-(view[8]*view[12]+view[9]*view[13]+view[10]*view[14])
            val lift=islandSightline.advance(fieldTime,IslandSightline.Point(ex/xRange+landscapeCenter.x,
                (ey-floor)/yRange,-ez+landscapeCenter.d), IslandSightline.Point(room.actor.x+landscapeCenter.x,
                (actorY-floor+.34f*size)/yRange,distance+landscapeCenter.d), IslandTerrain::worldHeight)
            if(lift>.001f){
                val reach=kotlin.math.hypot(room.actor.x*xRange-ex,distance+ez).coerceAtLeast(1f)
                val tx=if(orbit!=null) glanceX else ex-view[2]*reach
                val ty=if(orbit!=null) glanceY else ey-view[6]*reach
                val tz=if(orbit!=null) glanceZ else ez-view[10]*reach
                Matrix.setLookAtM(view,0,ex,ey+lift*yRange,ez,tx,ty,tz,0f,1f,0f)
                Matrix.multiplyMM(vp,0,p,0,view,0)
            }
        }else islandSightline.reset()
        var fadeTree:IslandTreeCamera.Adjustment?=null
        // Keep the intended bearing when the view ray meets a tree; only then
        // consider an offset. Retain the terrain lift already applied above.
        if(sandbox!=null&&landscapeCenter!=null&&!lockScreen&&!high&&!reclined&&bedside<.01f){
            val ex=-(view[0]*view[12]+view[1]*view[13]+view[2]*view[14])
            val ey=-(view[4]*view[12]+view[5]*view[13]+view[6]*view[14])
            val ez=-(view[8]*view[12]+view[9]*view[13]+view[10]*view[14])
            val fx=room.actor.x*xRange;val fy=actorY+.40f*size;val fz=-distance
            val adjust=islandTreeCamera.advance(fieldTime,
                IslandSightline.Point(ex/xRange+landscapeCenter.x,(ey-floor)/yRange,-ez+landscapeCenter.d),
                IslandSightline.Point(room.actor.x+landscapeCenter.x,(fy-floor)/yRange,distance+landscapeCenter.d),
                surfaceTrees)
            if(adjust.fade>0f)fadeTree=adjust
            val q=adjust.inward
            if(q>0f || adjust.side!=0f || adjust.up!=0f){
                val ax=ex+(fx-ex)*q+adjust.side*xRange
                val az=ez+(fz-ez)*q
                val ground=IslandTerrain.worldHeight(ax/xRange+landscapeCenter.x,-az+landscapeCenter.d)
                val ay=maxOf(ey+(fy-ey)*q+adjust.up*yRange,floor+(ground+.32f)*yRange)
                val reach=kotlin.math.hypot(fx-ex,fz-ez).coerceAtLeast(1f)
                val tx=if(orbit!=null)glanceX else ex-view[2]*reach
                val ty=if(orbit!=null)glanceY else ey-view[6]*reach
                val tz=if(orbit!=null)glanceZ else ez-view[10]*reach
                Matrix.setLookAtM(view,0,ax,ay,az,tx+(fx-tx)*q,ty+(fy-ty)*q,tz+(fz-tz)*q,0f,1f,0f)
                // Slightly widen on approach to avoid filling the viewport with the resident.
                val lens=(1f+(if(orbit!=null)(orbit.lensWide-1f)*orbit.blend else 0f))*(1f+q*.58f)
                Matrix.frustumM(p,0,camera.left*lens,camera.right*lens,camera.bottom*lens,camera.top*lens,near,far)
                Matrix.multiplyMM(vp,0,p,0,view,0)
            }
        }else islandTreeCamera.reset()

        // This is separate from terrain lifting so a high nearby roof never causes a
        // cliff-sized camera jump. Prefer a wide shoulder shot; draw a roof-off cutaway
        // only while the camera ray actually intersects the cabin.
        var cabinCutaway=false
        val cabinSite=sandbox?.site
        if(sandbox!=null&&sandbox.houseStage>=2&&cabinSite!=null&&landscapeCenter!=null&&!lockScreen&&!high&&!reclined&&bedside<.01f){
            val cab=IslandSurface.origin(cabinSite.zone)
            val cx=cab.x+IslandSandbox.siteX(sandbox)
            val front=cab.d+IslandCabin.FRONT_D
            val back=cab.d+IslandCabin.BACK_D
            val width=IslandCabin.wallX(sandbox.upgraded)+(if(sandbox.houseStage>=3).20f*IslandCabin.widthScale(sandbox.upgraded) else .04f)
            val top=if(sandbox.houseStage>=3)IslandCabin.RIDGE_Y else 1.56f
            val torsoY=actorY+.49f*size
            val torso=IslandSightline.Point(room.actor.x+landscapeCenter.x,(torsoY-floor)/yRange,distance+landscapeCenter.d)
            val ex=-(view[0]*view[12]+view[1]*view[13]+view[2]*view[14])
            val ey=-(view[4]*view[12]+view[5]*view[13]+view[6]*view[14])
            val ez=-(view[8]*view[12]+view[9]*view[13]+view[10]*view[14])
            fun blocked(x:Float,y:Float,z:Float)=CinematicCamera.CabinRay.blocked(
                IslandSightline.Point(x/xRange+landscapeCenter.x,(y-floor)/yRange,-z+landscapeCenter.d),
                torso,cx,front,back,width,top)
            val baseBlocked=blocked(ex,ey,ez)
            val preference=if(kotlin.math.abs(torso.x-cx)>.08f)torso.x-cx
                else ex/xRange+landscapeCenter.x-cx
            val shoulder=cabinAvoidance.advance(fieldTime,baseBlocked,preference)
            if(shoulder.amount>.003f){
                val s=shoulder.amount
                val ax=ex+shoulder.side*s*2.03f*xRange
                val ay=ey+s*.70f*yRange
                val reach=kotlin.math.hypot(room.actor.x*xRange-ex,distance+ez).coerceAtLeast(1f)
                val baseX=ex-view[2]*reach;val baseY=ey-view[6]*reach;val baseZ=ez-view[10]*reach
                val tx=baseX+(room.actor.x*xRange-baseX)*s
                val ty=baseY+(torsoY-baseY)*s
                val tz=baseZ+(-distance-baseZ)*s
                Matrix.setLookAtM(view,0,ax,ay,ez,tx,ty,tz,0f,1f,0f)
                Matrix.multiplyMM(vp,0,p,0,view,0)
                cabinCutaway=blocked(ax,ay,ez)
            }else cabinCutaway=baseBlocked
        }else cabinAvoidance.reset()
        // Applying this in view space follows the resident beyond manual pan limits, in either direction.
        if(sandbox!=null&&landscapeCenter!=null&&!lockScreen&&!high&&!reclined&&bedside<.01f){
            pointIn[0]=room.actor.x*xRange;pointIn[1]=actorY+.48f*size
            pointIn[2]=-distance;pointIn[3]=1f
            Matrix.multiplyMV(pointClip,0,vp,0,pointIn,0)
            val lateral=islandActorFollow.advance(fieldTime,pointClip[0],pointClip[3],p[0])
            if(kotlin.math.abs(lateral)>.0001f){
                view[12]+=lateral
                Matrix.multiplyMM(vp,0,p,0,view,0)
            }
        }else islandActorFollow.reset()
        // Push in on the face during contact while keeping it above the lower-center UI.
        val isPress=action==Action.PRESS && pose.contact>.01f
        val portrait=if(lockScreen||isPress)0f else autoFraming.faceMix
        if(!high && vertices>0 && (isPress||portrait>.01f)){
            pointIn[0]=room.actor.x*xRange;pointIn[1]=actorY+.88f*size*pose.squash
            pointIn[2]=-distance;pointIn[3]=1f
            Matrix.multiplyMV(pointClip,0,vp,0,pointIn,0)
            if(pointClip[3]>near && (isPress || abs(pointClip[0])<pointClip[3] && abs(pointClip[1])<pointClip[3])){
                val focusX=(pointClip[0]/pointClip[3]).coerceIn(-.92f,.92f)
                val focusY=(pointClip[1]/pointClip[3]).coerceIn(-.92f,.92f)
                val mix=if(isPress)pose.contact.coerceIn(0f,1f) else portrait.coerceIn(0f,1f)
                val strength=if(isPress)1.45f else .28f
                val halfX=(camera.right-camera.left)*.5f
                val halfY=(camera.top-camera.bottom)*.5f
                val zoomHalfX=halfX/(1f+strength*mix)
                val zoomHalfY=halfY/(1f+strength*mix)
                val follow=if(isPress)mix else mix*.57f
                val cx=(camera.right+camera.left)*.5f+focusX*halfX*follow
                val cy=(camera.top+camera.bottom)*.5f+(focusY*halfY-.18f*zoomHalfY)*follow
                Matrix.frustumM(p,0,cx-zoomHalfX,cx+zoomHalfX,cy-zoomHalfY,cy+zoomHalfY,near,far)
                Matrix.multiplyMM(vp,0,p,0,view,0)
            }
        }
        Matrix.setIdentityM(m,0)
        val rolling=!reclined&&tumble.radians!=0f && action!=Action.PRESS && action!=Action.GLASS_CRASH
        val rollX=if(rolling)(room.actor.x+tumble.slide).coerceIn(-.72f,.72f) else room.actor.x
        Matrix.translateM(m,0,rollX*xRange,actorY+(if(rolling)tumble.hop*size else 0f)+(playing?.bodyBounce?:0f)*size,-distance)
        if(rolling){
            Matrix.translateM(m,0,0f,.50f*size,0f)
            Matrix.rotateM(m,0,tumble.radians*180f/PI.toFloat(),0f,0f,1f)
            Matrix.translateM(m,0,0f,-.50f*size,0f)
        }
        val sleep=SleepMotion.sample(sleepTime,rig?.hasFeet()==true)
        if(reclined){
            Matrix.rotateM(m,0,-86f*rest,1f,0f,0f)
            Matrix.rotateM(m,0,(sleep.turn+sleepShake)*rest,0f,1f,0f)
        }
        else Matrix.rotateM(m,0,pose.roll*180f/PI.toFloat(),0f,0f,1f)
        Matrix.rotateM(m,0,pose.yaw*180f/PI.toFloat()+if(rig==null)pose.gazeYaw+(playing?.gazeYaw?:0f) else 0f,0f,1f,0f)
        if(rig==null)Matrix.rotateM(m,0,pose.gazePitch*.35f+(playing?.gazePitch?:0f)*.35f,1f,0f,0f)
        Matrix.scaleM(m,0,size*pose.wide*(1f+sleep.wobble),size*pose.squash*(1f-.65f*sleep.wobble),size)
        m.copyInto(actorMatrix)
        val presentationPose=if(playing==null)pose else pose.copy(
            gazePitch=pose.gazePitch+playing.gazePitch,gazeYaw=pose.gazeYaw+playing.gazeYaw
        )
        val outdoor=habitatKey?.first?.let(FieldTravel::isOutdoor)==true
        val torch=IslandTorch.show(islandTorch,skyFrame?.moonMix?:0f,wetness,outdoor,
            lockScreen,reclined,aboard,action==Action.WANDER,sandbox?.hearth==true||sandbox?.stove==true,
            vertices>0&&rig?.hasHands()==true&&playing?.carryLogs!=true)
        val palette=rig?.palette(time,action,presentationPose,playing?.takeUnless { it.handless },sleep,benchSit,torch)?:identityPalette
        if(lockScreen!=wasLockScreen){glassPinned=false;wasLockScreen=lockScreen}
        // Use a fixed reference roll: breathing and body micro-motion must not wag the view.
        if(bedside>0f && !lockScreen && !high && vertices>0){
            val root=BedsideCamera.Position(actorMatrix[12],actorMatrix[13]-pose.jump*size,-distance)
            val bed=if(reclined)BedsideCamera.reclinedShot(root,size,aspect,fieldTime)
                else BedsideCamera.shot(root,size,BedsideCamera.anchorRoll(pose.roll),aspect)
            val b=BedsideCamera.blendView(view,bed,bedside)
            Matrix.setLookAtM(view,0,b.eye.x,b.eye.y,b.eye.z,b.target.x,b.target.y,b.target.z,0f,1f,0f)
            val hw=(camera.right-camera.left)*.5f
            val hh=(camera.top-camera.bottom)*.5f
            val px=BedsideCamera.mix((camera.right+camera.left)*.5f,0f,bedside)
            val py=BedsideCamera.mix((camera.top+camera.bottom)*.5f,0f,bedside)
            Matrix.frustumM(p,0,px-hw,px+hw,py-hh,py+hh,near,40f)
            Matrix.multiplyMM(vp,0,p,0,view,0)
        }
        if(lockScreen&&vertices>0)fitLockScreen(palette)
        val torchPitch=12f
        val tilt=torchPitch*.017453293f
        val torchX=kotlin.math.sin(pose.yaw)*kotlin.math.sin(tilt)
        val torchY=kotlin.math.cos(tilt)
        val torchZ=kotlin.math.cos(pose.yaw)*kotlin.math.sin(tilt)
        var gripX=0f;var gripY=0f;var gripZ=0f
        if(torch){
            rig?.torchGrip()?.let{Matrix.multiplyMV(handWorld,0,actorMatrix,0,it,0)}
            gripX=handWorld[0];gripY=handWorld[1];gripZ=handWorld[2]
            val wick=.36f*size
            glUniform4f(torchUniform,gripX+torchX*wick,gripY+torchY*wick,gripZ+torchZ*wick,IslandTorch.strength(fieldTime))
        }else glUniform4f(torchUniform,0f,0f,0f,0f)
        val drawFog=outdoor&&islandCenter!=null&&skyFrame!=null
        if(drawFog){
            val c=skyFrame!!.horizon
            glUniform4f(fogUniform,((c shr 16) and 255)/255f,((c shr 8) and 255)/255f,(c and 255)/255f,1f)
        }else glUniform4f(fogUniform,0f,0f,0f,0f)
        initRoom();Matrix.setIdentityM(m,0);Matrix.translateM(m,0,0f,floor,0f);Matrix.scaleM(m,0,xRange,yRange,1f)
        val backdrop=islandCenter
        if(backdrop!=null)Matrix.translateM(m,0,-backdrop.x,0f,backdrop.d)
        glUniform3f(viewEyeUniform,
            -(view[0]*view[12]+view[1]*view[13]+view[2]*view[14]),
            -(view[4]*view[12]+view[5]*view[13]+view[6]*view[14]),
            -(view[8]*view[12]+view[9]*view[13]+view[10]*view[14]))
        drawMesh(roomVbo,roomVertices,identityPalette,0,light,tree=fadeTree)
        if(backdrop!=null){
            if(scenicVertices>0)drawMesh(scenicVbo,scenicVertices,identityPalette,0,light)
            if(meadowVertices>0){
                val original=m[4]
                m[4]=original+xRange*.23f*sin(fieldTime*1.7f)
                drawMesh(meadowVbo,meadowVertices,identityPalette,0,light)
                m[4]=original
            }
        }

        if(drawFog)glUniform4f(fogUniform,0f,0f,0f,0f)
        if(backdrop!=null&&!lockScreen&&islandFootprints.isNotEmpty())
            drawIslandFootprints(islandFootprints,backdrop,floor,xRange,yRange,light)
        val craftZone=habitatKey?.first
        val zoneOrigin=craftZone?.let(IslandSurface::origin)
        val regionX=if(zoneOrigin!=null&&backdrop!=null)zoneOrigin.x-backdrop.x else 0f
        val regionD=if(zoneOrigin!=null&&backdrop!=null)zoneOrigin.d-backdrop.d else 0f
        fun prop(kind:String,x:Float,d:Float,scale:Float=1f,yaw:Float=0f){
            drawCraftProp(kind,(x+regionX)*xRange,floor,-d-regionD,xRange*scale,yRange*scale,scale,light,yaw)
        }
        if(sandbox!=null){
            for(a in wildAnimals){
                val support=if(IslandWildlife.isGroundAnimal(a.key))
                    craftZone?.let{IslandTerrain.height(it,a.x,a.d)}?:0f else 0f
                drawCraftProp(a.key,(a.x+regionX)*xRange,floor+(a.y+support)*yRange,-a.d-regionD,
                    xRange*a.scale*a.spread,yRange*a.scale,a.scale,light,a.yaw)
            }
            val work=sandbox.active
            val site=sandbox.site
            val siteX=IslandSandbox.siteX(sandbox)
            val here=site?.zone==craftZone
            val builtSite=here&&sandbox.houseStage>0
            if(here&&sandbox.cleared)prop("open_plot",siteX,10.26f,1.18f)
            if(here&&IslandShelter.temporary(sandbox)!=null){
                val temp=IslandShelter.temporaryCenter(sandbox)
                prop(if(sandbox.leanTo)"cabin_awning" else "cabin_leaf",temp.x,temp.d,IslandShelter.TEMP_SCALE)
            }
            if(here && (sandbox.fireRing || sandbox.hearth)){
                prop(if(sandbox.stove)"stone_stove" else "stone_ring",.61f,7.28f)
                // This open hearth sits outside the cabin and temporary-roof footprints.
                // Rain hides the flames, not the ring, fuel, or progression state.
                if(sandbox.hearth&&!sandbox.stove)
                    prop(if(wetness>.035f)"firewood" else "island_hearth",.61f,7.28f,.67f)
            }
            if(reclined&&!islandInsideSleep) {
                if(islandMatSleep)prop("cabin_mat",room.actor.x,distance+.80f)
                else prop("cabin_leaf_bed",room.actor.x,distance)
            }
            if(islandShallowDip>.10f&&!lockScreen){
                for(i in 0..5){
                    val a=i*1.047198f
                    val radial=.13f+.14f*(1f-islandShallowDip)
                    drawCraftProp("fishing_splash",room.actor.x*xRange+cos(a)*radial,
                        floor+.037f*yRange,-distance+sin(a)*radial,.62f,.62f,.62f,light)
                }
            }
            if(islandRainPlay>=0f&&!lockScreen){
                val x=room.actor.x*xRange
                val z=-distance+.34f*size
                for(i in 0 until (1+(islandRainPlay/1.15f).toInt()).coerceAtMost(3)){
                    val f=(.90f-i*.19f)*size
                    drawCraftProp("rain_pebble",x+(i-1)*.02f*size,floor+terrain*yRange+i*.061f*size,z,
                        f,f,f,light,18f*i)
                }
            }
            val pile=IslandSandbox.stockpile(sandbox)
            if(pile.zone==craftZone){
                val pp=pile.point
                for(i in 0 until sandbox.logs.coerceAtMost(10)){
                    val row=i/3
                    drawCraftProp("logs",(pp.x-.20f+(i%3)*.19f)*xRange,floor+row*.099f*yRange,
                        -(pp.d+.46f),xRange*.35f,yRange*.35f,.35f,light,12f)
                }
                for(i in 0 until sandbox.bamboo){
                    val x=pp.x+.13f;val d=pp.d+.94f
                    val y=IslandTerrain.height(pile.zone,x,d)
                    drawCraftProp("bamboo_bundle",(x+regionX)*xRange,floor+(y+i*.075f)*yRange,-d-regionD,xRange,yRange,1f,light,if(i%2==0)18f else -10f)
                }
                for(i in 0 until sandbox.planks.coerceAtMost(10))
                    drawCraftProp("plank_supply",(pp.x+.36f)*xRange,floor+(i*.037f)*yRange,-(pp.d+.53f),
                        xRange,yRange,1f,light,7f)
            }
            if(craftZone==HouseZone.FOREST){
                for(i in 0..3){
                    val px=-.82f+i*.48f
                    val pd=if(here&&(sandbox.shelter||sandbox.framed||sandbox.houseStage>0))12.75f+(i%2)*.57f else 9.49f+(i%2)*.53f
                    if(i<sandbox.forestStock)prop("sapling",px,pd,1.04f)
                    else prop("stump",px,pd,.92f)
                }
                if(sandbox.replanted>0&&sandbox.groveDue>0L)prop("sprout",.44f,if(here&&(sandbox.shelter||sandbox.framed||sandbox.houseStage>0))13.07f else 8.70f,.86f)
            }
            if(craftZone==HouseZone.SEA&&sandbox.dock)prop("shore_dock",-.40f,12.65f,1.10f)
            if(craftZone==HouseZone.SEA&&sandbox.boat){
                val afloat=aboard
                val bx=if(afloat)room.actor.x else -.90f
                val bd=if(afloat)distance else 13.15f
                drawCraftProp("island_skiff",bx*xRange,floor+(if(afloat).018f*sin(fieldTime*3f)*yRange else 0f),-bd,xRange,yRange,1f,light,if(afloat)3f*sin(fieldTime*2f) else 26f)
            }
            if(islandEncounter!=null){
                val tt=encounterSeconds
                val ax=room.actor.x
                when(islandEncounter){
                    IslandProvisions.Event.BEES -> for(i in 0..2){
                        val a=tt*(6.1f+i*.38f)+i*2.1f
                        drawCraftProp("island_bee",(ax-.28f+sin(a)*.21f)*xRange,
                            floor+(.36f+i*.11f+.05f*cos(a))*yRange,-(distance+.31f+cos(a)*.22f),
                            xRange*.80f,yRange*.80f,.8f,light,a*57.3f)
                    }
                    IslandProvisions.Event.CRAB -> {
                        val c=(tt/7.5f).coerceIn(0f,1f)
                        val cx=(ax-.48f+sin(c*3.141593f)*.82f)
                        prop("island_crab",cx,distance+.18f,.96f)
                        if(c<.77f)drawCraftProp("logs",cx*xRange,floor+.16f*yRange,-(distance+.17f),xRange*.28f,yRange*.28f,.28f,light,48f)
                        else prop("logs",cx,distance+.18f,.30f)
                    }
                    IslandProvisions.Event.BIG_FISH -> {
                        val arc=sin((tt/2.7f).coerceIn(0f,1f)*3.141593f)
                        if(tt<=2.7f)drawCraftProp("caught_fish",(ax+.49f+tt*.12f)*xRange,floor+(.09f+arc*.68f)*yRange,
                            -(distance+.47f),xRange*1.08f,yRange*1.08f,1.08f,light,33f,40f-tt*32f)
                    }
                }
            }
            if(wetness>.32f&&action==Action.WANDER&&craftZone in setOf(HouseZone.FOREST,HouseZone.GARDEN,HouseZone.RIVER)&&
                craftZone?.let{IslandFooting.at(it,room.actor,sandbox.bridgeReady,wetness)}==IslandFooting.MUD)
                for(i in 0..2){
                    val phase=(fieldTime*2.5f+i*.13f)%1f
                    if(phase<.59f)drawCraftProp("mud_drop",(room.actor.x+(i-1)*.12f)*xRange,floor+(.013f+.065f*sin(phase*5.3f))*yRange,
                        -(distance+.13f+phase*.26f),xRange*.45f,yRange*.45f,.45f,light)
                }
            if((builtSite||here&&sandbox.framed)&&site!=null){
                fun cabin(key:String)=prop(IslandCabin.kind(key,sandbox.upgraded),siteX,IslandCabin.CENTER_D)
                if(builtSite)cabin("cabin_deck")
                if(sandbox.houseStage>=2)cabin(when {
                    cabinCutaway->"cabin_walls_low"
                    islandInsideSleep||rainShelter->"cabin_walls_cut"
                    else->"cabin_walls"
                })
                else if(sandbox.framed)prop("cabin_frame",siteX,IslandCabin.CENTER_D)
                if(sandbox.houseStage>=3&&!islandInsideSleep&&!cabinCutaway)cabin(when{
                    rainShelter->"cabin_roof_cut"
                    sandbox.roofLeaks->"cabin_roof_leak"
                    sandbox.wear.roof>=IslandDurability.ROOF_WEAR_MAX/2->"cabin_roof_worn"
                    else->"cabin_roof"
                })
                if(sandbox.houseStage>=3)cabin("cabin_bed")
                else if(sandbox.houseStage==2&&sandbox.dryLeaves>0)cabin("cabin_mat")
                if(windChime)drawCraftProp("wind_chime",(siteX-.44f)*xRange,floor+.59f*yRange,-9.75f,xRange,yRange,1f,light,0f,5f*sin(fieldTime*2.2f))
                if(sandbox.toy)prop("top",siteX+.40f,8.86f,.95f,if(sandboxWork&&work==IslandSandbox.Task.TOY)fieldTime*420f else 0f)
            }
            if(ballGift&&craftZone==HouseZone.GARDEN)prop("gift_ball",.22f,7.18f,1f)
            if(craftZone==HouseZone.RIVER&&sandbox.bridgeStage==1)
                prop("bridge_planks",.17f,7.90f,.98f)
            if(craftZone==HouseZone.RIVER&&sandbox.bridgeBuilt&&sandbox.wear.bridgeWarning){
                val deckY=floor+FieldLife.bridgeHeight(.43f,7.9f,true)*yRange
                drawCraftProp("bridge_rough",.43f*xRange,deckY,-7.9f,xRange,yRange,1f,light)
                if(!sandbox.bridgeReady)drawCraftProp("bridge_stop",.04f*xRange,floor,-7.9f,xRange,yRange,1f,light,90f)
            }
            if((craftZone==HouseZone.GARDEN||backdrop!=null)&&cowFrame!=null) {
                val origin=IslandSurface.origin(HouseZone.GARDEN)
                val ox=if(backdrop!=null)origin.x-backdrop.x else 0f
                val od=if(backdrop!=null)origin.d-backdrop.d else 0f
                val ranchClose=abs(ox+IslandCow.GATE-room.actor.x)<13f&&abs(od+IslandCow.FEED_D-room.actor.d)<15f
                if(ranchClose){
                    fun at(kind:String,x:Float,d:Float,scale:Float=1f,yaw:Float=0f,hop:Float=0f,roll:Float=0f){
                        drawCraftProp(kind,(x+ox)*xRange,floor+hop*yRange,-d-od,xRange*scale,yRange*scale,scale,light,yaw,roll)
                    }
                    at("cow_fence_"+cowFrame.fence.name.lowercase(java.util.Locale.ROOT),IslandCow.GATE,(IslandCow.FRONT+IslandCow.BACK)*.5f)
                    at("water_trough",IslandCow.TROUGH_X,IslandCow.TROUGH_D,.77f)
                    val gait=cowFrame.walk*sin(fieldTime*16f)
                    at("block_cow",cowFrame.position.x,cowFrame.position.d,1f,cowFrame.yaw,abs(gait)*.018f,gait*4f-cowFrame.bump*5f)
                    for((i,animal) in IslandCow.animals(cowFrame.feedVisits,fieldTime).withIndex()){
                        val step=abs(sin(fieldTime*(if(animal.species=="hen")23f else 13f)+i))*animal.walk
                        at(animal.species,animal.position.x,animal.position.d,
                            if(animal.species=="hen")1.10f else if(i==0).87f else .96f,animal.yaw,.025f*step)
                    }
                    if(cowFrame.feed)at("hay_feed",IslandCow.GATE,IslandCow.FEED_D+.30f,.82f)
                }
            }
            if(craftZone==HouseZone.GARDEN||backdrop!=null){
                // Raised beds persist across panorama pans, like their collision footprint.
                val garden=IslandSurface.origin(HouseZone.GARDEN)
                val ox=if(backdrop!=null)garden.x-backdrop.x else 0f
                val od=if(backdrop!=null)garden.d-backdrop.d else 0f
                val sc=IslandCultivation.SOIL_SCALE
                for((index,plot) in sandbox.cultivation.plots.withIndex()){
                    val at=IslandCultivation.soilCenter(index)
                    val stage=plot.stage(sandbox.islandMillis)
                    val legacy=work==IslandSandbox.Task.FARM&&index==(sandbox.cultivation.activePlot?:0)
                    if(stage!=IslandCultivation.Stage.WILD||legacy)
                        drawCraftProp("furrows",(at.x+ox)*xRange,floor,-at.d-od,xRange*sc,yRange*sc,sc,light)
                    if(stage==IslandCultivation.Stage.GROWING||stage==IslandCultivation.Stage.RIPE||legacy)
                        for(j in -1..1)drawCraftProp(
                            if(stage==IslandCultivation.Stage.RIPE||legacy&&sandbox.elapsed>2200)"crop" else "sprout",
                            (at.x+ox+j*.28f)*xRange,floor+.056f*sc*yRange,-at.d-od,xRange*sc,yRange*sc,sc,light)
                }
            }
            val workZone=IslandSandbox.target(sandbox).zone
            if(work!=null&&craftZone==workZone&&action!=Action.SLEEP&&(!lockScreen||work!=IslandSandbox.Task.READ_NEWS)){
                val target=IslandSandbox.target(sandbox).point
                when(work){
                    IslandSandbox.Task.BRANCH -> prop("logs",target.x-.27f,target.d+.11f,.40f)
                    IslandSandbox.Task.STONE,IslandSandbox.Task.PEBBLES,IslandSandbox.Task.CAVE_DIG -> prop("stone",target.x-.25f,target.d+.11f,.68f)
                    IslandSandbox.Task.DRIFTWOOD -> prop("logs",target.x-.19f,target.d+.16f,.62f)
                    IslandSandbox.Task.FIBER,IslandSandbox.Task.PLANT -> prop("sprout",target.x-.25f,target.d+.17f,.87f)
                    IslandSandbox.Task.GATHER_CLAY->prop("clay_lump",target.x-.22f,target.d+.13f,.88f)
                    IslandSandbox.Task.BUILD_HEARTH,IslandSandbox.Task.BUILD_STOVE->prop("stone",target.x-.24f,target.d+.12f,.72f)
                    IslandSandbox.Task.GATHER_GRASS->prop("sprout",target.x-.25f,target.d+.12f,.94f)
                    IslandSandbox.Task.GATHER_BAMBOO->if(sandboxWork&&sandbox.elapsed>900)
                        prop("bamboo_bundle",target.x+.27f,target.d+.045f,.90f,24f)
                    IslandSandbox.Task.CUT_STAKES,IslandSandbox.Task.REPAIR_HUT->if(sandbox.bamboo>0&&sandboxWork)
                        prop("bamboo_bundle",target.x+.35f,target.d+.12f,.86f,18f)
                    IslandSandbox.Task.DRY_HAY,IslandSandbox.Task.FEED_COW->prop("hay_feed",target.x-.22f,target.d+.12f,.85f)
                    IslandSandbox.Task.GATHER_CRAB -> prop("wild_crab",target.x+.22f,target.d+.18f,.95f,fieldTime*30f)
                    IslandSandbox.Task.GATHER_BIRD -> if(sandbox.elapsed<1950L)
                        drawCraftProp("wild_sparrow",(target.x+regionX+.20f)*xRange,floor+.45f*yRange,-target.d-regionD-.25f,
                            .78f*xRange,.78f*yRange,.78f,light,fieldTime*40f)
                    IslandSandbox.Task.COOK_GAME -> prop("island_pot",target.x+.20f,target.d+.06f,.82f)
                    IslandSandbox.Task.FIRST_FIRE,IslandSandbox.Task.COOK_FISH -> if(!sandbox.hearth)prop("firewood",target.x+.20f,target.d+.06f,.82f)
                    IslandSandbox.Task.MAKE_KNIFE -> prop("stone",target.x-.17f,target.d+.09f,.58f)
                    IslandSandbox.Task.BUILD_DOCK,IslandSandbox.Task.BUILD_BOAT,IslandSandbox.Task.LEAF_SHELTER,IslandSandbox.Task.HUT_UPGRADE ->
                        prop("logs",target.x-.30f,target.d+.11f,.63f)
                    IslandSandbox.Task.CHOP -> {
                        prop(if(sandbox.elapsed>=2500)"stump" else "sapling",target.x+.13f,target.d-.37f,.93f)
                        if(sandboxWork&&IslandChopMotion.at(sandbox.elapsed).hit){
                            val u=((sandbox.elapsed%980)-706L).coerceAtLeast(0L)/100f
                            drawCraftProp("wood_chip",(target.x+.14f+u*.23f)*xRange,floor+(.36f+.08f*sin(u*3f))*yRange,
                                -(target.d-.38f),xRange*.48f,yRange*.48f,.48f,light,48f*u,32f*u)
                        }
                    }
                    IslandSandbox.Task.FORAGE -> if(sandbox.elapsed<850)prop(sandboxFood(sandbox),target.x-.27f,target.d+.10f,1.02f)
                    IslandSandbox.Task.READ_NEWS -> if(!sandboxWork)prop("drift_bottle",target.x+.22f,target.d+.29f,1.12f)
                    IslandSandbox.Task.MAKE_AXE,IslandSandbox.Task.TOY -> {
                        prop("logs",target.x+.23f,target.d+.23f,.50f)
                        prop("stone",target.x-.25f,target.d+.19f,.57f)
                    }
                    IslandSandbox.Task.SURVEY,IslandSandbox.Task.FOUNDATION -> {
                        prop("site_markers",siteX,10.26f,1.13f)
                    }
                    IslandSandbox.Task.BRIDGE_DECK,IslandSandbox.Task.BRIDGE_RAILS -> prop("logs",target.x-.27f,target.d+.19f,.56f)
                    else->Unit
                }
            }
        }
        val foundingZone=founding?.let(IslandFounding::plotZone)
        val plotDx=founding?.let(IslandFounding::plotOffset)?:0f
        val newCamp=(settlement?.isNew==true||founding!=null) && craft?.mode==CraftWorld.Mode.EMPTY
        val clearing=newCamp && craft?.stage==0
        if(newCamp&&craftZone==(foundingZone?:HouseZone.GARDEN)&&craft!=null){
            if(craft.stage==0&&(settlement?.phase in setOf(IslandSettlement.Phase.STAKE,IslandSettlement.Phase.READY)||founding?.phase in setOf(IslandFounding.Phase.MAKE_AXE,IslandFounding.Phase.HOUSE))){
                val posts=craftAction?.act==CraftWorld.Act.BUILD&&craftAction.elapsed>=1800L
                prop("site_markers",-.64f+plotDx,10.28f,1.10f)
                if(posts&&!reclined)prop("shelter_posts",-1.13f+plotDx,8.90f,1.4f)
            }
            if(craft.stage in 1..2&&!reclined)prop("rain_shelter",-1.13f+plotDx,8.90f,1.4f)
        }
        if(settlement?.phase==IslandSettlement.Phase.BRANCH&&craftZone==HouseZone.FOREST)prop("logs",-.88f,7.72f,.56f)
        if(settlement?.phase==IslandSettlement.Phase.STONE&&craftZone==HouseZone.RIVER)prop("stone",-.60f,7.02f,.61f)
        if(founding!=null&&craftZone==foundingZone&&craft!=null&&founding.hasHome&&!reclined){
            prop("floor",-.64f+plotDx,10.28f,1.14f);prop("walls",-.64f+plotDx,10.28f,1.14f);prop("roof",-.64f+plotDx,10.28f,1.14f)
        }
        if(craft!=null&&craftZone==(foundingZone?:HouseZone.GARDEN)){
            if(craft.mode==CraftWorld.Mode.EMPTY){
                if(craft.stage<3&&!newCamp){if(!reclined)prop("tent",-1.10f,9.2f,.89f,-8f);prop("bedroll",-.48f,8.94f,1.55f)}
                if(craft.stage>=1)prop("floor",-.64f+plotDx,10.28f,1.14f)
                if(craft.stage>=2)prop("walls",-.64f+plotDx,10.28f,1.14f)
                if(craft.stage>=3&&!reclined)prop("roof",-.64f+plotDx,10.28f,1.14f)
            }
            if(!clearing&&(founding==null||founding.phase>=IslandFounding.Phase.HOUSE))prop("workshop",.16f,8.03f,.83f,-8f)
            if(craft.wood||craftAction?.act==CraftWorld.Act.CRAFT&&craftAction.project!=CraftWorld.Project.FLOWER)
                prop("logs",.24f,7.52f,1.02f)
            val dug=craftAction?.act==CraftWorld.Act.DIG||craft.stone||craftAction?.carrying==CraftWorld.Material.STONE
            if(!clearing||dug)prop(if(dug)"hole" else "stone",-.83f,6.99f)
            if(craft.bench)prop("bench",-.59f,7.32f,1.1f)
            if(craft.flower)prop("flower",.96f,6.95f,1.52f)
            if(craft.top){
                val spin=useTop||craftAction?.project==CraftWorld.Project.TOP&&craftAction.act==CraftWorld.Act.PLAY
                prop("top",-.51f,6.19f,1.28f,if(spin)time*1050f else 0f)
            }
        }
        if(founding!=null&&action!=Action.WANDER)when(founding.phase){
            IslandFounding.Phase.BRANCH -> if(craftZone==HouseZone.FOREST)prop("logs",-.72f,7.84f,.48f)
            IslandFounding.Phase.STONE -> if(craftZone==HouseZone.RIVER)prop("stone",-.58f,7.14f,.68f)
            IslandFounding.Phase.MAKE_AXE -> if(craftZone==foundingZone){
                prop("stone",-.52f+plotDx,8.60f,.60f);prop("logs",-.23f+plotDx,8.60f,.60f)
            }
            IslandFounding.Phase.BRIDGE -> if(craftZone==HouseZone.RIVER){
                prop("logs",-.34f,8.27f,.69f)
                if(founding.elapsed>1500)prop("shelter_posts",.05f,7.90f,.42f)
                if(founding.elapsed>2900)prop("floor",.22f,7.90f,.43f,90f)
            }
            else->Unit
        }
        if(drift&&craftZone==HouseZone.SEA&&!lockScreen&&!readingDrift)
            prop("drift_bottle",.57f,12.83f,1.23f,9f*sin(fieldTime*3f))
        if(food!=null&&food.phase==IslandForage.Stage.GATHER&&food.food!=IslandForage.Food.FISH&&food.ms<1600L)
            prop(food.food.key,food.food.point.x-.26f,food.food.point.d+.06f,1.20f)
        if(giftBox&&!lockScreen&&craftZone in setOf(HouseZone.GARDEN,HouseZone.LIVING,HouseZone.SEA))prop("gift_box",.34f,7.23f,1.15f)
        if(sandbox==null&&windChime&&craftZone in setOf(HouseZone.LIVING,foundingZone?:HouseZone.GARDEN))
            drawCraftProp("wind_chime",-.70f*xRange,floor+.64f*yRange,-8.72f,xRange*1.10f,yRange*1.10f,1.10f,light,0f,6f*sin(fieldTime*2f))
        if(sandbox==null&&craftZone==HouseZone.GARDEN&&!clearing&&(founding==null||founding.phase==IslandFounding.Phase.FREE)){
            prop("furrows",-.98f,6.92f,.88f)
            val matured=farm.phase in listOf(IslandLife.Phase.HARVEST,IslandLife.Phase.COOK,IslandLife.Phase.EAT)
            val growing=farm.phase==IslandLife.Phase.GROW||farm.phase==IslandLife.Phase.WATER
            if(matured||growing)for(i in 0..5){
                if(farm.phase!=IslandLife.Phase.HARVEST||i.toFloat()/6f>=farm.progress)
                    prop(if(matured)"crop" else "sprout",-1.29f+(i%3)*.28f,6.86f+(i/3)*.31f,
                        if(growing).58f+farm.progress*.44f else .83f)
            }
            if(farmWork==IslandLife.Phase.WATER){
                val sw=sin(time*5.4f)
                prop("water_can",room.actor.x-.28f,room.actor.d+.04f,.79f,25f+sw*13f)
                for(i in 0..2){
                    val step=(time*2f+i*.32f)%1f
                    prop("rain_drop",room.actor.x-.4f-step*.16f,room.actor.d+.11f,.65f*(1f-step*.42f),0f)
                }
            }
            val haveRanch=farm.cycle>0||ranch
            if(haveRanch&&cowFrame!=null){
                prop("water_trough",IslandCow.TROUGH_X,IslandCow.TROUGH_D,.79f)
                prop("cow_fence_"+cowFrame.fence.name.lowercase(java.util.Locale.ROOT),IslandCow.GATE,(IslandCow.FRONT+IslandCow.BACK)*.5f)
                val gait=cowFrame.walk*sin(fieldTime*16f)
                drawCraftProp(if(cowFrame.eat>.42f)"cow_eating" else "cow",cowFrame.position.x*xRange,
                    floor+abs(gait)*.014f*yRange,-cowFrame.position.d,xRange,yRange,1f,light,cowFrame.yaw,gait*3f-cowFrame.bump*4f)
                if(cowFrame.feed)prop("cow_feed",IslandCow.GATE,IslandCow.FEED_D+.34f,.64f)
            }
            prop("nest_box",-.95f,10.2f,.98f)
            if(observed and 1!=0 && wetness<.4f && skyFrame?.moon==false)prop("perched_bird",-.95f,10.18f,.76f,11f*sin(fieldTime*1.20f))
            if(rainShelter||powerLantern)prop("island_lantern",-.72f,8.23f,.76f)
            if(observed and 4!=0)prop("observation_jar",.82f,7.44f,.78f)
            if(craft?.stage!=3&&(farmWork==IslandLife.Phase.COOK||farmWork==IslandLife.Phase.EAT))prop("island_pot",-.89f,7.39f,.87f)
        }
        if(craftZone==HouseZone.KITCHEN&&(farmWork==IslandLife.Phase.COOK||farmWork==IslandLife.Phase.EAT))
            prop("island_pot",.86f,8.67f,1.10f)
        if(keepsake&&(craftZone==HouseZone.LIVING||craftZone==HouseZone.GARDEN&&craft?.stage!=3))
            prop("island_crystal",if(craftZone==HouseZone.GARDEN)-.22f else -.88f,if(craftZone==HouseZone.GARDEN)8.21f else 8.54f,.73f)
        if(sandbox==null&&craftZone==HouseZone.CAVE&&!keepsake)prop("cave_token",1.41f,8.42f,.85f)
        if(craftZone==HouseZone.FOREST&&targets){
            prop("target",1.03f,7.58f,1.1f,-16f)
            if(action!=Action.WANDER){
                val q=(fieldTime*.75f)%1f
                if(q<.6f)prop("aim_star",room.actor.x+(1.03f-room.actor.x)*(q/.6f),7.28f+(q/.6f)*.27f,.72f)
            }
        }
        if(sandbox==null&&craftZone==HouseZone.FOREST){
            val carry=craftAction?.carrying==CraftWorld.Material.WOOD
            val cut=craftAction?.act==CraftWorld.Act.CHOP&&craftAction.elapsed>3100
            prop(if(carry||cut)"stump" else "sapling",-.9f,7.67f,1.08f)
        }
        if(sandbox==null&&craftZone==HouseZone.RIVER) {
            if(settlement?.surveying!=true&&craftAction?.carrying!=CraftWorld.Material.PLANT)prop("flower",.39f,7.43f,1.45f)
            prop("flower",.38f,8.63f,1.21f)
        }
        if(craftZone!=null && !lockScreen && skyFrame!=null && wetness<.55f) {
            val farBankLife=if(sandbox!=null&&craftZone==HouseZone.RIVER)
                IslandFarBank.wildlife(RoomPoint(room.actor.x-regionX,room.actor.d-regionD),fieldTime,skyFrame.moon) else emptyList()
            for (wild in FieldLife.at(craftZone,fieldTime,skyFrame.moon,!butterfly).filter{ sandbox==null||it.species in setOf(FieldLife.Species.BUTTERFLY,FieldLife.Species.FIREFLY) }+farBankLife) {
                val mesh=craftMeshes.getOrPut(wild.species.name) {
                    val id=IntArray(1);glGenBuffers(1,id,0)
                    val g=when(wild.species) {
                        FieldLife.Species.BIRD->CppLife.bird()
                        FieldLife.Species.BUTTERFLY->CppLife.butterfly()
                        FieldLife.Species.FISH->CppLife.fish()
                        FieldLife.Species.FIREFLY->CppLife.firefly()
                    }
                    id[0] to uploadMesh(g,id[0])
                }
                Matrix.setIdentityM(m,0)
                Matrix.translateM(m,0,(wild.x+regionX)*xRange,floor+wild.y*yRange,-wild.d-regionD)
                Matrix.rotateM(m,0,wild.yaw,0f,1f,0f)
                Matrix.rotateM(m,0,wild.roll,0f,0f,1f)
                Matrix.scaleM(m,0,xRange*wild.scale*wild.flutter,yRange*wild.scale,wild.scale)
                drawMesh(mesh.first,mesh.second,identityPalette,0,if(wild.species==FieldLife.Species.FIREFLY)1f else light)
            }
        }
        if(trace!=null){
            val j=trace.kind.ordinal
            if(traceVbos[j]==0){
                val id=IntArray(1);glGenBuffers(1,id,0);traceVbos[j]=id[0]
                traceVertices[j]=uploadMesh(RoomTraceMeshes.mesh(trace.kind),id[0])
            }
            Matrix.setIdentityM(m,0)
            Matrix.translateM(m,0,trace.x*xRange,floor+.035f*yRange,-trace.d)
            Matrix.scaleM(m,0,xRange,yRange,1f)
            drawMesh(traceVbos[j],traceVertices[j],identityPalette,0,light)
        }
        if(leaf){
            if(leafVbo==0){
                val id=IntArray(1);glGenBuffers(1,id,0);leafVbo=id[0]
                leafVertices=uploadMesh(RoomMeshes.leafSouvenir(),leafVbo)
            }
            Matrix.setIdentityM(m,0)
            Matrix.translateM(m,0,-.82f*xRange,floor+.04f*yRange,-7.1f)
            Matrix.scaleM(m,0,xRange,yRange,1f)
            drawMesh(leafVbo,leafVertices,identityPalette,0,light)
        }
        if(butterfly){
            if(butterflyVbo==0){
                val id=IntArray(1);glGenBuffers(1,id,0);butterflyVbo=id[0]
                butterflyVertices=uploadMesh(RoomMeshes.butterfly(),butterflyVbo)
            }
            Matrix.setIdentityM(m,0)
            Matrix.translateM(m,0,(sin(time*.9f)*.90f+.27f)*xRange,
                floor+(.80f+.13f*sin(time*2.1f))*yRange,-6.7f-cos(time*.75f)*.52f)
            Matrix.rotateM(m,0,25f*cos(time*27f),0f,0f,1f)
            drawMesh(butterflyVbo,butterflyVertices,identityPalette,0,light)
        }
        if(vertices>0){
            actorMatrix.copyInto(m)
            if(lockScreen)lockScissor(w,h)
            if(settings.lineBoil){
                // Back-facing shell uses the same skinning/eye-closure pose.
                // Depth remains enabled, so foreground scenery still wins.
                glEnable(GL_CULL_FACE);glCullFace(GL_FRONT)
                glUniform3f(lineBoilUniform,1f,LineBoil.frame(time).toFloat(),0f)
                glUniform2f(lineViewportUniform,2f/w.coerceAtLeast(1),2f/h.coerceAtLeast(1))
                drawMesh(vbo,vertices,palette,settings.style.ordinal,light,blink)
                glUniform3f(lineBoilUniform,0f,0f,0f)
                glCullFace(GL_BACK);glDisable(GL_CULL_FACE)
            }
            drawMesh(vbo,vertices,palette,settings.style.ordinal,light,blink)
            if(lockScreen)glDisable(GL_SCISSOR_TEST)
        }
        if(torch){
            val flicker=IslandTorch.strength(fieldTime)
            val span=size*(.98f+.05f*flicker)
            val grip=.13f*span
            drawCraftProp("hand_torch",gripX-torchX*grip,gripY-torchY*grip,gripZ-torchZ*grip,
                size,span,size,light,pose.yaw*57.29578f,pitch=torchPitch)
        }
        if(vertices>0&&!lockScreen&&playing?.carryLogs==true){
            val h=rig?.takeIf{it.hasHands()}
            if(h!=null){
                val a=h.handPosition(palette,"right")
                val b=h.handPosition(palette,"left")
                val gripWidth=kotlin.math.hypot(a[0]-b[0],a[2]-b[2])*size
                for(i in 0..2)a[i]=(a[i]+b[i])*.5f
                // Push only the bundle rim past the palms, in actor space. A fixed
                // world-Z correction would show the log on the back when turning.
                a[2]+=.11f
                Matrix.multiplyMV(handWorld,0,actorMatrix,0,a,0)
                val thickness=(gripWidth*1.6f).coerceIn(size*.52f,size*.92f)
                val length=(gripWidth/.263f).coerceIn(thickness,size*3.0f)
                drawCraftProp("logs",handWorld[0],handWorld[1]-.048f*size,handWorld[2],
                    thickness,thickness,length,light,pose.yaw*57.29578f+90f,0f)
            }else {
                // Limbless models push a short bundle on the ground instead of levitating it.
                drawCraftProp("logs",actorMatrix[12]+actorMatrix[8]*.36f,floor+terrain*yRange,actorMatrix[14]+actorMatrix[10]*.36f,
                    size*.54f,size*.54f,size*.54f,light,pose.yaw*57.29578f+90f,0f)
            }
        }
        if(vertices>0&&!lockScreen&&fishingVisual!=null){
            fun seg(kind:String,a:IslandFishing.Point,b:IslandFishing.Point,width:Float,shade:Float){
                val dx=b.x-a.x;val dy=b.y-a.y;val dz=b.z-a.z
                val h=kotlin.math.hypot(dx,dz)
                val len=kotlin.math.hypot(dy,h)
                if(len>.0001f)drawCraftProp(kind,a.x,a.y,a.z,width,len,width,shade,
                    yaw=kotlin.math.atan2(dx,dz)*57.29578f,pitch=kotlin.math.atan2(h,dy)*57.29578f)
            }
            val realHand=rig?.takeIf{it.hasHands()}?.handPosition(palette)
            if(realHand!=null)Matrix.multiplyMV(handWorld,0,actorMatrix,0,realHand,0)
            val grip=if(realHand!=null)IslandFishing.Point(handWorld[0],handWorld[1],handWorld[2])
                else IslandFishing.Point(actorMatrix[12]+size*.26f,actorY+size*.49f,actorMatrix[14]+size*.10f)
            val water=IslandFishing.Point(
                if(aboard)actorMatrix[12]+.87f*xRange else .94f*xRange,
                floor+.027f*yRange,-distance+.53f)
            val hand=grip.copy(x=grip.x+size*.12f,y=grip.y+size*.15f,z=grip.z+.03f)
            val basket=IslandFishing.Point(actorMatrix[12]-.36f*xRange,
                floor+(if(aboard).18f else .13f)*yRange,-distance+.37f)
            val tip=fishingVisual.rodTip(grip,grip.mix(water,.79f).lift(.55f*size))
            drawCraftProp("catch_basket",basket.x,basket.y-.105f*yRange,basket.z,xRange*.92f,yRange*.92f,.92f,light)
            if(fishingVisual.phase==IslandFishing.Phase.DONE)
                drawCraftProp("caught_fish",basket.x,basket.y,basket.z,xRange*.58f,yRange*.58f,.52f,light,22f,16f)
            if(fishingVisual.showRod){
                val middle=grip.mix(tip,.54f).lift(.12f*fishingVisual.rodBend*size)
                seg("rod_section",grip,middle,.024f*size,light)
                seg("rod_section",middle,tip,.016f*size,light)
                fishingVisual.lineEnd(water,hand,basket)?.let{end->
                    var from=tip
                    for(i in 1..7){
                        val to=fishingVisual.linePoint(tip,end,i/7f)
                        seg("fishing_thread",from,to,.009f*size,1f)
                        from=to
                    }
                }
            }
            if(fishingVisual.showBobber){
                val float=fishingVisual.bobber(water)
                drawCraftProp("bright_float",float.x,float.y,float.z,xRange*.80f,yRange*.80f,.80f,1f)
            }
            fishingVisual.fishPosition(water,hand,basket)?.let{fish->
                drawCraftProp("caught_fish",fish.x,fish.y,fish.z,xRange*.92f,yRange*.92f,.84f,light,55f,
                    (if(fishingVisual.phase==IslandFishing.Phase.HOLD)14f else 47f)+12f*sin(time*20f))
            }
            if(fishingVisual.ripple>.23f)for(i in 0..4){
                val a=i*1.25663f
                val rr=.065f+.16f*(1f-fishingVisual.ripple)+.03f*sin(time*12f)
                drawCraftProp("fishing_splash",water.x+cos(a)*rr,water.y+.055f*sin(i+.9f)*fishingVisual.ripple,
                    water.z+sin(a)*rr,xRange*.60f,yRange*.70f,.70f,1f,a*57.3f)
            }
        }
        if(vertices>0&&!lockScreen&&room.action!=Action.WANDER){
            val held=when{
                sandboxWork&&(sandbox?.active==IslandSandbox.Task.CHOP||sandbox?.active==IslandSandbox.Task.GATHER_BAMBOO)&&rig?.hasHands()==true -> "axe"
                sandboxWork&&sandbox?.active==IslandSandbox.Task.FORAGE&&sandbox.elapsed>=850 -> sandboxFood(sandbox)
                sandboxWork&&sandbox?.active==IslandSandbox.Task.EAT -> sandboxFood(sandbox)
                sandboxWork&&sandbox?.active==IslandSandbox.Task.READ_NEWS -> "drift_letter"
                sandboxWork&&sandbox?.active==IslandSandbox.Task.FARM -> "water_can"
                readingDrift -> "drift_letter"
                food!=null&&food.phase==IslandForage.Stage.GATHER&&food.food==IslandForage.Food.FISH&&food.ms<3300 -> "island_rod"
                food!=null&&(food.phase!=IslandForage.Stage.GATHER||food.ms>=1600) -> food.food.key
                founding?.phase==IslandFounding.Phase.CHOP&&habitatKey?.first==HouseZone.FOREST -> "axe"
                else -> null
            }
            if(held!=null){
                val hand=rig?.takeIf{it.hasHands()}?.handPosition(palette)
                if(hand!=null)Matrix.multiplyMV(handWorld,0,actorMatrix,0,hand,0)
                val hx=if(hand!=null)handWorld[0] else actorMatrix[12]+.31f*size
                val hy=if(hand!=null)handWorld[1]-.04f*size else actorY+.18f*size
                val hz=if(hand!=null)handWorld[2]+if(held=="axe")0f else .07f*size else actorMatrix[14]+.24f*size
                val heft=if(held=="island_rod")1.15f else .86f
                drawCraftProp(held,hx,hy,hz,size*heft,size*heft,size*heft,light,pose.yaw*57.3f,
                    if(held=="island_rod")-38f+9f*sin(time*2.4f) else 0f,
                    pitch=if(held=="axe")activity?.chop?.toolTilt?:0f else 0f)
            }
        }
        if(craftAction!=null&&vertices>0&&!lockScreen){
            val item=when(craftAction.act){
                CraftWorld.Act.CARRY->when(craftAction.carrying){
                    CraftWorld.Material.WOOD->"logs"
                    CraftWorld.Material.STONE->"stone"
                    CraftWorld.Material.PLANT->"flower"
                    null->null
                }
                CraftWorld.Act.CHOP->"axe".takeIf{room.action!=Action.WANDER&&rig?.hasHands()==true}
                CraftWorld.Act.DIG->"spade".takeIf{room.action!=Action.WANDER&&rig?.hasHands()==true}
                else->null
            }
            if(item!=null){
                val hasHands=rig?.hasHands()==true
                val hand=if(hasHands)rig?.handPosition(palette) else null
                if(hand!=null)Matrix.multiplyMV(handWorld,0,actorMatrix,0,hand,0)
                val ground=if(item=="logs").13f else .1f
                val x=if(hand!=null)handWorld[0] else actorMatrix[12]+.22f*size
                val y=if(hand!=null)handWorld[1]-.045f*size else floor+ground*yRange
                val z=if(hand!=null)handWorld[2]+.055f*size else actorMatrix[14]+.21f*size
                drawCraftProp(item,x,y,z,size*.72f,size*.72f,size*.72f,light,pose.yaw*57.3f,
                    if(item=="axe"||item=="spade")-31f+52f*sin(time*6.6f) else 0f)
            }
        }
        if(playing?.prop!=null&&vertices>0)
            drawActivity(playing,palette,pose.yaw,floor,size,light,w,h,lockScreen)
        run {
            val visibleItems=if(founding==null)room.items else room.items.filter{(ballGift&&it.kind==ToyKind.BALL)||it.kind==ToyKind.IMPORTED||it.id>4L}
            for(item in visibleItems){
                val k=item.kind.ordinal;val count=toyVertices[k]
                if(count==0)continue
                Matrix.setIdentityM(m,0)
                val s=item.kind.size*unit
                if(room.held==item.id&&vertices>0){
                    val hand=rig?.handPosition(palette)?:floatArrayOf(.25f,.55f,.15f,1f)
                    Matrix.multiplyMV(handWorld,0,actorMatrix,0,hand,0)
                    Matrix.translateM(m,0,handWorld[0],handWorld[1]-s*.45f,handWorld[2]+s*.12f)
                }else Matrix.translateM(m,0,item.x*xRange,floor+RoomMeshes.rugHeight(activeRoomTheme,item.x,item.d)*yRange+item.elevation*unit,-item.d)
                if(item.kind==ToyKind.BALL&&item.rollDegrees!=0f){
                    Matrix.translateM(m,0,0f,s*.5f,0f)
                    Matrix.rotateM(m,0,item.rollDegrees,item.rollAxisX,0f,item.rollAxisZ)
                    Matrix.translateM(m,0,0f,-s*.5f,0f)
                }
                Matrix.scaleM(m,0,s,s,s)
                val clipHeld=lockScreen&&room.held==item.id&&vertices>0
                if(clipHeld)lockScissor(w,h)
                drawMesh(toyVbos[k],count,identityPalette,0,light)
                if(clipHeld)glDisable(GL_SCISSOR_TEST)
            }
        }
        glDisable(GL_DEPTH_TEST)
        if(!lockScreen&&vertices>0&&reaction!=null&&!rolling&&pose.contact<.05f)
            drawReaction(reaction,aspect,reclined)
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
        residentHit=null
        if(!lockScreen&&vertices>0&&!rolling&&!reclined&&pose.contact<.05f){
            pointIn[0]=0f;pointIn[1]=.56f;pointIn[2]=0f;pointIn[3]=1f
            Matrix.multiplyMV(handWorld,0,actorMatrix,0,pointIn,0)
            Matrix.multiplyMV(pointClip,0,vp,0,handWorld,0)
            val ww=pointClip[3]
            if(ww>.12f){
                val x=pointClip[0]/ww;val y=pointClip[1]/ww
                val ratio=(size*6f/ww).coerceIn(.2f,1.65f)
                if(abs(x)<1f&&abs(y)<1f)
                    residentHit=floatArrayOf(.5f+.5f*x,.5f-.5f*y,(.25f*ratio/xRange).coerceIn(.037f,.21f),(.25f*ratio/yRange).coerceIn(.045f,.29f))
                if(speechCue!=null){
                    pointIn[1]=.98f
                    Matrix.multiplyMV(handWorld,0,actorMatrix,0,pointIn,0)
                    Matrix.multiplyMV(pointClip,0,vp,0,handWorld,0)
                    val headW=pointClip[3]
                    if(headW>.12f)bubble.draw(speechCue.text,speechCue.alpha,pointClip[0]/headW,pointClip[1]/headW,aspect)
                }
            }
        }
        if(!lockScreen&&wetness>.01f&&craftZone?.let(FieldTravel::isOutdoor)==true)drawRain(fieldTime,if(rainShelter)wetness*.27f else wetness,aspect)
    }
    private fun drawReaction(cue:ReactionCue,aspect:Float,reclined:Boolean){
        pointIn[0]=0f;pointIn[1]=if(reclined).78f else .88f;pointIn[2]=.08f;pointIn[3]=1f
        Matrix.multiplyMV(handWorld,0,actorMatrix,0,pointIn,0)
        Matrix.multiplyMV(pointClip,0,vp,0,handWorld,0)
        val w=pointClip[3]
        if(w<=.12f)return
        val x=pointClip[0]/w;val y=pointClip[1]/w
        val projected=(6f/w).coerceIn(.5f,2f)
        val offset=ReactionScreen.place(x,y,(.20f*projected/aspect).coerceAtMost(.48f),
            (.15f*projected).coerceAtMost(.37f),aspect,cue)?:return
        val ix=cue.icon.ordinal
        if(reactionVbos[ix]==0){
            val id=IntArray(1);glGenBuffers(1,id,0);reactionVbos[ix]=id[0]
            reactionVertices[ix]=uploadMesh(ReactionMeshes.mesh(cue.icon),id[0])
        }
        vp.copyInto(savedReactionVp)
        Matrix.setIdentityM(vp,0)
        Matrix.setIdentityM(m,0)
        Matrix.translateM(m,0,offset.x,offset.y,0f)
        Matrix.scaleM(m,0,offset.scaleX,offset.scaleY,offset.scaleY)
        drawMesh(reactionVbos[ix],reactionVertices[ix],identityPalette,3,1f)
        savedReactionVp.copyInto(vp)
    }
    private fun lockScissor(w:Int,h:Int){
        glEnable(GL_SCISSOR_TEST)
        glScissor(viewportLeft,viewportBottom+LockScreenFraming.scissorBottom(h),w,LockScreenFraming.scissorHeight(h))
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
    private fun drawActivity(activity:ActivityPose,palette:FloatArray,yaw:Float,floor:Float,size:Float,light:Float,w:Int,h:Int,lockScreen:Boolean){
        if(activityVbos[0]==0){
            glGenBuffers(activityVbos.size,activityVbos,0)
            activityVertices[0]=uploadMesh(ActivityMeshes.book(),activityVbos[0])
            activityVertices[1]=uploadMesh(ActivityMeshes.page(),activityVbos[1])
            activityVertices[2]=uploadMesh(ActivityMeshes.controller(),activityVbos[2])
        }
        val book=activity.prop==ActivityKind.READ
        val hasHands=!activity.handless && rig!=null
        Matrix.setIdentityM(m,0)
        if(hasHands){
            val human=checkNotNull(rig)
            Matrix.multiplyMV(handWorld,0,actorMatrix,0,human.handPosition(palette),0)
            Matrix.multiplyMV(leftHandWorld,0,actorMatrix,0,human.handPosition(palette,"left"),0)
            val x=(handWorld[0]+leftHandWorld[0])*.5f
            val y=(handWorld[1]+leftHandWorld[1])*.5f
            val z=(handWorld[2]+leftHandWorld[2])*.5f
            Matrix.translateM(m,0,x,y+.028f*size,z)
        }else{
            val reach=.43f*size
            Matrix.translateM(m,0,actorMatrix[12]+sin(yaw)*reach,floor+.085f*size,actorMatrix[14]+cos(yaw)*reach)
        }
        Matrix.rotateM(m,0,yaw*180f/PI.toFloat(),0f,1f,0f)
        Matrix.scaleM(m,0,size,size,size)
        if(lockScreen)lockScissor(w,h)
        val k=if(book) 0 else 2
        drawMesh(activityVbos[k],activityVertices[k],identityPalette,0,light)
        if(book && activity.pageTurn>.01f){
            Matrix.translateM(m,0,0f,.03f,0f)
            Matrix.rotateM(m,0,-145f*activity.pageTurn,0f,0f,1f)
            drawMesh(activityVbos[1],activityVertices[1],identityPalette,0,light)
        }
        if(lockScreen)glDisable(GL_SCISSOR_TEST)
    }
    private fun drawSky(frame:DaySky.Frame,aspect:Float,look:Float){
        glDisable(GL_DEPTH_TEST);glDisable(GL_BLEND);glUseProgram(skyProgram)
        glBindBuffer(GL_ARRAY_BUFFER,bgVbo)
        glEnableVertexAttribArray(skyLocations[0])
        glVertexAttribPointer(skyLocations[0],2,GL_FLOAT,false,8,0)
        fun rgb(location:Int,c:Int)=glUniform3f(location,((c shr 16)and 255)/255f,((c shr 8)and 255)/255f,(c and 255)/255f)
        rgb(skyLocations[1],frame.top);rgb(skyLocations[2],frame.horizon)
        glUniform2f(skyLocations[3],frame.x,frame.y)
        glUniform1f(skyLocations[4],aspect.coerceAtLeast(.1f))
        glUniform1f(skyLocations[5],frame.moonMix)
        glUniform1f(skyLocations[6],frame.star)
        glUniform1f(skyLocations[7],look)
        glUniform1f(skyLocations[8],frame.bodyVisibility)
        glDrawArrays(GL_TRIANGLE_STRIP,0,4)
        glDisableVertexAttribArray(skyLocations[0]);glBindBuffer(GL_ARRAY_BUFFER,0)
    }

    private fun drawIslandFootprints(marks:List<IslandFootprints.Mark>,center:RoomPoint,floor:Float,
                                     xRange:Float,yRange:Float,light:Float){
        if(footprintProgram==0){
            footprintProgram=program(
                """attribute vec2 aPos;uniform mat4 uVP;uniform vec3 uOrigin;uniform vec3 uRight;uniform vec3 uFwd;
                    varying vec2 uv;void main(){uv=aPos;gl_Position=uVP*vec4(uOrigin+uRight*aPos.x+uFwd*aPos.y,1.0);}""",
                """precision mediump float; varying vec2 uv; uniform vec4 uColor;
                    void main(){float sole=length((uv-vec2(0.0,0.27))/vec2(0.73,0.63));
                    float heel=length((uv-vec2(0.0,-0.60))/vec2(0.57,0.36));
                    float ink=1.0-smoothstep(0.60,0.98,min(sole,heel));
                    gl_FragColor=vec4(uColor.rgb,uColor.a*ink);}""")
            footprintLocations=intArrayOf(glGetAttribLocation(footprintProgram,"aPos"),
                glGetUniformLocation(footprintProgram,"uVP"),glGetUniformLocation(footprintProgram,"uOrigin"),
                glGetUniformLocation(footprintProgram,"uRight"),glGetUniformLocation(footprintProgram,"uFwd"),
                glGetUniformLocation(footprintProgram,"uColor"))
        }
        val l=footprintLocations
        glUseProgram(footprintProgram);glBindBuffer(GL_ARRAY_BUFFER,bgVbo)
        glEnableVertexAttribArray(l[0]);glVertexAttribPointer(l[0],2,GL_FLOAT,false,8,0)
        glUniformMatrix4fv(l[1],1,false,vp,0)
        glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA);glDepthMask(false)
        for(mark in marks){
            val x=mark.x-center.x;val d=mark.d-center.d
            if(kotlin.math.abs(x)>7f||d !in 2f..18f)continue
            val rX=cos(mark.yaw)*.061f;val rD=sin(mark.yaw)*.061f
            val fX=sin(mark.yaw)*.115f;val fD=-cos(mark.yaw)*.115f
            fun h(dx:Float,dd:Float)=IslandTerrain.worldHeight(mark.x+dx,mark.d+dd)
            val z=h(0f,0f)+.006f
            glUniform3f(l[2],x*xRange,floor+z*yRange,-d)
            glUniform3f(l[3],rX*xRange,(h(rX,rD)-h(-rX,-rD))*.5f*yRange,-rD)
            glUniform3f(l[4],fX*xRange,(h(fX,fD)-h(-fX,-fD))*.5f*yRange,-fD)
            val k=.62f+.38f*light
            glUniform4f(l[5],((mark.color shr 16)and 255)/255f*k,((mark.color shr 8)and 255)/255f*k,
                (mark.color and 255)/255f*k,mark.alpha)
            glDrawArrays(GL_TRIANGLE_STRIP,0,4)
        }
        glDisableVertexAttribArray(l[0]);glBindBuffer(GL_ARRAY_BUFFER,0)
        glDepthMask(true);glDisable(GL_BLEND);glUseProgram(modelProgram)
    }

    private fun drawRain(t:Float,amount:Float,aspect:Float){
        if(rainProgram==0)rainProgram=program(
            """attribute vec2 aPos; varying vec2 vUv; void main(){ vUv=(aPos+1.0)*0.5; gl_Position=vec4(aPos,0.,1.); }""",
            """precision mediump float; varying vec2 vUv;
            uniform float uTime; uniform float uAmount; uniform float uAspect;
            float rain(vec2 uv,float offset,float freq){
                float x=(uv.x*max(uAspect,0.4)+uv.y*(0.075+0.155*uAmount))*freq+offset;
                float row=floor(x);
                float life=fract(uv.y*(2.7+offset)+uTime*(1.6+offset)+fract(row*0.61803+offset)*1.89);
                float tip=smoothstep(.01,.055,life)*(1.0-smoothstep(.10,.23,life));
                return (1.0-smoothstep(.023,.101,abs(fract(x)-.5)))*tip;
            }
            void main(){
                float d=rain(vUv,.31,150.0)*.46+rain(vUv,1.17,82.0)*.66;
                gl_FragColor=vec4(.70,.84,.91,min(.41,d*uAmount*.78));
            }"""
        )
        glDisable(GL_DEPTH_TEST);glEnable(GL_BLEND);glBlendFunc(GL_SRC_ALPHA,GL_ONE_MINUS_SRC_ALPHA)
        glUseProgram(rainProgram);glBindBuffer(GL_ARRAY_BUFFER,bgVbo)
        val a=glGetAttribLocation(rainProgram,"aPos")
        glEnableVertexAttribArray(a);glVertexAttribPointer(a,2,GL_FLOAT,false,8,0)
        glUniform1f(glGetUniformLocation(rainProgram,"uTime"),t%297f)
        glUniform1f(glGetUniformLocation(rainProgram,"uAmount"),amount)
        glUniform1f(glGetUniformLocation(rainProgram,"uAspect"),aspect)
        glDrawArrays(GL_TRIANGLE_STRIP,0,4)
        glDisableVertexAttribArray(a);glBindBuffer(GL_ARRAY_BUFFER,0)
        glDisable(GL_BLEND)
    }

    private fun sandboxFood(state:IslandSandbox.State):String = when(IslandSandbox.forageKind(state)){
        IslandSandbox.ForageKind.BERRY -> "block_berries"
        IslandSandbox.ForageKind.NUT -> "nuts"
        IslandSandbox.ForageKind.FRUIT -> "fruit"
    }
    private val craftMeshes=mutableMapOf<String,Pair<Int,Int>>()
    private fun drawCraftProp(kind:String,x:Float,y:Float,z:Float,sx:Float,sy:Float,sz:Float,light:Float,yaw:Float=0f,roll:Float=0f,pitch:Float=0f){
        val mesh=craftMeshes.getOrPut(kind){val id=IntArray(1);glGenBuffers(1,id,0);id[0] to uploadMesh(IslandCabin.mesh(kind)?:IslandLifeExtras.mesh(kind)?:SandboxAccentProps.mesh(kind)?:IslandWildlife.mesh(kind)?:IslandVignettes.mesh(kind)?:BlockIslandProps.mesh(kind)?:IslandDelightProps.mesh(kind)?:StarterProps.mesh(kind)?:IslandProps.mesh(kind)?:IslandExtras.mesh(kind)?:RoomMeshes.craft(kind),id[0])}
        Matrix.setIdentityM(m,0)
        Matrix.translateM(m,0,x,y,z)
        Matrix.rotateM(m,0,yaw,0f,1f,0f)
        Matrix.rotateM(m,0,pitch,1f,0f,0f)
        Matrix.rotateM(m,0,roll,0f,0f,1f)
        Matrix.scaleM(m,0,sx,sy,sz)
        drawMesh(mesh.first,mesh.second,identityPalette,0,light)
    }

    private fun drawMesh(id:Int,count:Int,palette:FloatArray,style:Int,light:Float,blink:Float=0f,tree:IslandTreeCamera.Adjustment?=null){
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
        val useBlink=id==vbo && blinkVbo!=0 && blink>0f
        glUniform1f(blinkUniform,if(!useBlink)0f else if(blinkBinary){if(blink>.5f)1f else 0f} else blink.coerceAtMost(1f))
        if(useBlink){
            glBindBuffer(GL_ARRAY_BUFFER,blinkVbo)
            glEnableVertexAttribArray(blinkPosAttr)
            glVertexAttribPointer(blinkPosAttr,3,GL_FLOAT,false,if(blinkNormAvailable)24 else 12,0)
            if(blinkNormAvailable){
                glEnableVertexAttribArray(blinkNormAttr)
                glVertexAttribPointer(blinkNormAttr,3,GL_FLOAT,false,24,12)
            }
        }
        val first=tree?.fadeFirst?:-1
        val faded=tree?.fadeCount?:0
        if(tree!=null&&first>=0&&faded>0&&first+faded<=count){
            if(first>0)glDrawArrays(GL_TRIANGLES,0,first)
            glUniform1f(treeFadeUniform,tree.fade)
            glDrawArrays(GL_TRIANGLES,first,faded)
            glUniform1f(treeFadeUniform,0f)
            val end=first+faded
            if(end<count)glDrawArrays(GL_TRIANGLES,end,count-end)
        }else glDrawArrays(GL_TRIANGLES,0,count)
        if(useBlink){
            glDisableVertexAttribArray(blinkPosAttr)
            if(blinkNormAvailable)glDisableVertexAttribArray(blinkNormAttr)
        }
        for(id in attrs)glDisableVertexAttribArray(id)
        glBindBuffer(GL_ARRAY_BUFFER,0)
    }
    fun release(){
        bubble.release()
        if(rainProgram!=0)glDeleteProgram(rainProgram)
        craftMeshes.values.forEach{glDeleteBuffers(1,intArrayOf(it.first),0)}
        craftMeshes.clear()
        traceVbos.filter{it!=0}.toIntArray().let{if(it.isNotEmpty())glDeleteBuffers(it.size,it,0)}
        if(blinkVbo!=0)glDeleteBuffers(1,intArrayOf(blinkVbo),0)
        if(butterflyVbo!=0)glDeleteBuffers(1,intArrayOf(butterflyVbo),0)
        if(leafVbo!=0)glDeleteBuffers(1,intArrayOf(leafVbo),0)
        reactionVbos.filter{it!=0}.toIntArray().let{if(it.isNotEmpty())glDeleteBuffers(it.size,it,0)}
        if(vbo!=0)glDeleteBuffers(2,intArrayOf(vbo,bgVbo),0)
        if(scenicVbo!=0)glDeleteBuffers(2,intArrayOf(scenicVbo,meadowVbo),0)
        if(roomVbo!=0){glDeleteBuffers(1,intArrayOf(roomVbo),0);glDeleteBuffers(toyVbos.size,toyVbos,0)}
        if(activityVbos[0]!=0)glDeleteBuffers(activityVbos.size,activityVbos,0)
        if(modelProgram!=0)glDeleteProgram(modelProgram)
        if(contactProgram!=0)glDeleteProgram(contactProgram)
        if(footprintProgram!=0)glDeleteProgram(footprintProgram)
        if(skyProgram!=0)glDeleteProgram(skyProgram)
    }
}
