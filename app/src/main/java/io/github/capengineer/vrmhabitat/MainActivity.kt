package io.github.capengineer.vrmhabitat

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.graphics.Canvas
import android.view.View
import android.view.MotionEvent
import android.widget.*
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker=Executors.newSingleThreadExecutor()
    private lateinit var status:TextView
    private lateinit var choose:Button
    private lateinit var apply:Button
    private lateinit var preview:Preview
    private var active=false

    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        val pad=(16*resources.displayMetrics.density).toInt()
        val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(pad,pad,pad,pad)}
        val scroll=ScrollView(this).apply{addView(content)}
        scroll.setOnApplyWindowInsetsListener{v,insets->
            @Suppress("DEPRECATION")
            v.setPadding(insets.systemWindowInsetLeft,insets.systemWindowInsetTop,insets.systemWindowInsetRight,insets.systemWindowInsetBottom)
            insets
        }
        fun label(res:Int,size:Float)=TextView(this).apply{setText(res);textSize=size;setPadding(0,0,0,pad/2);content.addView(this)}
        label(R.string.app_name,28f);label(R.string.scaffold_note,14f)
        preview=Preview()
        content.addView(preview,LinearLayout.LayoutParams(-1,(300*resources.displayMetrics.density).toInt()))
        choose=Button(this).apply{
            setText(R.string.choose_model)
            setOnClickListener{
                try {
                    @Suppress("DEPRECATION")
                    startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{
                        addCategory(Intent.CATEGORY_OPENABLE);type="*/*";addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    },PICK)
                }catch(_:android.content.ActivityNotFoundException){status.setText(R.string.read_error)}
            }
            content.addView(this)
        }
        apply=Button(this).apply{
            setText(R.string.apply_wallpaper);isEnabled=false
            setOnClickListener{
                try{startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
                    WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(this@MainActivity,HabitatWallpaper::class.java)))}
                catch(_:Exception){status.setText(R.string.wallpaper_error)}
            }
            content.addView(this)
        }
        status=label(R.string.no_model,15f).apply{accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE}
        setContentView(scroll)
        worker.execute{
            val g=ModelStore.load(applicationContext)
            runOnUiThread{if(!isDestroyed&&g!=null)show(g)}
        }
    }

    private fun show(g:Geometry){
        preview.scene.setModel(g);preview.invalidate()
        apply.isEnabled=true;status.text=getString(R.string.header_ok,g.triangleCount)
    }

    @Deprecated("Platform callback.")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode,resultCode,data)
        if(requestCode!=PICK||resultCode!=RESULT_OK)return
        val uri=data?.data?:return
        choose.isEnabled=false;status.setText(R.string.checking)
        worker.execute{
            val result=runCatching{ModelStore.select(applicationContext,uri)}
            runOnUiThread{
                if(!isDestroyed&&!isFinishing){
                    result.fold({show(it)},{status.setText(R.string.header_bad)})
                    choose.isEnabled=true
                }
            }
        }
    }
    override fun onResume(){super.onResume();active=true;if(::preview.isInitialized)preview.invalidate()}
    override fun onPause(){active=false;super.onPause()}
    override fun onDestroy(){worker.shutdownNow();super.onDestroy()}
    private inner class Preview:View(this@MainActivity){
        val scene=HabitatScene()
        private val start=SystemClock.elapsedRealtime()
        private var touch=-10000L
        override fun onDraw(canvas:Canvas){
            val now=SystemClock.elapsedRealtime()
            scene.draw(canvas,(now-start)/1000f,(now-touch)/1000f)
            if(active)postInvalidateDelayed(80)
        }
        override fun onTouchEvent(event:MotionEvent):Boolean{
            if(event.action==MotionEvent.ACTION_UP){touch=SystemClock.elapsedRealtime();performClick();invalidate()}
            return true
        }
        override fun performClick():Boolean{super.performClick();return true}
    }
    companion object{private const val PICK=42}
}
