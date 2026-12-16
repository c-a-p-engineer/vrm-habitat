package io.github.capengineer.vrmhabitat

import android.content.Context
import android.opengl.EGL14.*
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Owns all EGL/GLES state on one render thread, shared by preview and wallpaper. */
class RenderLoop(private val context:Context,private val lockScreenActive:()->Boolean={false},private val onError:(String)->Unit={}){
    private val thread=HandlerThread("HabitatGL").apply{start()}
    private val handler=Handler(thread.looper)
    private var display:EGLDisplay=EGL_NO_DISPLAY
    private var eglContext:EGLContext=EGL_NO_CONTEXT
    private var eglSurface:EGLSurface=EGL_NO_SURFACE
    private var scene:GpuScene?=null
    private var geometry:Geometry?=null
    private var settings=SceneStore.read(context)
    private var visible=false
    private var width=0;private var height=0
    private val tumble=OrientationTumble()
    private val director=HabitatDirector(SystemClock.elapsedRealtime())
    private var selectedRoomTheme=RoomStore.theme(context)
    private val roomPlay=RoomPlay(SystemClock.elapsedRealtime())
    private var props:Geometry?=null
    private var layoutItems=emptyList<RoomItem>()
    private var lastFrame=0L
    private var light=settings.light()
    private var lightAt=0L
    private var lockScreen=false
    private var lockCheckAt=Long.MIN_VALUE
    @Volatile private var closed=false
    private val frame=Runnable{draw()}
    private fun submit(block:()->Unit){if(!closed)handler.post{try{block()}catch(e:Exception){fail(e)}}}
    private fun fail(e:Exception){Log.e("HabitatGL","Render failure",e);handler.removeCallbacks(frame);onError(e.message?:"GPU error");destroyEgl()}
    fun surface(surface:Surface,w:Int,h:Int)=submit{
        if(scene==null){
            check(surface.isValid){"Surface unavailable"}
            initEgl(surface)
        }
        width=w;height=h;schedule()
    }
    private fun initEgl(surface:Surface){
        display=eglGetDisplay(EGL_DEFAULT_DISPLAY);check(display!=EGL_NO_DISPLAY)
        check(eglInitialize(display,IntArray(2),0,IntArray(2),0))
        val config=arrayOfNulls<EGLConfig>(1);val count=IntArray(1)
        check(eglChooseConfig(display,intArrayOf(EGL_RENDERABLE_TYPE,EGL_OPENGL_ES2_BIT,EGL_SURFACE_TYPE,EGL_WINDOW_BIT,EGL_RED_SIZE,8,EGL_GREEN_SIZE,8,EGL_BLUE_SIZE,8,EGL_DEPTH_SIZE,16,EGL_NONE),0,config,0,1,count,0)&&count[0]>0)
        eglContext=eglCreateContext(display,config[0],EGL_NO_CONTEXT,intArrayOf(EGL_CONTEXT_CLIENT_VERSION,2,EGL_NONE),0)
        check(eglContext!=EGL_NO_CONTEXT)
        eglSurface=eglCreateWindowSurface(display,config[0],surface,intArrayOf(EGL_NONE),0)
        check(eglSurface!=EGL_NO_SURFACE&&eglMakeCurrent(display,eglSurface,eglSurface,eglContext))
        eglSwapInterval(display,1)
        scene=GpuScene().also{it.init();it.setRoomTheme(selectedRoomTheme);it.upload(geometry);if(props!=null)it.uploadProp(props)}
    }
    fun model(g:Geometry?)=submit{geometry=g;scene?.upload(g);schedule()}
    fun settings(s:SceneSettings)=submit{settings=s;light=s.light();lightAt=0;schedule()}
    fun visible(v:Boolean)=submit{visible=v;if(!v)tumble.clear();lastFrame=0L;lockCheckAt=Long.MIN_VALUE;schedule()}
    fun rotation(quarterTurns:Int,wallVisible:Boolean)=submit{
        tumble.observe(quarterTurns,SystemClock.elapsedRealtime(),wallVisible);schedule()
    }
    fun action(a:Action)=submit{director.select(a);if(a==Action.PLAY)roomPlay.request()else roomPlay.cancel();schedule()}
    fun roomTheme(theme:RoomTheme)=submit{selectedRoomTheme=theme;scene?.setRoomTheme(theme);schedule()}
    fun room(items:List<RoomItem>,prop:Geometry?)=submit{
        if(items!=layoutItems){layoutItems=items.toList();roomPlay.replace(layoutItems)}
        if(props!==prop){props=prop;scene?.uploadProp(prop)};schedule()
    }
    fun play()=submit{roomPlay.request();schedule()}
    fun tap()=submit{director.tap(.5f,.45f);schedule()}
    fun tap(x:Float,y:Float)=submit{if(width>0&&height>0)director.tap(x/width,y/height);schedule()}
    fun point(x:Float,y:Float)=submit{if(width>0&&height>0)director.point(x/width,y/height)}
    private fun schedule(){
        handler.removeCallbacks(frame)
        if(visible&&scene!=null&&!closed&&width>0&&height>0)handler.post(frame)
    }
    private fun draw(){
        if(!visible||closed)return
        val sc=scene?:return
        val now=SystemClock.elapsedRealtime()
        try{
            if(now>=lockCheckAt){
                lockScreen=lockScreenActive();lockCheckAt=now+100L
            }
            if(now-lightAt>15000){light=settings.light();lightAt=now}
            val dt=if(lastFrame==0L)0f else (now-lastFrame)/1000f
            lastFrame=now
            val move=director.advance(dt)
            val room=run{
                val factor=HabitatSpace.perspectiveScale(move.pose.depth)
                val x=HabitatSpace.centerX(settings.layout().centerX(move.pose.x),move.pose.edge,.35f)*2f/factor
                roomPlay.advance(dt,move,director.isAutomatic()&&geometry!=null,RoomPoint(x,6f/factor),(.20f*settings.layout().scaleFactor()).coerceIn(.12f,.44f))
            }
            sc.draw(width,height,room.pose,settings,light,room.time,room.action,room,tumble.at(now),lockScreen)
            check(eglSwapBuffers(display,eglSurface)){"EGL swap failed"}
            if(visible&&!closed)handler.postDelayed(frame,(33-(SystemClock.elapsedRealtime()-now)).coerceAtLeast(5))
        }catch(e:Exception){fail(e)}
    }
    private fun destroyEgl(){
        handler.removeCallbacks(frame)
        lastFrame=0L
        if(display!=EGL_NO_DISPLAY){
            if(eglContext!=EGL_NO_CONTEXT&&eglSurface!=EGL_NO_SURFACE)scene?.release()
            eglMakeCurrent(display,EGL_NO_SURFACE,EGL_NO_SURFACE,EGL_NO_CONTEXT)
            if(eglSurface!=EGL_NO_SURFACE)eglDestroySurface(display,eglSurface)
            if(eglContext!=EGL_NO_CONTEXT)eglDestroyContext(display,eglContext)
            eglTerminate(display)
        }
        scene=null;display=EGL_NO_DISPLAY;eglContext=EGL_NO_CONTEXT;eglSurface=EGL_NO_SURFACE
    }
    fun detach(){
        if(closed)return
        val latch=CountDownLatch(1)
        handler.post{try{destroyEgl()}finally{latch.countDown()}}
        try{latch.await(1500,TimeUnit.MILLISECONDS)}catch(_:InterruptedException){Thread.currentThread().interrupt()}
    }
    fun close(){
        if(closed)return
        closed=true
        handler.removeCallbacksAndMessages(null)
        handler.post{try{destroyEgl();geometry=null;props=null}finally{thread.quitSafely()}}
    }
}
