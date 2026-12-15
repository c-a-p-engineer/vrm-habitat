package io.github.capengineer.vrmhabitat

import android.service.wallpaper.WallpaperService
import android.view.SurfaceHolder
import android.view.MotionEvent
import java.util.concurrent.Executors

class HabitatWallpaper:WallpaperService(){
    override fun onCreateEngine():Engine=HabitatEngine()
    private inner class HabitatEngine:Engine(){
        private val worker=Executors.newSingleThreadExecutor()
        private val render=RenderLoop(applicationContext)
        @Volatile private var ended=false
        private var loaded=false
        override fun onCreate(holder:SurfaceHolder){super.onCreate(holder);setTouchEventsEnabled(true)}
        private fun load(){
            if(ended)return
            render.settings(SceneStore.read(applicationContext))
            worker.execute{
                val g=ModelStore.load(applicationContext)
                val items=RoomStore.read(applicationContext);val prop=if(items.any{it.kind==ToyKind.IMPORTED})RoomStore.loadProp(applicationContext)else null
                if(!ended){render.model(g);render.room(items,prop)}
            }
            loaded=true
        }
        override fun onVisibilityChanged(visible:Boolean){
            if(visible)load()
            render.visible(visible)
        }
        override fun onSurfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){
            super.onSurfaceChanged(holder,format,width,height)
            render.surface(holder.surface,width,height)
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
        override fun onDestroy(){ended=true;worker.shutdownNow();render.close();super.onDestroy()}
    }
}
