package io.github.capengineer.vrmhabitat

import android.app.KeyguardManager
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import android.view.MotionEvent
import java.util.concurrent.Executors

class HabitatWallpaper:WallpaperService(){
    override fun onCreateEngine():Engine=HabitatEngine()
    private inner class HabitatEngine:Engine(){
        private val worker=Executors.newSingleThreadExecutor()
        private val keyguard by lazy { getSystemService(KeyguardManager::class.java) }
        // Query the display state, not biometric UI. Preview is explicitly exempt.
        private val render=RenderLoop(applicationContext,lockScreenActive={
            !isPreview && runCatching { keyguard?.isKeyguardLocked ?: true }.getOrDefault(true)
        })
        @Volatile private var ended=false
        private var loaded=false
        private var wallVisible=false
        private val displays by lazy { getSystemService(DisplayManager::class.java) }
        private val rotationListener=object: DisplayManager.DisplayListener{
            override fun onDisplayAdded(id:Int){}
            override fun onDisplayRemoved(id:Int){}
            override fun onDisplayChanged(id:Int){if(id==Display.DEFAULT_DISPLAY)readRotation()}
        }
        @Suppress("DEPRECATION")
        private fun readRotation(){
            val rotation=displays?.getDisplay(Display.DEFAULT_DISPLAY)?.rotation?:return
            render.rotation(rotation,wallVisible)
        }
        override fun onCreate(holder:SurfaceHolder){
            super.onCreate(holder);setTouchEventsEnabled(true)
            displays?.registerDisplayListener(rotationListener,Handler(Looper.getMainLooper()))
            readRotation()
        }
        private fun load(){
            if(ended)return
            render.settings(SceneStore.read(applicationContext))
            render.roomTheme(RoomStore.theme(applicationContext))
            worker.execute{
                val g=ModelStore.load(applicationContext)
                val items=RoomStore.read(applicationContext);val prop=if(items.any{it.kind==ToyKind.IMPORTED})RoomStore.loadProp(applicationContext)else null
                if(!ended){render.model(g);render.room(items,prop)}
            }
            loaded=true
        }
        override fun onVisibilityChanged(visible:Boolean){
            wallVisible=visible
            if(visible)load() else readRotation()
            render.visible(visible)
        }
        override fun onSurfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){
            super.onSurfaceChanged(holder,format,width,height)
            render.surface(holder.surface,width,height)
            readRotation()
            if(!loaded)load()
        }
        override fun onSurfaceDestroyed(holder:SurfaceHolder){render.detach();super.onSurfaceDestroyed(holder)}
        override fun onTouchEvent(event:MotionEvent){
            when(event.actionMasked){
                MotionEvent.ACTION_DOWN,MotionEvent.ACTION_MOVE->render.point(event.x,event.y)
                MotionEvent.ACTION_UP->render.tap(event.x,event.y)
            }
            super.onTouchEvent(event)
        }
        override fun onDestroy(){ended=true;displays?.unregisterDisplayListener(rotationListener);worker.shutdownNow();render.close();super.onDestroy()}
    }
}
