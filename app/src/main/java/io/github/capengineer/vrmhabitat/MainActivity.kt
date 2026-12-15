package io.github.capengineer.vrmhabitat

import android.app.Activity
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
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
    private lateinit var section:LinearLayout
    private lateinit var tabs:List<Button>
    private var activeTab=0
    private var action=Action.AUTO
    private var busy=false
    private var hasModel=false
    private val ink=0xffeef2ff.toInt()
    private val muted=0xffabb8d0.toInt()
    private val base=0xff101827.toInt()
    private val panel=0xff1b273b.toInt()
    private val secondary=0xff2b3b53.toInt()
    private val accent=0xffb4f0df.toInt()
    private val onAccent=0xff0b302c.toInt()
    private fun jp()=resources.configuration.locales[0].language=="ja"
    private fun words(ja:String,en:String)=if(jp())ja else en
    private fun dp(n:Int)=(n*resources.displayMetrics.density+.5f).toInt()
    private fun rounded(color:Int,r:Int=16,stroke:Int=0)=GradientDrawable().apply{setColor(color);cornerRadius=dp(r).toFloat();if(stroke!=0)setStroke(dp(1),stroke)}
    private fun column()=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL}
    private fun line()=LinearLayout(this).apply{orientation=LinearLayout.HORIZONTAL;gravity=Gravity.CENTER_VERTICAL}
    private fun txt(s:String,size:Float=14f,color:Int=ink,bold:Boolean=false)=TextView(this).apply{text=s;textSize=size;setTextColor(color);if(bold)setTypeface(typeface,Typeface.BOLD)}
    private fun label(parent:LinearLayout,s:String,size:Float=14f,color:Int=ink,bold:Boolean=false):TextView=txt(s,size,color,bold).also{parent.addView(it)}
    private fun gap(parent:LinearLayout,h:Int){parent.addView(View(this),LinearLayout.LayoutParams(1,dp(h)))}
    private fun control(s:String,selected:Boolean=false,click:()->Unit)=Button(this).apply{
        text=s;textSize=14f;isAllCaps=false;minHeight=dp(48);minimumHeight=dp(48);minWidth=0;minimumWidth=0
        setPadding(dp(10),dp(6),dp(10),dp(6));stateListAnimator=null
        backgroundTintList=null;styleButton(this,selected);setOnClickListener{click()}
    }
    private fun styleButton(b:Button,selected:Boolean){b.background=rounded(if(selected)accent else secondary,13);b.setTextColor(if(selected)onAccent else ink);b.isSelected=selected}
    private fun addButton(parent:LinearLayout,s:String,selected:Boolean=false,click:()->Unit):Button=control(s,selected,click).also{parent.addView(it,LinearLayout.LayoutParams(-1,dp(50)))}
    private fun chips(parent:LinearLayout,labels:List<String>,selected:Int,columns:Int,onSelect:(Int)->Unit){
        val buttons=ArrayList<Button>()
        for(start in labels.indices step columns){
            val row=line();parent.addView(row)
            for(i in start until minOf(start+columns,labels.size)){
                val b=control(labels[i],i==selected){buttons.forEachIndexed{k,v->styleButton(v,k==i)};onSelect(i)}
                val lp=LinearLayout.LayoutParams(0,dp(48),1f).apply{marginEnd=if(i%columns==columns-1)0 else dp(7);bottomMargin=dp(7)}
                row.addView(b,lp);buttons.add(b)
            }
            for(i in minOf(start+columns,labels.size) until start+columns)row.addView(View(this),LinearLayout.LayoutParams(0,1,1f))
        }
    }
    override fun onCreate(savedInstanceState:Bundle?){
        super.onCreate(savedInstanceState)
        window.statusBarColor=base;window.navigationBarColor=base
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility=0
        scene=SceneStore.read(this)
        render=RenderLoop(applicationContext){msg->runOnUiThread{if(!isDestroyed&&::status.isInitialized)status.text=words("描画エラー：","Rendering error: ")+msg.take(160)}}
        val shell=column().apply{setBackgroundColor(base)}
        shell.setOnApplyWindowInsetsListener{v,insets->
            @Suppress("DEPRECATION")
            v.setPadding(insets.systemWindowInsetLeft,insets.systemWindowInsetTop,insets.systemWindowInsetRight,insets.systemWindowInsetBottom)
            insets
        }
        val scroll=ScrollView(this).apply{isFillViewport=true;clipToPadding=false}
        val content=column().apply{setPadding(dp(18),dp(14),dp(18),dp(18))}
        scroll.addView(content);shell.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val header=line()
        val title=column();label(title,"VRM HABITAT",22f,ink,true);label(title,words("小さな住人、あなただけの世界","A little world of your own"),12f,muted)
        header.addView(title,LinearLayout.LayoutParams(0,-2,1f))
        header.addView(txt("0.3.0",12f,muted).apply{gravity=Gravity.CENTER;background=rounded(panel,10);setPadding(dp(10),dp(8),dp(10),dp(8))})
        content.addView(header);gap(content,16)
        val card=column().apply{background=rounded(panel,18);setPadding(dp(10),dp(10),dp(10),dp(10))}
        val top=line();top.addView(txt(words("ライブプレビュー","LIVE PREVIEW"),12f,accent,true),LinearLayout.LayoutParams(0,-2,1f))
        val react=control(words("タッチ反応","React")){render.tap()};top.addView(react,LinearLayout.LayoutParams(dp(110),dp(48)))
        card.addView(top);gap(card,8)
        val preview=object:SurfaceView(this){
            override fun onTouchEvent(e:MotionEvent):Boolean{if(e.action==MotionEvent.ACTION_UP){render.tap();performClick()};return true}
            override fun performClick():Boolean{super.performClick();return true}
        }.apply{contentDescription=words("キャラクタープレビュー。タップで反応します","Character preview. Tap to react.")}
        preview.holder.addCallback(object:SurfaceHolder.Callback{
            override fun surfaceCreated(h:SurfaceHolder){}
            override fun surfaceChanged(h:SurfaceHolder,f:Int,w:Int,he:Int){render.surface(h.surface,w,he)}
            override fun surfaceDestroyed(h:SurfaceHolder){render.detach()}
        })
        val previewHeight=(resources.displayMetrics.heightPixels/resources.displayMetrics.density*.37f).toInt().coerceIn(230,390)
        card.addView(preview,LinearLayout.LayoutParams(-1,dp(previewHeight)))
        gap(card,10)
        status=label(card,words("VRMを選んで、住人を迎えよう","Choose a VRM to welcome your character"),13f,muted).apply{accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE}
        progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progressTintList=ColorStateList.valueOf(accent);visibility=View.GONE;card.addView(this)}
        gap(card,8);choose=addButton(card,words("＋ VRMを選ぶ","＋ Choose VRM")){pick("*/*",PICK_MODEL)}
        content.addView(card);gap(content,18)
        val tabRow=line();val names=if(jp())listOf("アクション","背景","質感") else listOf("Actions","Scene","Style")
        tabs=names.mapIndexed{i,n->control(n,i==0){switchTab(i)}.also{tabRow.addView(it,LinearLayout.LayoutParams(0,dp(48),1f).apply{marginEnd=if(i==2)0 else dp(7)})}}
        content.addView(tabRow);gap(content,10)
        section=column().apply{background=rounded(panel,18);setPadding(dp(14),dp(14),dp(14),dp(14))}
        content.addView(section)
        image=Button(this)
        switchTab(0)
        val footer=column().apply{setPadding(dp(18),dp(10),dp(18),dp(12));setBackgroundColor(base)}
        apply=addButton(footer,words("壁紙に設定  →","Set live wallpaper  →"),true){
            try{startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(this,HabitatWallpaper::class.java)))}
            catch(_:Exception){status.setText(R.string.wallpaper_error)}
        }.apply{isEnabled=false;alpha=.45f}
        shell.addView(footer);setContentView(shell)
        worker.execute{val g=ModelStore.load(applicationContext);runOnUiThread{if(!isDestroyed&&g!=null&&!busy)show(g)}}
    }
    private fun switchTab(i:Int){
        activeTab=i;tabs.forEachIndexed{k,b->styleButton(b,k==i)};section.removeAllViews()
        when(i){
            0->{
                label(section,words("住人と遊ぶ","Play with your character"),17f,ink,true);gap(section,5)
                label(section,words("プレビューで動きを試す。壁紙は自動で行動します。","Try a move in preview. Wallpaper plays automatically."),13f,muted);gap(section,12)
                chips(section,if(jp())listOf("自動","待機","散歩","ジャンプ","回転","ダンス","睡眠","伸び","喜ぶ") else listOf("Auto","Idle","Walk","Jump","Spin","Dance","Sleep","Stretch","Cheer"),action.ordinal,3){action=Action.entries[it];render.action(action)}
            }
            1->{
                label(section,words("世界を着せ替える","Make it your world"),17f,ink,true);gap(section,10)
                chips(section,if(jp())listOf("草原","部屋","宇宙","夕焼け","自分の画像") else listOf("Meadow","Room","Space","Sunset","Custom"),scene.backdrop.ordinal,2){update(scene.copy(backdrop=Backdrop.entries[it]))}
                image=addButton(section,words("＋ 背景画像を選ぶ","＋ Choose background image")){pick("image/*",PICK_IMAGE)}.apply{isEnabled=!busy}
                gap(section,10)
                section.addView(Switch(this).apply{text=words("時間に合わせて明るさを変える","Follow local time");setTextColor(ink);textSize=14f;minHeight=dp(48);isChecked=scene.timeSync;setOnCheckedChangeListener{_,v->update(scene.copy(timeSync=v))}})
                label(section,words("画像は最大16 MiB。端末内に保存します。","Images up to 16 MiB. Stored locally."),12f,muted)
            }
            else->{
                label(section,words("キャラクターの質感","Character finish"),17f,ink,true);gap(section,10)
                chips(section,if(jp())listOf("アニメ調","マット","光沢","フラット") else listOf("Toon","Matte","Gloss","Flat"),scene.style.ordinal,2){update(scene.copy(style=MaterialStyle.entries[it]))}
                label(section,words("明るい補助光と滑らかな陰影。VRMのテクスチャは未対応です。","Soft fill light and smooth normals. VRM textures are not supported yet."),12f,muted)
                gap(section,12);label(section,words("読み込み上限：64 MiB／25万三角形／25万頂点","Import limits: 64 MiB / 250k triangles / 250k vertices"),12f,muted)
            }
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
    private fun show(g:Geometry){
        render.model(g);hasModel=true;apply.isEnabled=true;apply.alpha=1f
        choose.text=words("VRMを変更","Change VRM")
        status.text=words("準備完了 · ","Ready · ")+g.triangleCount.toString()+words(" 三角形"," triangles")+if(g.rig!=null)words(" · 骨格あり"," · Rigged")else ""
    }
    private fun setBusy(value:Boolean){busy=value;choose.isEnabled=!value;image.isEnabled=!value;apply.isEnabled=!value&&hasModel;apply.alpha=if(apply.isEnabled)1f else .45f;progress.visibility=if(value)View.VISIBLE else View.GONE}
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
                val result=runCatching{ModelStore.select(applicationContext,uri){n->runOnUiThread{if(!isDestroyed){progress.isIndeterminate=n>100;progress.progress=n.coerceAtMost(100);status.text=if(n>100)words("3D形状を解析中…","Parsing 3D geometry…") else words("読み込み中 ","Reading ")+n+"%"}}}}
                runOnUiThread{if(!isDestroyed&&!isFinishing){result.fold({show(it)},{status.text=words("読み込み失敗：","Import failed: ")+(it.message?.take(160)?:words("未対応または破損","Unsupported or malformed"))});setBusy(false)}}
            }else{
                val result=runCatching{SceneStore.importImage(applicationContext,uri)}
                runOnUiThread{if(!isDestroyed&&!isFinishing){result.fold({rev->update(scene.copy(backdrop=Backdrop.CUSTOM,revision=rev));status.text=words("背景を保存しました","Background saved");if(activeTab==1)switchTab(1)},{status.text=words("背景読み込み失敗：","Background import failed: ")+(it.message?.take(160)?:"")});setBusy(false)}}
            }
        }
    }
    override fun onResume(){super.onResume();if(::render.isInitialized)render.visible(true)}
    override fun onPause(){if(::render.isInitialized)render.visible(false);super.onPause()}
    override fun onDestroy(){worker.shutdownNow();if(::render.isInitialized)render.close();super.onDestroy()}
    companion object{private const val PICK_MODEL=42;private const val PICK_IMAGE=43}
}
