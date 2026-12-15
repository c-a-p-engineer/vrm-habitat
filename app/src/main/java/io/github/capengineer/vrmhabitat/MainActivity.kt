package io.github.capengineer.vrmhabitat

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.*
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker=Executors.newSingleThreadExecutor()
    private lateinit var status:TextView
    private lateinit var choose:Button
    private lateinit var image:Button
    private lateinit var apply:Button
    private lateinit var progress:ProgressBar
    private lateinit var render:RenderLoop
    private lateinit var scene:SceneSettings
    private lateinit var background:Spinner
    private var busy=false
    private fun jp()=resources.configuration.locales[0].language=="ja"
    private fun words(ja:String,en:String)=if(jp())ja else en
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        scene=SceneStore.read(this)
        render=RenderLoop(applicationContext){msg->runOnUiThread{if(!isDestroyed&&::status.isInitialized)status.text=words("GPU描画エラー: ","GPU rendering error: ")+msg.take(180)}}
        val pad=(16*resources.displayMetrics.density).toInt()
        val content=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(pad,pad,pad,pad)}
        val scroll=ScrollView(this).apply{addView(content)}
        scroll.setOnApplyWindowInsetsListener{v,insets->
            @Suppress("DEPRECATION")
            v.setPadding(insets.systemWindowInsetLeft,insets.systemWindowInsetTop,insets.systemWindowInsetRight,insets.systemWindowInsetBottom)
            insets
        }
        fun label(text:String,size:Float)=TextView(this).apply{this.text=text;textSize=size;setPadding(0,pad/3,0,pad/3);content.addView(this)}
        fun button(text:String,action:()->Unit)=Button(this).apply{this.text=text;setOnClickListener{action()};content.addView(this)}
        fun spinner(labels:List<String>,selected:Int,change:(Int)->Unit):Spinner=Spinner(this).apply{
            adapter=ArrayAdapter(this@MainActivity,android.R.layout.simple_spinner_dropdown_item,labels)
            setSelection(selected)
            onItemSelectedListener=object:android.widget.AdapterView.OnItemSelectedListener{
                override fun onItemSelected(parent:AdapterView<*>?,v:View?,position:Int,id:Long){change(position)}
                override fun onNothingSelected(parent:AdapterView<*>?){}
            }
            content.addView(this)
        }
        label(getString(R.string.app_name)+" 0.2.0",26f)
        label(words("対応上限：64 MiB / 三角形25万 / 頂点25万。GPU描画・試験版（骨格・テクスチャ未対応）","Limits: 64 MiB / 250k triangles / 250k vertices. GPU preview; no skeletal or texture animation yet."),13f)
        val preview=object:SurfaceView(this){
            override fun onTouchEvent(e:MotionEvent):Boolean{
                if(e.action==MotionEvent.ACTION_UP){render.tap();performClick()}
                return true
            }
            override fun performClick():Boolean{super.performClick();return true}
        }
        preview.holder.addCallback(object:SurfaceHolder.Callback{
            override fun surfaceCreated(h:SurfaceHolder){}
            override fun surfaceChanged(h:SurfaceHolder,f:Int,w:Int,he:Int){render.surface(h.surface,w,he)}
            override fun surfaceDestroyed(h:SurfaceHolder){render.detach()}
        })
        content.addView(preview,LinearLayout.LayoutParams(-1,(320*resources.displayMetrics.density).toInt()))
        label(words("プレビューの行動","Preview action"),16f)
        spinner(if(jp())listOf("自動","待機","散歩","ジャンプ","回転","ダンス","睡眠","伸び","喜ぶ") else Action.entries.map{it.name.lowercase().replaceFirstChar(Char::uppercase)},0){render.action(Action.entries[it])}
        button(words("リアクション","React / jump")){render.tap()}
        choose=button(getString(R.string.choose_model)){pick("*/*",PICK_MODEL)}
        progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;visibility=View.GONE;content.addView(this)}
        status=label(getString(R.string.no_model),14f).apply{accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE}
        label(words("背景","Background"),16f)
        background=spinner(if(jp())listOf("草原","部屋","宇宙","夕焼け","自分の画像") else listOf("Meadow","Room","Space","Sunset","Custom image"),scene.backdrop.ordinal){update(scene.copy(backdrop=Backdrop.entries[it]))}
        image=button(words("背景画像を選ぶ（16 MiBまで）","Choose background image (up to 16 MiB)")){pick("image/*",PICK_IMAGE)}
        content.addView(CheckBox(this).apply{
            text=words("端末時刻に合わせて明るさを変える","Change lighting with local time");isChecked=scene.timeSync
            setOnCheckedChangeListener{_,checked->update(scene.copy(timeSync=checked))}
        })
        label(words("質感（簡易シェーダー）","Material style (simple shader)"),16f)
        spinner(if(jp())listOf("アニメ調","マット","光沢","フラット") else listOf("Toon","Matte","Gloss","Flat"),scene.style.ordinal){update(scene.copy(style=MaterialStyle.entries[it]))}
        apply=button(getString(R.string.apply_wallpaper)){
            try{startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(
                WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(this,HabitatWallpaper::class.java)))}
            catch(_:Exception){status.setText(R.string.wallpaper_error)}
        }.apply{isEnabled=false}
        setContentView(scroll)
        worker.execute{
            val g=ModelStore.load(applicationContext)
            runOnUiThread{if(!isDestroyed&&g!=null&&!busy)show(g)}
        }
    }
    private fun update(s:SceneSettings){scene=s;SceneStore.write(this,s);render.settings(s)}
    private fun pick(type:String,code:Int){
        if(busy)return
        try{
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);this.type=type;addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)},code)
        }catch(_:android.content.ActivityNotFoundException){status.setText(R.string.read_error)}
    }
    private fun show(g:Geometry){render.model(g);apply.isEnabled=true;status.text=words("読み込み完了：三角形 ","Loaded: triangles ")+g.triangleCount}
    private fun setBusy(value:Boolean){busy=value;choose.isEnabled=!value;image.isEnabled=!value;progress.visibility=if(value)View.VISIBLE else View.GONE}
    @Deprecated("Platform callback.")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=RESULT_OK||requestCode !in listOf(PICK_MODEL,PICK_IMAGE))return
        val uri=data?.data?:return
        setBusy(true);progress.progress=0;progress.isIndeterminate=requestCode==PICK_IMAGE
        status.text=words("読み込み中…","Reading…")
        worker.execute{
            if(requestCode==PICK_MODEL){
                val result=runCatching{ModelStore.select(applicationContext,uri){n->
                    runOnUiThread{if(!isDestroyed){progress.isIndeterminate=n>100;progress.progress=n.coerceAtMost(100);status.text=if(n>100)words("3D形状を解析中…","Parsing 3D geometry…") else words("読み込み中 ","Reading ")+n+"%"}}
                }}
                runOnUiThread{if(!isDestroyed&&!isFinishing){
                    result.fold({show(it)},{status.text=words("読み込み失敗：","Import failed: ")+(it.message?.take(160)?:words("未対応または破損","Unsupported or malformed"))});setBusy(false)
                }}
            }else{
                val result=runCatching{SceneStore.importImage(applicationContext,uri)}
                runOnUiThread{if(!isDestroyed&&!isFinishing){
                    result.fold({rev->update(scene.copy(backdrop=Backdrop.CUSTOM,revision=rev));background.setSelection(Backdrop.CUSTOM.ordinal);status.text=words("背景を保存しました","Background saved")},{status.text=words("背景読み込み失敗：","Background import failed: ")+(it.message?.take(160)?:"")});setBusy(false)
                }}
            }
        }
    }
    override fun onResume(){super.onResume();if(::render.isInitialized)render.visible(true)}
    override fun onPause(){if(::render.isInitialized)render.visible(false);super.onPause()}
    override fun onDestroy(){worker.shutdownNow();if(::render.isInitialized)render.close();super.onDestroy()}
    companion object{private const val PICK_MODEL=42;private const val PICK_IMAGE=43}
}
