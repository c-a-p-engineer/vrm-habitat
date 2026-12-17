package io.github.capengineer.vrmhabitat

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Point
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.WindowManager
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import android.view.MotionEvent
import android.view.ViewConfiguration
import java.util.concurrent.Executors

class HabitatWallpaper:WallpaperService(){
    override fun onCreateEngine():Engine=HabitatEngine()
    private inner class HabitatEngine:Engine(){
        private val worker=Executors.newSingleThreadExecutor()
        private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
        private fun locked()=runCatching { keyguard?.isKeyguardLocked ?: true }.getOrDefault(true)
        // Query the display state, not biometric UI. Preview is explicitly exempt.
        private val render=RenderLoop(applicationContext,lockScreenActive={
            !isPreview && locked()
        },homeSurface={!isPreview})
        @Volatile private var ended=false
        private var loaded=false
        private var wallVisible=false
        private var hasSurface=false
        private var surfaceWidth=0
        private var surfaceHeight=0
        private val homeGesture by lazy { HomeTapGesture(ViewConfiguration.get(applicationContext).scaledTouchSlop.toFloat()) }
        private var screenReceiverRegistered=false
        private var interactive=true
        private fun acceptsMotion()=!ended&&interactive&&wallVisible&&hasSurface&&!isPreview&&!locked()
        private val motion by lazy {
            VisibleMotionSensor(applicationContext,render::physicalTurn,{ strong->render.shakeSurprise(strong) },::acceptsMotion)
        }
        private fun updateMotion(){motion.update(acceptsMotion(),DeviceMotionSettings.load(applicationContext))}
        private val screenReceiver=object:BroadcastReceiver(){
            override fun onReceive(context:Context,intent:Intent){
                interactive=intent.action!=Intent.ACTION_SCREEN_OFF
                updateMotion()
            }
        }
        private val displays by lazy { getSystemService(DisplayManager::class.java) }
        private val rotationListener=object: DisplayManager.DisplayListener{
            override fun onDisplayAdded(id:Int){}
            override fun onDisplayRemoved(id:Int){}
            override fun onDisplayChanged(id:Int){
                if(id!=wallpaperDisplay()?.displayId)return
                readRotation()
                val holder=surfaceHolder
                if(hasSurface&&holder.surface.isValid)render.surface(holder.surface,surfaceWidth,surfaceHeight,viewport())
            }
        }

        @Suppress("DEPRECATION")
        private fun wallpaperDisplay():Display?{
            val attached=if(Build.VERSION.SDK_INT>=29) runCatching {
                getDisplayContext()?.getSystemService(WindowManager::class.java)?.defaultDisplay
            }.getOrNull() else null
            return attached ?: displays?.getDisplay(Display.DEFAULT_DISPLAY)
        }
        @Suppress("DEPRECATION")
        private fun viewport():WallpaperViewport? {
            if(isPreview)return null
            val size=Point()
            runCatching { wallpaperDisplay()?.getRealSize(size) }
            return WallpaperViewport.centered(surfaceWidth,surfaceHeight,size.x,size.y)
        }
        private fun readRotation(){
            val rotation=wallpaperDisplay()?.rotation ?: return
            render.rotation(rotation,wallVisible&&hasSurface)
        }
        override fun onCreate(holder:SurfaceHolder){
            super.onCreate(holder);setTouchEventsEnabled(!isPreview)
            displays?.registerDisplayListener(rotationListener,Handler(Looper.getMainLooper()))
            readRotation()
            if(!isPreview){
                val filter=IntentFilter().apply {
                    addAction(Intent.ACTION_SCREEN_OFF)
                    addAction(Intent.ACTION_SCREEN_ON)
                    addAction(Intent.ACTION_USER_PRESENT)
                }
                screenReceiverRegistered=runCatching {
                    if(Build.VERSION.SDK_INT>=33)registerReceiver(screenReceiver,filter,Context.RECEIVER_NOT_EXPORTED)
                    else registerReceiver(screenReceiver,filter)
                    true
                }.getOrDefault(false)
            }
        }
        private fun load(){
            if(ended)return
            render.settings(SceneStore.read(applicationContext))
            render.roomTheme(RoomStore.theme(applicationContext))
            worker.execute{
                val g=ModelStore.load(applicationContext)
                if(!ended)render.model(g)
            }
            loaded=true
        }
        override fun onVisibilityChanged(visible:Boolean){
            homeGesture.cancel()
            wallVisible=visible
            if(visible)load() else readRotation()
            render.visible(visible)
            readRotation();updateMotion()
        }
        override fun onSurfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){
            super.onSurfaceChanged(holder,format,width,height)
            homeGesture.cancel()
            surfaceWidth=width;surfaceHeight=height
            hasSurface=holder.surface.isValid&&width>0&&height>0
            if(!hasSurface){updateMotion();return}
            readRotation()
            render.surface(holder.surface,width,height,viewport())
            updateMotion()
            if(!loaded)load()
        }
        override fun onSurfaceDestroyed(holder:SurfaceHolder){homeGesture.cancel();hasSurface=false;updateMotion();render.detach();super.onSurfaceDestroyed(holder)}
        override fun onTouchEvent(event:MotionEvent){
            if(isPreview||!wallVisible||!hasSurface||runCatching{keyguard?.isKeyguardLocked?:true}.getOrDefault(true)){
                homeGesture.cancel();return
            }
            when(event.actionMasked){
                MotionEvent.ACTION_DOWN -> homeGesture.down(event.x,event.y,event.eventTime)
                MotionEvent.ACTION_MOVE -> {
                    for(i in 0 until event.historySize)homeGesture.move(event.getHistoricalX(i),event.getHistoricalY(i),event.pointerCount)
                    homeGesture.move(event.x,event.y,event.pointerCount)
                }
                MotionEvent.ACTION_UP -> {
                    val v=viewport()
                    homeGesture.up(event.x,event.y,event.eventTime,v?.width?:surfaceWidth,v?.height?:surfaceHeight,event.pointerCount)?.let{
                        render.homeTap(it.first,it.second)
                    }
                }
                else -> homeGesture.cancel()
            }
            super.onTouchEvent(event)
        }
        override fun onDestroy(){ended=true;wallVisible=false;updateMotion();if(screenReceiverRegistered)unregisterReceiver(screenReceiver);displays?.unregisterDisplayListener(rotationListener);worker.shutdownNow();render.close();super.onDestroy()}
    }
}
