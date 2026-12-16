package io.github.capengineer.vrmhabitat

import android.app.Activity
import android.app.AlertDialog
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Intent
import android.content.res.ColorStateList
import java.util.Locale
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
    private var roomItems=emptyList<RoomItem>()
    private var importedProp:Geometry?=null
    private var selectedToy:Long?=null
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
        roomItems=RoomStore.read(this)
        render=RenderLoop(applicationContext){msg->runOnUiThread{if(!isDestroyed&&::status.isInitialized)status.text=words("描画エラー：","Rendering error: ")+msg.take(160)}}
        render.roomTheme(RoomStore.theme(this))
        val shell=column().apply{setBackgroundColor(base)}
        shell.setOnApplyWindowInsetsListener{v,insets->
            @Suppress("DEPRECATION")
            v.setPadding(insets.systemWindowInsetLeft,insets.systemWindowInsetTop,insets.systemWindowInsetRight,insets.systemWindowInsetBottom)
            insets
        }
        val pinned=resources.configuration.screenHeightDp>=700 && resources.configuration.fontScale<=1.25f
        val content=column().apply{setPadding(dp(18),dp(10),dp(18),dp(10))}
        if(pinned)shell.addView(content,LinearLayout.LayoutParams(-1,0,1f))
        else {
            val scroll=ScrollView(this).apply{isFillViewport=true;clipToPadding=false}
            scroll.addView(content);shell.addView(scroll,LinearLayout.LayoutParams(-1,0,1f))
        }
        val header=line()
        val title=column();label(title,"VRM HABITAT",22f,ink,true);label(title,words("小さな住人、あなただけの世界","A little world of your own"),12f,muted)
        header.addView(title,LinearLayout.LayoutParams(0,-2,1f))
        header.addView(txt("0.6.0",12f,muted).apply{gravity=Gravity.CENTER;background=rounded(panel,10);setPadding(dp(10),dp(8),dp(10),dp(8))})
        content.addView(header);gap(content,16)
        val card=column().apply{background=rounded(panel,18);setPadding(dp(10),dp(10),dp(10),dp(10))}
        val top=line();top.addView(txt(words("ライブプレビュー","LIVE PREVIEW"),12f,accent,true),LinearLayout.LayoutParams(0,-2,1f))
        val react=control(words("タッチ反応","React")){render.tap()};top.addView(react,LinearLayout.LayoutParams(dp(110),dp(48)))
        card.addView(top);gap(card,8)
        val preview=object:SurfaceView(this){
            override fun onTouchEvent(e:MotionEvent):Boolean{
                when(e.actionMasked){
                    MotionEvent.ACTION_DOWN,MotionEvent.ACTION_MOVE->render.point(e.x,e.y)
                    MotionEvent.ACTION_UP->{render.tap(e.x,e.y);performClick()}
                }
                return true
            }
            override fun performClick():Boolean{super.performClick();return true}
        }.apply{contentDescription=words("キャラクタープレビュー。タップで反応します","Character preview. Tap to react.")}
        preview.holder.addCallback(object:SurfaceHolder.Callback{
            override fun surfaceCreated(h:SurfaceHolder){}
            override fun surfaceChanged(h:SurfaceHolder,f:Int,w:Int,he:Int){render.surface(h.surface,w,he)}
            override fun surfaceDestroyed(h:SurfaceHolder){render.detach()}
        })
        val previewHeight=if(pinned)(resources.configuration.screenHeightDp*.30f).toInt().coerceIn(200,300) else 240
        // The wallpaper is normally portrait; a wide preview would hide framing problems.
        val metrics=resources.displayMetrics
        val previewRatio=(minOf(metrics.widthPixels,metrics.heightPixels).toFloat()/maxOf(metrics.widthPixels,metrics.heightPixels)).coerceIn(.38f,.75f)
        val previewSlot=FrameLayout(this).apply{setBackgroundColor(base)}
        previewSlot.addView(preview,FrameLayout.LayoutParams((dp(previewHeight)*previewRatio).toInt(),-1,Gravity.CENTER))
        card.addView(previewSlot,LinearLayout.LayoutParams(-1,dp(previewHeight)))
        gap(card,10)
        status=label(card,words("お部屋の住人を読み込み中…","Loading your room companion…"),13f,muted).apply{accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE}
        progress=ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal).apply{max=100;progressTintList=ColorStateList.valueOf(accent);visibility=View.GONE;card.addView(this)}
        gap(card,8);choose=addButton(card,words("住人を選ぶ","Choose a companion")){showModelPicker()}
        content.addView(card);gap(content,18)
        val tabRow=line();val names=if(jp())listOf("行動","カメラ","サイズ","質感","道具") else listOf("Actions","Camera","Size","Style","Toys")
        tabs=names.mapIndexed{i,n->control(n,i==0){switchTab(i)}.also{tabRow.addView(it,LinearLayout.LayoutParams(0,dp(48),1f).apply{marginEnd=if(i==names.lastIndex)0 else dp(6)})}}
        content.addView(tabRow);gap(content,10)
        section=column().apply{background=rounded(panel,18);setPadding(dp(14),dp(14),dp(14),dp(14))}
        if(pinned){
            val settingsScroll=ScrollView(this).apply{isFillViewport=true;addView(section)}
            content.addView(settingsScroll,LinearLayout.LayoutParams(-1,0,1f))
        }else content.addView(section)
        switchTab(0)
        val footer=column().apply{setPadding(dp(18),dp(10),dp(18),dp(12));setBackgroundColor(base)}
        apply=addButton(footer,words("壁紙に設定  →","Set live wallpaper  →"),true){
            try{startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,ComponentName(this,HabitatWallpaper::class.java)))}
            catch(_:Exception){status.setText(R.string.wallpaper_error)}
        }.apply{isEnabled=false;alpha=.45f}
        shell.addView(footer);setContentView(shell)
        worker.execute{
            val g=ModelStore.load(applicationContext);val prop=RoomStore.loadProp(applicationContext)
            runOnUiThread{if(!isDestroyed){if(g!=null&&!busy)show(g);importedProp=prop;render.room(roomItems,prop);if(activeTab==4)switchTab(4)}}
        }
    }
    private fun switchTab(i:Int){
        activeTab=i;tabs.forEachIndexed{k,b->styleButton(b,k==i)};section.removeAllViews()
        when(i){
            0->{
                label(section,words("住人と遊ぶ","Play with your character"),17f,ink,true);gap(section,5)
                label(section,words("プレビューで動きを試す。壁紙は自動で行動します。","Try a move in preview. Wallpaper plays automatically."),13f,muted);gap(section,12)
                chips(section,if(jp())listOf("自動","待機","散歩","ジャンプ","回転","ダンス","睡眠","伸び","喜ぶ","奥へ探索","接近","かくれんぼ","脱出","ノック","顔をぺたん","こちらを見る","道具で遊ぶ","突進・ヒビ") else listOf("Auto","Idle","Walk","Jump","Spin","Dance","Sleep","Stretch","Cheer","Explore","Approach","Peek","Escape","Knock","Face press","Look","Play","Dash & crack"),action.ordinal,3){action=Action.entries[it];render.action(action)}
            }
            1->{
                label(section,words("カメラの構図","Camera framing"),17f,ink,true);gap(section,5)
                label(section,words("指紋マークを避けるには「指紋を避ける」か、上下・左右を調整。壁紙にも反映します。","Use Fingerprint clearance or adjust the frame to leave space for the lock-screen fingerprint icon. Wallpaper uses the same settings."),13f,muted);gap(section,10)
                chips(section,if(jp())listOf("正面","上に寄せる","斜め左","斜め右","指紋を避ける")else listOf("Front","Lifted","Left","Right","Fingerprint clearance"),(CameraFraming.presets+CameraFraming.lockScreenSafe).indexOf(scene.camera),2){
                    update(scene.copy(camera=(CameraFraming.presets+CameraFraming.lockScreenSafe)[it]));switchTab(1)
                }
                val pct={v:Int->"%+d%%".format(Locale.ROOT,v)}
                val deg={v:Int->"%+d°".format(Locale.ROOT,v)}
                slider(words("構図・左右","Frame horizontally"),-25,25,(scene.camera.panX*100).toInt(),pct){v->update(scene.copy(camera=scene.camera.copy(panX=v/100f)))}
                slider(words("構図・上下","Frame vertically"),-15,30,(scene.camera.panY*100).toInt(),pct){v->update(scene.copy(camera=scene.camera.copy(panY=v/100f)))}
                slider(words("カメラの向き","Camera yaw"),-18,18,scene.camera.yaw.toInt(),deg){v->update(scene.copy(camera=scene.camera.copy(yaw=v.toFloat())))}
                slider(words("カメラの傾き","Camera pitch"),-9,12,scene.camera.pitch.toInt(),deg){v->update(scene.copy(camera=scene.camera.copy(pitch=v.toFloat())))}
                slider(words("カメラのズーム","Camera zoom"),80,120,(scene.camera.zoom*100).toInt(),{v->String.format(Locale.ROOT,"%.2f×",v/100f)}){v->update(scene.copy(camera=scene.camera.copy(zoom=v/100f)))}
                section.addView(Switch(this).apply{text=words("時間に合わせて明るさを変える","Follow local time");setTextColor(ink);textSize=14f;minHeight=dp(48);isChecked=scene.timeSync;setOnCheckedChangeListener{_,v->update(scene.copy(timeSync=v))}})
                label(section,words("可愛い3Dの部屋のみ。背景画像は使いません。","One cute 3D room; no background images."),12f,muted)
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
            4->toyPanel()
            else->{
                label(section,words("キャラクターの質感","Character finish"),17f,ink,true);gap(section,10)
                chips(section,if(jp())listOf("アニメ調","マット","光沢","フラット") else listOf("Toon","Matte","Gloss","Flat"),scene.style.ordinal,2){update(scene.copy(style=MaterialStyle.entries[it]))}
                label(section,words("明るい補助光と滑らかな陰影。VRMのテクスチャは未対応です。","Soft fill light and smooth normals. VRM textures are not supported yet."),12f,muted)
                gap(section,12);label(section,words("読み込み上限：64 MiB／25万三角形／25万頂点","Import limits: 64 MiB / 250k triangles / 250k vertices"),12f,muted)
            }
        }
    }
    private fun toyName(k:ToyKind)=when(k){ToyKind.BLOCK->words("積み木","Block");ToyKind.BALL->words("ボール","Ball");ToyKind.PLUSH->words("ぬいぐるみ","Plush");ToyKind.IMPORTED->words("読み込んだ道具","Imported prop");ToyKind.CUPCAKE->words("カップケーキ","Cupcake");ToyKind.DUCK->words("アヒル","Duck");ToyKind.STAR->words("星のクッション","Star cushion");ToyKind.GIFT->words("プレゼント箱","Gift box")}
    private fun saveToys(items:List<RoomItem>){roomItems=items;RoomStore.write(this,items);render.room(items,importedProp)}
    private fun addToy(k:ToyKind){
        if(roomItems.size>=RoomWorld.MAX_ITEMS){status.text=words("道具は最大8個です","Up to eight toys");return}
        val id=(roomItems.maxOfOrNull{it.id}?:0L)+1L
        val i=roomItems.size;val v=RoomItem(id,k,-.55f+(i%4)*.36f,5.2f+(i/4)*1.2f)
        selectedToy=id;saveToys(roomItems+v);switchTab(4)
    }
    private fun toyPanel(){
        label(section,words("3Dの部屋","3D room"),17f,ink,true)
        val themes=RoomTheme.entries
        chips(section,listOf(words("ローズ寝室","Rose bedroom"),words("ミント喫茶室","Mint tearoom"),words("月夜の読書室","Moon library")),RoomStore.theme(this).ordinal,2){val v=themes[it];RoomStore.writeTheme(this,v);render.roomTheme(v);switchTab(4)}
        gap(section,8)
        label(section,words("おもちゃ箱","Toy box"),17f,ink,true)
        label(section,words("3Dの部屋で遊べます。配置は最大8個、壁紙にも保存されます。","Play in the 3D room. Up to eight toys; layout also saved for wallpaper."),12f,muted);gap(section,8)
        addButton(section,words("3Dの部屋で遊ぶ","Play in 3D room"),true){action=Action.AUTO;render.action(action);render.play()}
        gap(section,6)
        val builtIns=ToyKind.entries.filter{it!=ToyKind.IMPORTED}
        chips(section,builtIns.map(::toyName),-1,2){addToy(builtIns[it])}
        addButton(section,words("＋ GLB道具を読み込む","＋ Import GLB prop")){pick("*/*",PICK_PROP)}
        if(importedProp!=null&&roomItems.none{it.kind==ToyKind.IMPORTED})addButton(section,words("保存した道具を置く","Place saved prop")){addToy(ToyKind.IMPORTED)}
        gap(section,8);label(section,words("配置済みの道具","Placed toys"),14f,ink,true)
        val selected=roomItems.firstOrNull{it.id==selectedToy}?:roomItems.firstOrNull()
        if(selected!=null){
            selectedToy=selected.id
            chips(section,roomItems.map{toyName(it.kind)+" #"+it.id},roomItems.indexOf(selected),2){selectedToy=roomItems[it].id;switchTab(4)}
            slider(words("左右","Horizontal"),-65,65,(selected.x*100).toInt(),{v->"$v%"}){v->saveToys(roomItems.map{if(it.id==selected.id)it.copy(x=v/100f)else it})}
            slider(words("奥行き","Depth"),45,74,(selected.d*10).toInt(),{v->String.format(Locale.ROOT,"%.1f",v/10f)}){v->saveToys(roomItems.map{if(it.id==selected.id)it.copy(d=v/10f)else it})}
            addButton(section,words("選択した道具を片付ける","Remove selected toy")){saveToys(roomItems.filter{it.id!=selected.id});selectedToy=null;switchTab(4)}
        }
        label(section,words("GLB 2.0・8 MiB／2万三角形まで。色・形状のみ。新規読込は保存道具を置き換えます。","GLB 2.0, 8 MiB / 20k triangles. Geometry and colors only. Import replaces saved prop."),12f,muted)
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
                                status.text = words("読み込み失敗：", "Load failed: ") + (e.message?.take(160) ?: "")
                            }
                            setBusy(false)
                        }
                    }
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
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
        if(resultCode!=RESULT_OK||requestCode !in listOf(PICK_MODEL,PICK_PROP))return
        val uri=data?.data?:return
        setBusy(true);progress.progress=0;progress.isIndeterminate=requestCode!=PICK_MODEL
        status.text=words("読み込み中…","Reading…")
        worker.execute{
            if(requestCode==PICK_MODEL){
                val result=runCatching{ModelStore.select(applicationContext,uri){n->runOnUiThread{if(!isDestroyed){progress.isIndeterminate=n>100;progress.progress=n.coerceAtMost(100);status.text=if(n>100)words("3D形状を解析中…","Parsing 3D geometry…") else words("読み込み中 ","Reading ")+n+"%"}}}}
                runOnUiThread{if(!isDestroyed&&!isFinishing){result.fold({show(it)},{status.text=words("読み込み失敗：","Import failed: ")+(it.message?.take(160)?:words("未対応または破損","Unsupported or malformed"))});setBusy(false)}}
            }else{
                val result=runCatching{RoomStore.importProp(applicationContext,uri)}
                runOnUiThread{if(!isDestroyed&&!isFinishing){result.fold({g->
                    importedProp=g;if(roomItems.none{it.kind==ToyKind.IMPORTED}&&roomItems.size<RoomWorld.MAX_ITEMS)addToy(ToyKind.IMPORTED)else render.room(roomItems,g)
                    status.text=words("道具を保存しました","Prop saved");switchTab(4)
                },{status.text=words("道具読み込み失敗：","Prop import failed: ")+(it.message?.take(160)?:"")});setBusy(false)}}
            }
        }
    }
    override fun onResume(){super.onResume();if(::render.isInitialized)render.visible(true)}
    override fun onPause(){if(::render.isInitialized)render.visible(false);super.onPause()}
    override fun onDestroy(){worker.shutdownNow();if(::render.isInitialized)render.close();super.onDestroy()}
    companion object{private const val PICK_MODEL=42;private const val PICK_PROP=44}
}
