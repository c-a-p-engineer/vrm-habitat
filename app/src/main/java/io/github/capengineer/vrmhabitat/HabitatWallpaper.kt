package io.github.capengineer.vrmhabitat

import android.service.wallpaper.WallpaperService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.SurfaceHolder
import android.view.MotionEvent
import java.util.concurrent.Executors

class HabitatWallpaper:WallpaperService(){
    override fun onCreateEngine():Engine=HabitatEngine()
    private inner class HabitatEngine:Engine(){
        private val handler=Handler(Looper.getMainLooper())
        private val worker=Executors.newSingleThreadExecutor()
        private val scene=HabitatScene()
        private var visible=false
        private var ready=false
        private var ended=false
        private var generation=0
        private var loaded=false
        private val start=SystemClock.elapsedRealtime()
        private var touch=-10000L
        private val frame=Runnable{drawFrame()}
        override fun onCreate(holder:SurfaceHolder){
            super.onCreate(holder);setTouchEventsEnabled(true)
        }
        private fun load(){
            val ticket=++generation
            worker.execute{
                val g=ModelStore.load(applicationContext)
                handler.post{if(!ended&&ticket==generation){scene.setModel(g);loaded=true;if(visible&&ready)schedule()}}
            }
        }
        override fun onVisibilityChanged(value:Boolean){
            visible=value
            if(value){load();schedule()}else handler.removeCallbacks(frame)
        }
        override fun onSurfaceChanged(holder:SurfaceHolder,format:Int,width:Int,height:Int){
            super.onSurfaceChanged(holder,format,width,height);ready=true
            if(!loaded)load()
            if(visible)schedule()
        }
        override fun onSurfaceDestroyed(holder:SurfaceHolder){
            ready=false;handler.removeCallbacks(frame);super.onSurfaceDestroyed(holder)
        }
        override fun onTouchEvent(event:MotionEvent){
            if(event.action==MotionEvent.ACTION_UP){touch=SystemClock.elapsedRealtime();schedule()}
            super.onTouchEvent(event)
        }
        private fun schedule(){
            handler.removeCallbacks(frame)
            if(visible&&ready&&!ended)handler.post(frame)
        }
        private fun drawFrame(){
            if(!visible||!ready||ended)return
            val holder=surfaceHolder
            if(!holder.surface.isValid)return
            val begin=SystemClock.elapsedRealtime()
            try {
                val canvas=holder.lockCanvas()
                if(canvas!=null)try{
                    scene.draw(canvas,(begin-start)/1000f,(begin-touch)/1000f)
                }finally{holder.unlockCanvasAndPost(canvas)}
            }catch(_:IllegalArgumentException){}catch(_:IllegalStateException){}
            if(visible&&ready&&!ended)handler.postDelayed(frame,(80-(SystemClock.elapsedRealtime()-begin)).coerceAtLeast(15))
        }
        override fun onDestroy(){
            ended=true;generation++;handler.removeCallbacksAndMessages(null);worker.shutdownNow();super.onDestroy()
        }
    }
}
