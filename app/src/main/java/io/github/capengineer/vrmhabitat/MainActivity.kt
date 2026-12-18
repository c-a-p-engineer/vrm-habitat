package io.github.capengineer.vrmhabitat

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import java.util.Locale
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.widget.*
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker=Executors.newSingleThreadExecutor()
    private lateinit var status:TextView
    private lateinit var choose:Button
    private lateinit var apply:Button
    private lateinit var progress:ProgressBar
    private lateinit var render:RenderLoop
    private lateinit var scene:SceneSettings
    private lateinit var section:LinearLayout
    private lateinit var tabs:List<Button>
    private var activeTab=0
    private var previewOrientation=PreviewOrientation.AUTO
    private var resizePreview:(()->Unit)?=null
    private var previewView:SurfaceView?=null
    private var previewReady=false
    private var active=false
    private var rotationAtCreation:Int?=null
    private var lastInThisOrientation:Int?=null
    private val displays by lazy { getSystemService(DisplayManager::class.java) }
    private val motion by lazy { VisibleMotionSensor(applicationContext,render::physicalTurn,{ _:Boolean->render.shakeSurprise() }) }
    private val rotationListener=object:DisplayManager.DisplayListener{
        override fun onDisplayAdded(id:Int){}
        override fun onDisplayRemoved(id:Int){}
        override fun onDisplayChanged(id:Int){if(id==previewView?.display?.displayId)readRotation()}
    }
    private fun readRotation(){
        previewView?.display?.rotation?.let{rotation->
            val initial=rotationAtCreation ?: rotation.also{rotationAtCreation=it}
            // When the orientation is changing, save the old Activity's parity.
            // A display callback can otherwise report the new angle before onSaveInstanceState.
            if(initial%2==rotation%2)lastInThisOrientation=rotation
            render.rotation(rotation,active)
        }
    }
    private fun updateMotion(){motion.update(false,DeviceMotionSettings.load(this))}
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
        val savedPreview=savedInstanceState?.getString("preview_orientation")
        previewOrientation=PreviewOrientation.entries.firstOrNull{it.name==savedPreview} ?: PreviewOrientation.AUTO
        window.statusBarColor=base;window.navigationBarColor=base
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility=0
        scene=SceneStore.read(this)
        render=RenderLoop(applicationContext){msg->runOnUiThread{if(!isDestroyed&&::status.isInitialized)status.text=words("描画エラー：","Rendering error: ")+msg.take(160)}}
        savedInstanceState?.getInt("preview_rotation",-1)?.let{if(it>=0)render.rotation(it,false)}
        val shell=column().apply{setBackgroundColor(base)}
        shell.setOnApplyWindowInsetsListener{v,insets->
            @Suppress("DEPRECATION")
            v.setPadding(insets.systemWindowInsetLeft,insets.systemWindowInsetTop,insets.systemWindowInsetRight,insets.systemWindowInsetBottom)
            insets
        }
        val content=column().apply{setPadding(dp(18),dp(10),dp(18),dp(10))}
        val scroll=ScrollView(this).apply{isFillViewport=true;clipToPadding=false}
        scroll.addView(content);shell.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        val header=line()
        val title=column();label(title,"VRM HABITAT",22f,ink,true);label(title,words("小さな住人、あなただけの世界","A little world of your own"),12f,muted)
        header.addView(title,LinearLayout.LayoutParams(0,-2,1f))
        header.addView(txt("PREVIEW 25",12f,muted).apply{gravity=Gravity.CENTER;background=rounded(panel,10);setPadding(dp(10),dp(8),dp(10),dp(8))})
        content.addView(header);gap(content,16)
        val card=column().apply{background=rounded(panel,18);setPadding(dp(10),dp(10),dp(10),dp(10))}
        val top=line();top.addView(txt(words("ライブプレビュー","LIVE PREVIEW"),12f,accent,true),LinearLayout.LayoutParams(0,-2,1f))
        top.addView(txt(words("表示のみ","VIEW ONLY"),11f,muted,true))
        card.addView(top);gap(card,8)
        val preview=SurfaceView(this).apply{contentDescription=words("壁紙の見た目を確認するプレビュー","Preview of wallpaper appearance")}
        previewView=preview
        preview.holder.addCallback(object:SurfaceHolder.Callback{
            override fun surfaceCreated(h:SurfaceHolder){}
            override fun surfaceChanged(h:SurfaceHolder,f:Int,w:Int,he:Int){
                previewReady=h.surface.isValid&&w>1&&he>1
                if(previewReady){readRotation();render.surface(h.surface,w,he)}
                updateMotion()
            }
            override fun surfaceDestroyed(h:SurfaceHolder){previewReady=false;updateMotion();render.detach()}
        })
        val previewHeight=(resources.configuration.screenHeightDp*.32f).toInt().coerceIn(145,240)
        val heightPx=dp(previewHeight)
        val previewSlot=FrameLayout(this).apply{setBackgroundColor(base)}
        previewSlot.addView(preview,FrameLayout.LayoutParams(1,-1,Gravity.CENTER))
        // Use measured content width, not the physical display width. This also works
        // for split screen and a manual landscape preview in a portrait Activity.
        resizePreview={
            if(previewSlot.width>0){
                val metrics=resources.displayMetrics
                val landscape=resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
                val size=PreviewFraming.size(previewOrientation,metrics.widthPixels,metrics.heightPixels,
                    previewSlot.width,heightPx,landscape)
                val layout=preview.layoutParams as FrameLayout.LayoutParams
                if(layout.width!=size.width||layout.height!=size.height){
                    layout.width=size.width;layout.height=size.height;preview.layoutParams=layout
                }
            }
        }
        previewSlot.addOnLayoutChangeListener{_,left,_,right,_,oldLeft,_,oldRight,_->
            if(right-left!=oldRight-oldLeft)resizePreview?.invoke()
        }
        card.addView(previewSlot,LinearLayout.LayoutParams(-1,dp(previewHeight)))
        gap(card,10)
        status=label(card,words("お部屋の住人を読み込み中…","Loading your room companion…"),13f,muted).apply{accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE}
        progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progressTintList=ColorStateList.valueOf(accent);visibility=View.GONE;card.addView(this)}
        gap(card,8);choose=addButton(card,words("住人を選ぶ","Choose a companion")){showModelPicker()}
        previewResidentStatus=label(card,"",13f,muted).apply{setPadding(dp(2),dp(10),dp(2),dp(3))}
        refreshPreviewResidentStatus()
        content.addView(card);gap(content,18)
        val tabRow=column()
        val names=listOf(words("◉ 行動・睡眠","◉ Activity & sleep"),words("◈ カメラ","◈ Camera"),
            words("▣ 見た目","▣ Appearance"),words("✦ 描画","✦ Rendering"),
            words("⌂ 島の記録","⌂ Island journal"))
        val buttons=mutableListOf<Button>()
        val tabColumns=if(resources.configuration.fontScale>1.18f || resources.configuration.screenWidthDp<350)2 else 3
        for(startIndex in names.indices step tabColumns){
            val row=line();tabRow.addView(row)
            for(i in startIndex until minOf(startIndex+tabColumns,names.size)){
                val b=control(names[i],i==0){switchTab(i)}
                b.contentDescription=names[i].substringAfter(" ")
                b.textSize=13f
                row.addView(b,LinearLayout.LayoutParams(0,-2,1f).apply{marginEnd=dp(4);bottomMargin=dp(5)})
                buttons.add(b)
            }
        }
        tabs=buttons
        content.addView(tabRow);gap(content,10)
        section=column().apply{background=rounded(panel,18);setPadding(dp(14),dp(14),dp(14),dp(14))}
        content.addView(section)
        switchTab(savedInstanceState?.getInt("settings_tab",0)?.coerceIn(0,tabs.lastIndex)?:0)
        val footer=column().apply{setPadding(dp(18),dp(10),dp(18),dp(12));setBackgroundColor(base)}
        apply=addButton(footer,words("壁紙に設定  →","Set live wallpaper  →"),true){
            try{startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(this,HabitatWallpaper::class.java)))}
            catch(_:Exception){status.setText(R.string.wallpaper_error)}
        }.apply{isEnabled=false;alpha=.45f}
        shell.addView(footer);setContentView(shell)
        worker.execute{
            val g=ModelStore.load(applicationContext)
            runOnUiThread{if(!isDestroyed && g!=null && !busy)show(g)}
        }
    }
    private val settingsColors=intArrayOf(0xffffbb79.toInt(),0xff9dccff.toInt(),0xffcee0ef.toInt(),
        0xffefdca4.toInt(),0xffa9e5bf.toInt(),0xffd5b7ff.toInt())
    private fun tabStyle(b:Button,i:Int,selected:Boolean){
        val hue=settingsColors[i]
        b.background=rounded(if(selected)hue else secondary,13,if(selected)0 else hue)
        b.setTextColor(if(selected)base else hue)
        b.isSelected=selected
    }
    private fun option(parent:LinearLayout,title:String,enabled:Boolean,set:(Boolean)->Unit){
        parent.addView(Switch(this).apply{text=title;setTextColor(ink);textSize=15f;minHeight=dp(52);isChecked=enabled
            setOnCheckedChangeListener{_,v->set(v)}
        },LinearLayout.LayoutParams(-1,-2))
    }
    private fun switchTab(i:Int){
        activeTab=i;tabs.forEachIndexed{k,b->tabStyle(b,k,k==i)};section.removeAllViews()
        label(section,words("ホーム壁紙の設定","HOME WALLPAPER SETTINGS"),11f,settingsColors[i],true);gap(section,5)
        when(i){
            0->{
                label(section,words("行動・睡眠","Activity & sleep"),19f,ink,true);gap(section,5)
                label(section,words("住人に触れる操作はホーム壁紙で。上のプレビューは確認専用です。",
                    "Interact with your resident on the home wallpaper. The preview above is for viewing only."),13f,muted)
                gap(section,8)
                option(section,words("住人をタップすると反応","React to home-screen taps"),scene.homeTouch){v->update(scene.copy(homeTouch=v))}
                option(section,words("💤・寝返り・小さな寝ぼけ動作","Sleep marks and gentle sleepy motion"),scene.sleepDetails){v->update(scene.copy(sleepDetails=v))}
                gap(section,8)
                label(section,words("住人の性格","Resident personality"),14f,ink,true)
                chips(section,if(jp())listOf("ふつう","外遊び好き","のんびり屋","好奇心旺盛")else listOf("Balanced","Outdoorsy","Relaxed","Curious"),scene.personality.ordinal,2){update(scene.copy(personality=ResidentPersonality.entries[it]));switchTab(0)}
                gap(section,8);motionControls()
            }
            1->{
                label(section,words("カメラの構図","Camera framing"),17f,ink,true);gap(section,5)
                label(section,words("住人の移動と作業に合わせて回り込みます。下の調整で構図の中心を変えられます。","The camera moves with the resident. Adjust its starting framing below."),12f,muted)
                label(section,words("プレビューの向き","Preview orientation"),14f,ink,true)
                chips(section,if(jp())listOf("端末に合わせる","縦枠","横枠") else listOf("Follow device","Portrait","Landscape"),previewOrientation.ordinal,3){index->
                    previewOrientation=PreviewOrientation.entries[index]
                    resizePreview?.invoke()
                }
                label(section,words("縦枠・横枠はこのプレビューだけ。ホームとロック画面の向きはAndroidとホームアプリの設定に従います。",
                    "Portrait and Landscape change this preview only. The home and lock screens follow Android and launcher settings."),12f,muted)
                gap(section,10)
                label(section,words("指紋マークを避けるには「指紋を避ける」か、上下・左右を調整。壁紙にも反映します。","Use Fingerprint clearance or adjust the frame to leave space for the lock-screen fingerprint icon. Wallpaper uses the same settings."),13f,muted);gap(section,10)
                chips(section,if(jp())listOf("正面","上に寄せる","斜め左","斜め右","指紋を避ける")else listOf("Front","Lifted","Left","Right","Fingerprint clearance"),(CameraFraming.presets+CameraFraming.lockScreenSafe).indexOf(scene.camera),2){
                    render.manualCamera()
                    update(scene.copy(camera=(CameraFraming.presets+CameraFraming.lockScreenSafe)[it]));switchTab(1)
                }

                label(section,words("作業中は手元へ、眠ると顔が見える側へ。ロック画面では動かしません。",
                    "Frames work and sleep differently. Does not move on the lock screen."),12f,muted);gap(section,10)
                val pct={v:Int->"%+d%%".format(Locale.ROOT,v)}
                val deg={v:Int->"%+d°".format(Locale.ROOT,v)}
                slider(words("構図・左右","Frame horizontally"),-25,25,(scene.camera.panX*100).toInt(),pct){v->update(scene.copy(camera=scene.camera.copy(panX=v/100f)))}
                slider(words("構図・上下","Frame vertically"),-15,30,(scene.camera.panY*100).toInt(),pct){v->update(scene.copy(camera=scene.camera.copy(panY=v/100f)))}
                slider(words("カメラの向き","Camera yaw"),-18,18,scene.camera.yaw.toInt(),deg){v->update(scene.copy(camera=scene.camera.copy(yaw=v.toFloat())))}
                slider(words("カメラの傾き","Camera pitch"),-9,12,scene.camera.pitch.toInt(),deg){v->update(scene.copy(camera=scene.camera.copy(pitch=v.toFloat())))}
                slider(words("カメラのズーム","Camera zoom"),80,120,(scene.camera.zoom*100).toInt(),{v->String.format(Locale.ROOT,"%.2f×",v/100f)}){v->update(scene.copy(camera=scene.camera.copy(zoom=v/100f)))}
                gap(section,10)
                label(section,words("壁紙の1日の速さ","Wallpaper day speed"),14f,ink,true)
                chips(section,if(jp())listOf("リアルタイム","2倍速")else listOf("Real time","2× Daylight"),HabitatClock.normalRates.indexOf(scene.clockRate),2){i->
                    val now=System.currentTimeMillis()
                    val rate=HabitatClock.normalRates[i]
                    if(rate!=scene.clockRate){
                        val origin=HabitatClock(scene.clockAnchor.takeIf{it>0}?:now,scene.clockRate,origin=scene.clockOrigin).at(now).minute
                        update(scene.copy(clockRate=rate,clockAnchor=now,clockOrigin=origin,timeSync=true));switchTab(1)
                    }
                }
                label(section,words("2倍速は昼夜の見た目だけ。行動・空腹・建築の時間は変わりません。","Only daylight is sped up. Actions, hunger and construction are unchanged."),12f,muted)
            }
            2->{
                label(section,words("サイズと位置","Size and position"),17f,ink,true);gap(section,5)
                label(section,words("プレビューで確認しながら調整。壁紙にも設定が引き継がれます。","Adjust in preview; settings carry over to your wallpaper."),13f,muted);gap(section,12)
                slider(words("大きさ","Size"),50,180,(scene.modelScale*100).toInt(),{v->String.format(Locale.ROOT,"%.2f×",v/100f)}){v->update(scene.copy(modelScale=v/100f))}
                slider(words("左右位置","Horizontal"),-20,20,(scene.modelX*100).toInt(),{v->"%+d%%".format(Locale.ROOT,v)}){v->update(scene.copy(modelX=v/100f))}
                slider(words("上下位置","Vertical"),-15,15,(scene.modelY*100).toInt(),{v->"%+d%%".format(Locale.ROOT,v)}){v->update(scene.copy(modelY=v/100f))}
                label(section,words("左右は住人の位置、上下は足を床に置いたまま構図を調整します。","Horizontal moves the character; vertical adjusts the frame without lifting it off the floor."),12f,muted);gap(section,8)
                addButton(section,words("標準サイズ・位置に戻す","Reset size and position")){update(scene.copy(modelScale=1f,modelX=0f,modelY=0f));switchTab(2)}
            }
            4->worldPanel()
            else->{
                label(section,words("世界の画風","World style"),17f,ink,true);gap(section,10)
                chips(section,if(jp())listOf("標準","フィギュア","粘土","切り絵","セルアニメ")else listOf("Original","Figure","Clay","Paper","Cel"),scene.worldLook.ordinal,2){i->
                    update(scene.copy(worldLook=WorldLook.entries[i]));switchTab(3)
                }
                option(section,words("輪郭のゆらぎ（ラインボイル）","Hand-drawn outline (line boil)"),scene.lineBoil){v->update(scene.copy(lineBoil=v))}
                label(section,words("住人の輪郭だけをわずかに揺らします。画風とは別に設定できます。","Subtle movement along the resident silhouette, independent of world style."),12f,muted)
                option(section,words("省電力中だけ夕暮れにする","Dusk while Battery Saver is on"),scene.powerDusk){v->update(scene.copy(powerDusk=v))}
                label(section,words("キャラ、風景、空や小物にまとめて反映。VRM本体は変更しません。","Styles the resident, scenery, sky and props without altering the VRM."),12f,muted);gap(section,12)
                label(section,words("標準のキャラ質感","Character finish"),17f,ink,true);gap(section,10)
                chips(section,if(jp())listOf("アニメ調","マット","光沢","フラット") else listOf("Toon","Matte","Gloss","Flat"),scene.style.ordinal,2){update(scene.copy(style=MaterialStyle.entries[it]))}
                label(section,words("明るい補助光と滑らかな陰影。VRMのテクスチャは未対応です。","Soft fill light and smooth normals. VRM textures are not supported yet."),12f,muted)
                gap(section,12);label(section,words("最大64 MiB／35万三角形／35万頂点。メモリの空き容量によって変わります。","Up to 64 MiB / 350k triangles / 350k vertices, depending on memory."),12f,muted)
            }
        }
    }
    private fun motionControls(){
        val supported=motion.supported
        val settings=DeviceMotionSettings.load(this)
        for(tilt in listOf(true,false)){
            section.addView(Switch(this).apply{
                text=if(tilt)words("横に傾けると転がる","Roll when device tilts")
                    else words("振ると住人が反応する（ホームのみ）","React to shakes (home screen only)")
                setTextColor(ink);textSize=14f;minHeight=dp(48)
                isChecked=if(tilt)settings.tilt else settings.shake
                isEnabled=supported
                setOnCheckedChangeListener{_,value->
                    val old=DeviceMotionSettings.load(this@MainActivity)
                    (if(tilt)old.copy(tilt=value)else old.copy(shake=value)).save(this@MainActivity)
                    updateMotion()
                }
            })
        }
        if(!supported)label(section,words("この端末には加速度センサーがありません。","This device has no accelerometer."),12f,muted)
        else label(section,words("センサーは表示中だけ使用します。壁紙の縦横はホームアプリやAndroidが決めます。縦固定でも、設定をオンにするとキャラが傾きに反応します。","Sensors only run while visible. The launcher and Android control wallpaper orientation. With the setting enabled, the companion can react to tilts even in portrait."),12f,muted)
        gap(section,8)
    }
    private fun slider(name:String,min:Int,max:Int,value:Int,format:(Int)->String,change:(Int)->Unit){
        val row=line()
        row.addView(txt(name,14f,ink,true),LinearLayout.LayoutParams(0,-2,1f))
        val current=txt(format(value),14f,accent,true);row.addView(current);section.addView(row)
        section.addView(SeekBar(this).apply{
            this.max=max-min;progress=(value-min).coerceIn(0,this.max);minimumHeight=dp(48)
            progressTintList=ColorStateList.valueOf(accent);thumbTintList=ColorStateList.valueOf(accent)
            contentDescription=name
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onProgressChanged(bar:SeekBar?,p:Int,fromUser:Boolean){current.text=format(p+min);if(fromUser)change(p+min)}
                override fun onStartTrackingTouch(bar:SeekBar?){}
                override fun onStopTrackingTouch(bar:SeekBar?){}
            })
        })
        gap(section,8)
    }
    private fun update(s:SceneSettings){scene=s;SceneStore.write(this,s);render.settings(s)}
    private fun pick(type:String,code:Int){
        if(busy)return
        try{
            @Suppress("DEPRECATION")
            startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply{addCategory(Intent.CATEGORY_OPENABLE);this.type=type;addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)},code)
        }catch(_:android.content.ActivityNotFoundException){status.setText(R.string.read_error)}
    }
    private fun showModelPicker() {
        if (busy) return
        val models = BuiltInModel.entries
        val hasSaved = ModelStore.hasCustom(this)
        val labels = models.map { words(it.japanese, it.english) }.toMutableList()
        if (hasSaved) labels.add(words("保存済みのVRM", "Saved imported VRM"))
        labels.add(words("ファイルからVRMを読み込む…", "Import a VRM file…"))
        val wanted = ModelStore.activeBuiltIn(this)
        val selected = if (wanted != null) models.indexOf(wanted) else if (hasSaved) models.size else -1
        AlertDialog.Builder(this)
            .setTitle(words("お部屋の住人", "Your room companion"))
            .setSingleChoiceItems(labels.toTypedArray(), selected) { dialog, index ->
                dialog.dismiss()
                if (index == labels.lastIndex) { pick("*/*", PICK_MODEL); return@setSingleChoiceItems }
                setBusy(true)
                progress.isIndeterminate = true
                status.text = words("お部屋の住人を読み込み中…", "Loading your room companion…")
                worker.execute {
                    val result = runCatching {
                        if (index < models.size) ModelStore.selectBuiltIn(applicationContext, models[index])
                        else ModelStore.selectSavedCustom(applicationContext)
                    }
                    runOnUiThread {
                        if (!isDestroyed && !isFinishing) {
                            result.fold(::show) { e ->
                                status.text = importFailure(e)
                            }
                            setBusy(false)
                        }
                    }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
    }
    private fun importFailure(e:Throwable):String {
        val detail=when(e){
            is VrmImportBudget.Exceeded->words(e.localized(true),e.localized(false))
            is OutOfMemoryError->words("端末のメモリが足りません。軽量版を試してください。","Not enough device memory. Try a lighter model.")
            is java.io.IOException->words("ファイルを開くか保存できません。アクセス権と空き容量を確認してください。","Couldn't open or save the file. Check access and free storage.")
            else->when(e.message){
                "VRM 0.x or 1.0 extension required","GLB 2.0 header required"->
                    words("VRM 0.xまたはVRM 1.0のファイルを選んでください。","Choose a VRM 0.x or VRM 1.0 file.")
                "Truncated GLB header","Truncated GLB data","Extra bytes after declared GLB length","Invalid GLB length"->
                    words("ファイルの長さが合いません。元のファイルを取り直してください。","The file length is incorrect. Get a fresh copy.")
                "Only triangle primitives supported","Unsupported accessor (sparse or wrong type)"->
                    words("この形状形式には未対応です。通常の三角形メッシュとして再出力してください。","This mesh layout is unsupported. Re-export as a regular triangle mesh.")
                else->words("未対応または破損したVRMです。","Unsupported or malformed VRM.")
            }
        }
        return words("読み込み失敗：","Import failed: ")+detail
    }
    private fun show(g:Geometry){
        render.model(g);hasModel=true;apply.isEnabled=true;apply.alpha=1f
        choose.text=words("住人を変更","Change companion")
        status.text=words("準備完了 · ","Ready · ")+g.triangleCount.toString()+words(" 三角形"," triangles")+if(g.rig!=null)words(" · 骨格あり"," · Rigged")else ""
    }
    private fun setBusy(value:Boolean){busy=value;choose.isEnabled=!value;apply.isEnabled=!value&&hasModel;apply.alpha=if(apply.isEnabled)1f else .45f;progress.visibility=if(value)View.VISIBLE else View.GONE}
    @Deprecated("Platform callback.")
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode,resultCode,data)
        if(resultCode!=RESULT_OK||requestCode!=PICK_MODEL)return
        val uri=data?.data?:return
        setBusy(true);progress.progress=0;progress.isIndeterminate=false
        status.text=words("読み込み中…","Reading…")
        worker.execute{
            val result=runCatching{ModelStore.select(applicationContext,uri){n->runOnUiThread{if(!isDestroyed){progress.isIndeterminate=n>100;progress.progress=n.coerceAtMost(100);status.text=if(n>100)words("3D形状を解析中…","Parsing 3D geometry…") else words("読み込み中 ","Reading ")+n+"%"}}}}
            runOnUiThread{if(!isDestroyed&&!isFinishing){result.fold({show(it)},{status.text=importFailure(it)});setBusy(false)}}
        }
    }
    override fun onResume(){
        super.onResume();active=true
        displays?.registerDisplayListener(rotationListener,Handler(Looper.getMainLooper()))
        if(::render.isInitialized){render.visible(true);readRotation();updateMotion()}
        refreshPreviewResidentStatus()
        if(::section.isInitialized&&activeTab==4)switchTab(4)
    }
    override fun onPause(){
        active=false;displays?.unregisterDisplayListener(rotationListener)
        if(::render.isInitialized){updateMotion();render.visible(false)}
        super.onPause()
    }
    override fun onSaveInstanceState(outState:Bundle){
        super.onSaveInstanceState(outState)
        outState.putInt("settings_tab",activeTab)
        outState.putString("preview_orientation",previewOrientation.name)
        lastInThisOrientation?.let{outState.putInt("preview_rotation",it)}
    }
    override fun onDestroy(){labDialog?.dismiss();worker.shutdownNow();if(::render.isInitialized)render.close();super.onDestroy()}
    companion object{private const val PICK_MODEL=42}
    private fun zoneLabel(zone:HouseZone)=when(zone.name){
        "GARDEN"->words("庭","Garden");"FOREST"->words("森","Forest");"RIVER"->words("川","River")
        "SEA"->words("浜","Beach");"MOUNTAIN"->words("山","Mountain");"CAVE"->words("洞窟","Cave");"HIDDEN_GROVE"->words("洞窟の先の森","Hidden grove")
        "BEDROOM"->words("寝室","Bedroom");"KITCHEN"->words("台所","Kitchen");else->words("小屋","Home")
    }
    private fun taskLabel(task:IslandSandbox.Task):String = when(task.name){
        "BRANCH"->words("枝を集める","Gather branches");"STONE"->words("石を拾う","Gather stones")
        "FORAGE"->words("食べものを探す","Forage");"MAKE_AXE"->words("斧を作る","Make an axe")
        "GATHER_BAMBOO"->words("竹を採る","Gather bamboo")
        "CHOP"->words("木を切る","Chop wood");"SURVEY"->words("小屋の場所を探す","Look for a home site")
        "FOUNDATION"->words("小屋の土台を作る","Build the foundation");"WALLS"->words("壁を立てる","Build the walls")
        "ROOF"->words("屋根をかける","Build the roof");"BRIDGE_DECK"->words("橋の板を渡す","Build the bridge deck")
        "BRIDGE_RAILS"->words("橋に手すりをつける","Add bridge railings");"TOY"->words("おもちゃを作る","Make a toy")
        "EAT"->words("ごはんを食べる","Eat");"FISH"->words("魚を釣る","Fish")
        "READ_NEWS"->words("漂流瓶を読む","Read a bottle note");"REST"->words("ひと休みする","Rest")
        "EXPLORE_FARBANK"->words("対岸の花あかりの原を歩く","Explore the far-bank meadow");"EXPLORE_GROVE"->words("洞窟の先の森を歩く","Explore the hidden grove")
        "CROSS"->words("橋を渡る","Cross the bridge");"LOOK_BIRDS"->words("鳥を眺める","Watch birds")
        "FARM"->words("畑で野菜を育てる","Tend the crops");"FEED_COW"->words("牛を見に行く","Visit the cow")
        "FIBER"->words("結び材を探す","Gather fibers");"LEAF_SHELTER"->words("葉っぱの雨よけを作る","Build a leaf shelter")
        "HUT_UPGRADE"->words("小屋を増築する","Extend the cabin");"PLANT"->words("苗を植える","Plant a sapling")
        "CLEAR_LAND"->words("土地をならす","Clear a plot");"CAVE_DIG"->words("洞窟を掘り広げる","Open a cave section")
        "BUILD_DOCK"->words("桟橋を作る","Build a dock");"BUILD_BOAT"->words("舟を作る","Build a boat")
        "BOAT_FISH"->words("舟に乗って釣る","Fish offshore");"EXPLORE_SEA_CAVE"->words("舟で海食洞の入口を調べる","Inspect the sea-cave entrance by boat");"DRIFTWOOD"->words("流木を拾う","Collect driftwood")
        "PEBBLES"->words("小石を拾う","Collect pebbles");"FIRST_FIRE"->words("火を起こす","Light the first fire")
        "MAKE_BOW"->words("弓を作る","Craft a bow");"GATHER_CRAB"->words("カニを採る","Gather crab")
        "GATHER_BIRD"->words("鳥の食材を採る","Gather wild bird");"COOK_GAME"->words("カニ・鳥を調理","Cook crab or bird")
        "MAKE_KNIFE"->words("石の刃を作る","Make a stone blade");"COOK_FISH"->words("魚を焼く","Cook a fish")
        else->words("島を見て回る","Explore the island")
    }
    private val vignetteCatalog by lazy { runCatching{IslandVignettes.load(this)}.getOrDefault(emptyList()) }
    private fun selectVignette(){
        val byZone=vignetteCatalog.groupBy{it.zone}
        val zones=byZone.keys.sortedBy(::zoneLabel)
        AlertDialog.Builder(this).setTitle(words("イベント試演：場所","Event preview: location"))
            .setItems(zones.map(::zoneLabel).toTypedArray()){_,i->
                val events=byZone.getValue(zones[i])
                AlertDialog.Builder(this).setTitle(zoneLabel(zones[i]))
                    .setItems(events.map{"${it.cue}  ${it.title}"}.toTypedArray()){_,j->render.replayVignette(events[j])}
                    .setNegativeButton(words("閉じる","Close"),null).show()
            }.setNegativeButton(words("閉じる","Close"),null).show()
    }
    private var labDialog:AlertDialog?=null
    private fun openIslandLab(){
        val lab=IslandDebugLab(0x6ab17a7L)
        var speed=1
        val status=TextView(this).apply{setPadding(16,12,16,12);textSize=15f}
        val body=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(24,10,24,0)}
        val scroller=ScrollView(this).apply{addView(body)}
        val ticker=Handler(Looper.getMainLooper())
        fun describe(extra:String=""){
            val clock=String.format(Locale.ROOT,"%02d:%02d",lab.minute/60,lab.minute%60)
            val s=lab.state
            status.text=words("テスト島","Test island")+"  ·  "+speed+"×\n"+
                words("日目 ","Day ")+lab.day+"  "+clock+"\n"+
                words("現在：","Now: ")+(s.active?.let(::taskLabel)?:words("次の行動を選ぶ","Choosing the next action"))+"\n"+
                words("前回：","Last: ")+(s.journal.lastOrNull()?.task?.let(::taskLabel)?:"—")+"\n"+
                words("小屋 ","House ")+s.houseStage+"/3 · "+words("橋 ","Bridge ")+s.bridgeStage+"/2 · "+words("丸太 ","Logs ")+s.logs+
                if(extra.isEmpty())"" else "\n"+extra
        }
        body.addView(TextView(this).apply{text=words("隔離シミュレーション。進行はここだけで、地形や住民の映像は変えません。","Isolated simulation. It does not change the wallpaper or the rendered resident.")})
        body.addView(status)
        fun button(title:String,fn:()->Unit){body.addView(Button(this).apply{text=title;setOnClickListener{fn()}})}
        for(r in listOf(1,10,60))button(if(r==1)words("等速","Normal speed") else words("${r}倍速","${r}× speed")){speed=r;describe()}
        button(words("次の行動完了まで","Finish next action")){lab.next();describe()}
        button(words("翌朝の時計へ","Set clock to next morning")){lab.tomorrow();describe()}
        button(words("行動を選んで早送り","Jump to an action")){
            val tasks=listOf("LEAF_SHELTER","FIRST_FIRE","CAVE_DIG","BUILD_BOAT").mapNotNull{key->IslandSandbox.Task.entries.firstOrNull{it.name==key}}
            AlertDialog.Builder(this).setItems(tasks.map(::taskLabel).toTypedArray()){_,i->
                val found=lab.next(tasks[i].name)
                describe(if(found) "" else words("試行範囲では見つかりませんでした。","Action did not occur within the simulation budget."))
            }.show()
        }
        val dialog=AlertDialog.Builder(this).setTitle(words("開発用・テスト島","Development test island")).setView(scroller)
            .setNegativeButton(words("閉じる","Close"),null).create()
        labDialog=dialog
        val pulse=object:Runnable{override fun run(){if(dialog.isShowing){if(active){lab.tick(250,speed);describe()};ticker.postDelayed(this,250)}}}
        dialog.setOnDismissListener{ticker.removeCallbacksAndMessages(null);if(labDialog===dialog)labDialog=null}
        dialog.show();describe();ticker.postDelayed(pulse,250)
    }
    private val islandWorld by lazy{ WorldStore(this) }
    private val islandResidentStatus by lazy{ IslandResidentStatus.Store(this) }
    private var previewResidentStatus:TextView?=null
    private fun residentHeadline(snapshot:IslandResidentStatus.Snapshot?):String {
        val s=snapshot ?: return words("ホーム壁紙での様子はまだ未記録です。","No home-wallpaper observation yet.")
        val activity=when(s.phase){
            IslandResidentStatus.Phase.CHOOSING->words("次の行動を考え中","Choosing the next action")
            IslandResidentStatus.Phase.MOVING->words("移動中","Travelling")
            IslandResidentStatus.Phase.WORKING->s.task?.let{if(jp())IslandTaskText.name(it)else taskLabel(it)}?:words("作業中","Working")
            IslandResidentStatus.Phase.CROSSING->words("橋を渡っている","Crossing the bridge")
            IslandResidentStatus.Phase.SLEEPING->words("ひと休み","Resting")
            IslandResidentStatus.Phase.SHELTERING->words("雨を避けている","Taking cover from rain")
            IslandResidentStatus.Phase.PLAYING->words("寄り道を楽しんでいる","Taking a playful detour")
            IslandResidentStatus.Phase.ENCOUNTER->words("生き物と出会った","Encountered wildlife")
        }
        val place=if(s.pasture)words("牧場","Pasture")else zoneLabel(s.place)
        val source=if(s.phase==IslandResidentStatus.Phase.MOVING&&s.headingTo!=null)
            words("出発：","From: ")+place else place
        return "$source  ·  $activity"
    }
    private fun refreshPreviewResidentStatus(){
        val target=previewResidentStatus?:return
        val state=islandWorld.sandbox()
        val seen=islandResidentStatus.read(state.seed)
        target.text=words("住人の最新記録：","Resident last seen: ")+residentHeadline(seen)+
            (seen?.headingTo?.let{"\n"+words("行き先：","To: ")+zoneLabel(it)}?:"")
    }
    private var fullJournal=false
    private fun worldPanel(){
        val world=WorldStore(this)
        val s=world.sandbox()
        label(section,words("島の暮らし","Island life"),19f,ink,true)
        label(section,words("住人が自分で採集し、住む場所や次の作業を決めます。","Your resident gathers supplies and chooses where to live and what to do."),13f,muted)
        gap(section,8)
        val seen=islandResidentStatus.read(s.seed)
        label(section,words("最後に見えた住人の様子","Resident last seen"),12f,muted)
        label(section,residentHeadline(seen),17f,accent,true)
        seen?.headingTo?.let{label(section,words("行き先：","Destination: ")+zoneLabel(it),14f,ink)}
        val interest=if(s.count<4L)words("まだ探っている","Still exploring") else when(IslandVocation.profile(s).leaning){
            IslandVocation.Leaning.FARMER->words("畑と牧場 🌱","Fields and pasture 🌱")
            IslandVocation.Leaning.HUNTER->words("釣りや狩り 🎣","Fishing and hunting 🎣")
            IslandVocation.Leaning.CRAFTER->words("ものづくり 🛠️","Crafting 🛠️")
        }
        label(section,words("最近の好み：","Recent interest: ")+interest,13f,muted)
        val observation=IslandSurface.observed(s)
        val anchor=observation?:seen?.let{IslandSurface.map(s,it.place).copy(current=it.place,destination=it.headingTo)}?:
            IslandSurface.map(s,null).copy(current=s.journal.lastOrNull()?.zone,destination=null)
        fun pinZone(zone:HouseZone?)=if(zone==HouseZone.HIDDEN_GROVE)HouseZone.CAVE else zone
        val mapState=anchor.copy(current=pinZone(anchor.current),destination=pinZone(anchor.destination))
        val mapHint=txt("",12f,muted)
        val map=IslandMap(this,words("ja","en")=="ja"){zone->
            mapHint.text=zoneLabel(zone)
        }
        map.update(mapState)
        section.addView(map,LinearLayout.LayoutParams(-1,-2))
        mapHint.text=(if(observation!=null||seen!=null)words("地図の最終観測地点：","Last seen place on map: ")else words("最終記録地点：","Last recorded location: "))+
            (anchor.current?.let(::zoneLabel)?:words("未記録","Not recorded"))+" ・ "+
            (anchor.destination?.let{words("目的地：","Destination: ")+zoneLabel(it)}?:words("目的地なし","No destination"))
        section.addView(mapHint)
        label(section,words("対岸へ歩いて渡るには完成した橋が必要です。浅瀬と飛び石は渡れません。","A usable bridge is required to reach the far bank on foot. The shallows and stepping stones are not walkable crossings.")+
            (if(s.bridgeBuilt&&!s.bridgeReady)words(" 橋は修理待ち。"," Bridge closed for repair.")else ""),12f,muted)
        val dwelling=when{
            s.upgraded->words("増築した小屋","Extended cabin")
            s.houseStage==3->words("小屋","Cabin")
            s.houseStage>=2->words("木のあばら家","Wood shack")
            s.houseStage==1->words("土台","Foundation")
            s.shelter->words("葉っぱの雨よけ","Leaf shelter")
            else->words("住まいなし","No shelter")
        }
        label(section,dwelling+"  ·  "+words("橋 ","Bridge ")+s.bridgeStage+"/2",14f,ink,true)
        val satiety=world.provisions().satiety
        label(section,words("満腹度：","Fullness: ")+satiety+"/100",13f,muted)
        if(seen?.phase==IslandResidentStatus.Phase.WORKING&&seen.task==s.active)
            s.active?.takeIf{s.elapsed>0L}?.let{task->
                label(section,words("保存済みの進捗：","Saved progress: ")+"${(s.elapsed*100L/task.ms).coerceIn(1,99)}%",13f,muted)
            }
        val site=s.site?.let{zoneLabel(it.zone)}?:words("まだ決めていません","Not chosen yet")
        label(section,words("小屋の場所：","Home site: ")+site,13f,muted)
        label(section,words("備蓄","Provisions"),16f,ink,true)
        label(section,words("食料：食べられる分 ","Food: ready portions ")+s.food+words(" ・生魚 "," / raw fish ")+s.rawFish+words(" ・カニ "," / crab ")+s.rawCrab+words(" ・鳥 "," / wild bird ")+s.rawBird,13f,muted)
        label(section,words("建材：枝 ","Materials: branches ")+s.branch+words(" ・石 "," / stone ")+s.stone+
            words(" ・丸太 "," / logs ")+s.logs+words(" ・板材 "," / planks ")+s.planks+words(" ・粘土 "," / clay ")+s.clay,13f,muted)
        label(section,words("竹材：","Bamboo: ")+s.bamboo,13f,muted)
        label(section,words("飼料：青草 ","Feed: grass ")+s.grass+words(" ・干し草 "," / hay ")+s.hay,13f,muted)
        val plots=s.cultivation.plots.count{it.stage(s.islandMillis)!=IslandCultivation.Stage.WILD}
        val ripe=s.cultivation.plots.count{it.stage(s.islandMillis)==IslandCultivation.Stage.RIPE}
        label(section,words("畑：","Plots: ")+plots+words(" 区画 ・収穫できる畝 "," tilled / ready ")+ripe,13f,muted)
        label(section,words("斧：","Axe: ")+(if(s.axe)words("あり","Ready")else words("まだ","Not yet"))+
            words("  ·  火：","  ·  Fire: ")+(if(s.hearth)words("あり","Ready")else words("まだ","Not yet"))+
            words("  ·  刃物：","  ·  Blade: ")+(if(s.knife)words("あり","Ready")else words("まだ","Not yet")),13f,muted)
        label(section,words("洞窟 ","Cave ")+s.caveStage+"  ·  "+words("舟：","Boat: ")+(if(s.boat)words("あり","Ready")else words("まだ","Not yet")),13f,muted)
        val discoveries=listOfNotNull(if(s.farBankVisited)words("花あかりの原","Far-bank meadow") else null,
            if(s.hiddenGroveVisited)words("洞窟の先の森","Hidden grove") else null)
        if(discoveries.isNotEmpty())label(section,words("見つけた場所：","Discovered: ")+discoveries.joinToString(" / "),13f,muted)
        if(s.axe||s.bridgeBuilt||s.houseStage>=3){
            val roof=100-s.wear.roof*100/IslandDurability.ROOF_WEAR_MAX
            val bridge=100-s.wear.bridge*100/IslandDurability.BRIDGE_WEAR_MAX
            val axe=100-s.wear.axe*100/IslandDurability.AXE_HITS_MAX
            label(section,words("耐久：","Condition: ")+
                listOfNotNull(if(s.houseStage>=3)words("屋根 ","Roof ")+roof+"%" else null,
                    if(s.bridgeBuilt)words("橋 ","Bridge ")+bridge+"%" else null,
                    if(s.axe)words("斧 ","Axe ")+axe+"%" else null).joinToString("  ·  "),13f,muted)
        }
        val badges=IslandBadges.earned(this,s)
        if(badges.isNotEmpty()){
            label(section,words("島のバッジ","Island badges"),16f,ink,true)
            for(badge in badges)label(section,"◆ "+words(badge.first,badge.second),13f,muted)
        }
        gap(section,8)
        label(section,words("最近のできごと","Recent moments"),16f,ink,true)
        if(s.journal.isEmpty())label(section,words("まだ記録はありません。ホーム壁紙で住人の暮らしが進むと、ここに残ります。",
            "Nothing logged yet. Moments appear here as your resident lives on the home wallpaper."),13f,muted)
        else for(e in s.journal.takeLast(if(fullJournal)50 else 5).asReversed()){
            val minute=e.minute.coerceIn(0,1439)
            val time=String.format(Locale.ROOT,"%02d:%02d",minute/60,minute%60)
            val stamp=runCatching{java.time.LocalDate.ofEpochDay(e.day.toLong()).toString()}.getOrDefault("—")+" "+time
            label(section,stamp+"  ·  "+zoneLabel(e.zone),12f,muted)
            label(section,taskLabel(e.task),14f,ink,true)
            gap(section,5)
        }
        if(s.journal.size>5)addButton(section,if(fullJournal)words("直近5件だけ表示","Show latest five") else words("全件を見る（最大50件）","Show all (up to 50)")){fullJournal=!fullJournal;switchTab(4)}
        val vignettesById=vignetteCatalog.associateBy{it.id}
        val recentVignettes=IslandVignetteLog.read(this)
        if(recentVignettes.isNotEmpty()){
            label(section,words("最近見た寄り道イベント","Recent island encounters"),16f,ink,true)
            for(item in recentVignettes.take(if(fullJournal)20 else 5)){
                val event=vignettesById[item.id]?:continue
                val time=String.format(Locale.ROOT,"%02d:%02d",item.minute/60,item.minute%60)
                val stamp=runCatching{java.time.LocalDate.ofEpochDay(item.day.toLong()).toString()}.getOrDefault("—")+" "+time
                label(section,"${event.cue} ${event.title}  ·  ${zoneLabel(event.zone)}  $stamp",13f,muted)
            }
        }
        addButton(section,words("島の記録を更新","Refresh island journal")){switchTab(4)}
        gap(section,10)
        label(section,words("島への差し入れ","Island care packages"),16f,ink,true)
        val gifts=IslandGiftStore(this)
        val giftState=gifts.read()
        label(section,words("島のお礼："+giftState.points+" pt","Island thanks: "+giftState.points+" pt"),15f,ink,true)
        label(section,words("ホーム壁紙の表示30秒で1点、累計5分でもう1点。差し入れは壁紙を表示したときに備蓄に入り、いっぱいなら空くまで待ちます。","Earn points from visible home wallpaper. Packages arrive when the wallpaper is running and wait for storage space."),12f,muted)
        for((gift,title) in listOf(IslandGifts.Gift.FRUIT_PACK to words("果物を差し入れる（1点）","Send fruit (1 point)"),IslandGifts.Gift.MATERIAL_PACK to words("枝と石を差し入れる（2点）","Send branches and stones (2 points)"))){
            if(gift !in giftState.gifts)addButton(section,title){if(gifts.redeem(gift))switchTab(4)}.isEnabled=giftState.points>=gift.cost
            else label(section,title+words(" ・手配済み"," / arranged"),12f,muted)
        }
        gap(section,8)
        addButton(section,words("島の暮らしを見本で見る","Watch the island life demo")){render.showSandboxDemo()}
        label(section,words("見本を見ても、住人の記録は変わりません。","Watching the demo does not change the island record."),12f,muted)
        if(vignetteCatalog.isNotEmpty())addButton(section,
            words("イベント試演（${vignetteCatalog.size}種）","Preview events (${vignetteCatalog.size})")){selectVignette()}
        addButton(section,words("開発用・テスト島","Development test island")){openIslandLab()}
        gap(section,15)
    }
}
