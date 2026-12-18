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
import kotlin.math.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Owns all EGL/GLES state on one render thread, shared by preview and wallpaper. */
class RenderLoop(private val context:Context,private val lockScreenActive:()->Boolean={false},private val homeSurface:()->Boolean={false},private val onError:(String)->Unit={}){
    private val thread=HandlerThread("HabitatGL").apply{start()}
    private val handler=Handler(thread.looper)
    private var display:EGLDisplay=EGL_NO_DISPLAY
    private var eglContext:EGLContext=EGL_NO_CONTEXT
    private var eglSurface:EGLSurface=EGL_NO_SURFACE
    private var scene:GpuScene?=null
    private var geometry:Geometry?=null
    private var settings=SceneStore.read(context)
    private var visible=false
    private var wallpaperViewport:WallpaperViewport?=null
    private var width=0;private var height=0
    private val tumble=OrientationTumble()
    private val autoCamera=AutomaticCamera(SystemClock.elapsedRealtime())
    private val cinema=CinematicCamera()
    private val islandOrbit=IslandOrbit()
    private var orbitPauseUntil=0L
    private val farmPrefs=context.getSharedPreferences("island_life",Context.MODE_PRIVATE)
    private val power=context.getSystemService(android.os.PowerManager::class.java)
    private val islandPower=IslandPower()
    private val weatherTransition=IslandWeather.Transition()
    private val rainSession=IslandShelter.RainSession()
    private var leisure:IslandLeisure.Run?=null
    private var leisureSeconds=0f
    private var leisureAfterCount=-1L
    private var rainPlayed=false
    private var caveReplaySeconds=0f
    private var stormBeganAt=0L
    private var saver=false
    private var saverReadAt=0L
    private var islandWeather=IslandWeather.Kind.CLEAR
    private var islandWorldMinute=0
    private var shownMinute=420
    private var farm=IslandLife.State()
    private var savedFarm=farm
    private var farmKey=""
    private var farmSaveAt=0L
    private var cow=IslandCow.State()
    private var savedCow=cow
    private var cowSaveAt=0L
    private var ranchSlot=-1
    private var ranchPlaying=false
    private var ranchReaction:ReactionIcon?=null
    private val cowKey get()=farmKey+"_cow"
    private fun saveCow(){
        if(!homeSurface()||farmKey.isEmpty()||cow==savedCow)return
        if(IslandCow.saveIfCurrent(savedCow,cow,{farmPrefs.getString(cowKey,null)},{farmPrefs.edit().putString(cowKey,it).apply();true}))savedCow=cow
        else {cow=IslandCow.decode(farmPrefs.getString(cowKey,null));savedCow=cow}
    }
    private var islandDemo:IslandLife.State?=null
    private var keepsake=false
    private var sightings=0
    private fun loadFarm(mode:CraftWorld.Mode){
        farmKey=mode.name;farm=IslandLife.decode(farmPrefs.getString(farmKey,null));savedFarm=farm
        cow=IslandCow.decode(farmPrefs.getString(cowKey,null));savedCow=cow
        ranchSlot=-1;ranchPlaying=false
        keepsake=farmPrefs.getBoolean(farmKey+"_crystal",false)
        sightings=farmPrefs.getInt(farmKey+"_sight",0)
    }
    private fun saveFarm(){
        if(!homeSurface()||farmKey.isEmpty()||farm==savedFarm)return
        if(IslandLife.saveIfCurrent(savedFarm,farm,{farmPrefs.getString(farmKey,null)},{farmPrefs.edit().putString(farmKey,it).apply();true}))savedFarm=farm
        else loadFarm(craft.mode)
    }
    internal fun showIslandDemo()=submit{
        if(homeSurface())return@submit
        demoFounding=null;forageDemo=false;forage=null;demonstration=null;islandDemo=IslandLife.State();cow=IslandCow.State();ranchPlaying=false;tappedZone=null;forcedBedside=false;demoHome=true
        director.select(Action.AUTO);elapsedHome=0f;fieldTime=0f;priorHomeActivity=null;schedule()
    }
    private var strongShake=false
    private val timing=context.getSharedPreferences("habitat_time",Context.MODE_PRIVATE)
    private val firstAnchor=timing.getLong("anchor",0L).takeIf{it>0}?:System.currentTimeMillis().also{timing.edit().putLong("anchor",it).apply()}
    private val greetPrefs=context.getSharedPreferences("home_greeting",Context.MODE_PRIVATE)
    private val greeting=HomeGreeting(greetPrefs.getBoolean("shown",false))
    private fun clock()=HabitatClock(settings.clockAnchor.takeIf{it>0}?:firstAnchor,settings.clockRate,origin=settings.clockOrigin)
    private var habitatClock=clock()
    private var surpriseAt:Long?=null
    private var lastSurpriseAt:Long?=null
    private val director=HabitatDirector(SystemClock.elapsedRealtime())
    private var selectedRoomTheme=RoomStore.theme(context)
    private val home=HomeRoutine()
    private val worldStore=WorldStore(context)
    private val giftStore=IslandGiftStore(context)
    private var ownedGifts=giftStore.read().gifts
    private var sandboxSaved=worldStore.sandbox()
    private var sandbox=sandboxSaved
    private var sandboxDemo:IslandSandbox.State?=null
    private var provisions=worldStore.provisions()
    private var previewProvisions=IslandProvisions.State()
    private var encounter:IslandProvisions.Event?=null
    private var encounterAt=0L
    private var encounterPoint=RoomPoint(0f,6f)
    private var finishedTask:IslandSandbox.Task?=null
    private var outcomeLine:String?=null
    private var resultAt=0L
    private var unlockedBadge:String?=null
    private var provisionsSaveAt=0L
    private var islandSaveAt=0L
    private var sandboxWake=0f
    private var sandboxRelease:Long?=null
    private var sandboxCalmAt:Long?=null
    private var sandboxFinishedAt=-100_000L
    private var sandboxCrossBack=false
    private var sandboxBornAt=-1L
    private fun persistSandbox(){
        if(!homeSurface()||sandbox==sandboxSaved)return
        val prior=sandboxSaved
        sandbox=worldStore.saveSandbox(prior,sandbox)
        IslandBadges.record(context,prior,sandbox)?.let{unlockedBadge=it.first}
        sandboxSaved=sandbox
    }
    internal fun showSandboxDemo()=submit {
        if(homeSurface())return@submit
        replayVignette=null;vignette=null
        sandboxDemo=IslandSandbox.start(java.util.Random().nextLong())
        encounter=null;finishedTask=null;outcomeLine=null;previewProvisions=IslandProvisions.State()
        sandboxWake=0f;sandboxBornAt=-1L;displayZone=HouseZone.SEA;lastSurface=null;localPoint=IslandSandbox.spawn(requireNotNull(sandboxDemo)).point;worldJourney.snap(HouseZone.SEA,localPoint);nav.clear();cachedWanderBeat=Long.MIN_VALUE
        elapsedHome=0f;lastFrame=0L;sandboxFinishedAt=-100_000L;director.select(Action.AUTO)
        cinema.reset();schedule()
    }
    private var replayVignette:IslandVignettes.Event?=null
    internal fun replayVignette(event:IslandVignettes.Event)=submit {
        if(homeSurface())return@submit
        replayVignette=event
        sandboxDemo=IslandSandbox.start(22L).copy(count=24L,caveStage=if(event.zone==HouseZone.HIDDEN_GROVE)3 else 1,bridgeStage=2)
        displayZone=event.zone
        localPoint=when(event.zone){
            HouseZone.HIDDEN_GROVE->IslandPortal.groveLookout
            HouseZone.CAVE->RoomPoint(0f,7.90f)
            HouseZone.RIVER->RoomPoint(-.74f,6.35f)
            else->RoomPoint(0f,7.16f)
        }
        vignette=IslandVignettes.Run(event,localPoint,1f)
        finishedTask=null;encounter=null;boarOrigin=null;leisure=null;returningFromGrove=false
        nav.clear();worldJourney.snap(displayZone,localPoint);lastSurface=IslandSurface.origin(displayZone)
        fieldTime=0f;houseGait=RoomGait();footprints.clear()
        director.select(Action.AUTO);autoCamera.manual();cinema.reset();schedule()
    }
    private var nextGiftRead=0L
    private var founding:IslandFounding.State?=null
    private var savedFounding:IslandFounding.State?=null
    private var demoFounding:IslandFounding.State?=null
    private var foundingSaveAt=0L
    private var driftSeenSlot=-1
    private var driftAt=-1L
    private var forageSlot=-1
    private var forage:IslandForage.State?=null
    private var forageDemo=false
    private var wildFeedRequested=false
    private var giftSpotUntil=0L
    private fun saveFounding(){
        val before=savedFounding?:return
        val state=founding?:return
        if(!homeSurface()||before==state)return
        val moved=before.phase==IslandFounding.Phase.CHOP&&state.phase==IslandFounding.Phase.HOUSE
        val saved=worldStore.saveFounding(craft.mode,before,state)
        founding=saved;savedFounding=saved
        if(moved&&saved.phase==IslandFounding.Phase.HOUSE){craft=worldStore.load(craft.mode);savedCraft=craft}
    }
    internal fun showForageDemo()=submit {
        if(homeSurface())return@submit
        forageDemo=true;forage=IslandForage.State(IslandForage.Food.FISH)
        demoFounding=null;demonstration=null;islandDemo=null;demoHome=true;tappedZone=null;forcedBedside=false
        director.select(Action.AUTO);priorHomeActivity=null;elapsedHome=0f;schedule()
    }
    internal fun showFoundingDemo()=submit {
        if(homeSurface())return@submit
        forageDemo=false;forage=null;islandDemo=null;demoHome=true;demoFounding=IslandFounding.start(8L,worldStore.mode()==CraftWorld.Mode.HOME)
        demonstration=CraftWorld.start(worldStore.mode());tappedZone=null;forcedBedside=false
        director.select(Action.AUTO);priorHomeActivity=null;elapsedHome=0f;schedule()
    }
    private var craft=worldStore.load(worldStore.mode())
    private var savedCraft=craft
    private var settlement=worldStore.settlement()
    private var savedSettlement=settlement
    private var settlementSaveAt=0L
    private fun saveSettlement(){
        if(!homeSurface()||craft.mode!=CraftWorld.Mode.EMPTY||settlement==savedSettlement)return
        val wasSurveying=savedSettlement.surveying
        settlement=worldStore.saveSettlement(savedSettlement,settlement)
        savedSettlement=settlement
        if(wasSurveying&&settlement.phase==IslandSettlement.Phase.READY){craft=worldStore.load(craft.mode);savedCraft=craft}
    }
    private val vignetteDirector by lazy {
        val catalog=runCatching {
            IslandVignettes.load(context)
        }.getOrElse { android.util.Log.w("VRM Habitat","Could not load optional island events",it);emptyList() }
        IslandVignettes.Director(catalog)
    }
    private var vignette:IslandVignettes.Run?=null
    private var vignetteBeat=Long.MIN_VALUE
    private var demonstration:CraftWorld.State?=null
    private val footprints=IslandFootprints.Trail()
    private var houseGait=RoomGait()
    private fun saveCraft(){
        if(!homeSurface()||craft==savedCraft)return
        craft=worldStore.save(savedCraft,craft)
        savedCraft=craft
    }
    internal fun showCraftDemo()=submit{
        if(homeSurface())return@submit
        demoFounding=null;forageDemo=false;forage=null;islandDemo=null;demonstration=CraftWorld.start(worldStore.mode())
        director.select(Action.AUTO);home.reset()
        demoHome=false;tappedZone=null;forcedBedside=false;manualHomeActivity=null
        elapsedHome=0f;arrivedFor=0f;priorHomeActivity=null;schedule()
    }
    private var preferredField=worldStore.region()
    private var worldReadAt=0L
    private var fieldTime=0f
    private var lastShownCraft:CraftWorld.State?=null
    private var arrivedFor=0f
    fun refreshWorldSettings()=submit{refreshWorld();schedule()}
    fun showField(regionName:String){
        FieldTravel.selection(regionName)?.let{showZone(it,activity=HomeActivity.IDLE)}
    }
    private fun refreshWorld(){
        val mode=worldStore.mode()
        if(mode!=craft.mode){
            saveCraft();saveSettlement();saveFounding()
            founding=null;savedFounding=null;forage=null;forageSlot=-1
            craft=worldStore.load(mode);savedCraft=craft;arrivedFor=0f;lastShownCraft=null
        }else if(!homeSurface()||craft==savedCraft){
            craft=worldStore.load(mode);savedCraft=craft
        }
        if(homeSurface()&&visible&&!lockScreenActive()&&founding==null){founding=worldStore.founding(mode);savedFounding=founding}
        if(farmKey!=mode.name){saveFarm();saveCow();loadFarm(mode)}
        if(craft.mode==CraftWorld.Mode.EMPTY&&settlement==savedSettlement){settlement=worldStore.settlement();savedSettlement=settlement}
        preferredField=worldStore.region()
    }
    private val traces=RoomTraces(context)
    private var touchedAt=-100000L
    private var asleepFor=0f
    private var asleepNow=false
    private var lastActivity:HomeActivity?=null
    private var readFor=0f
    private var tracedBook=false
    private var traceBall:RoomItem?=null
    private var ballStillFor=0f
    private var lastBallRoll=0f
    private var traceNext=0L
    private var trace:RoomTrace?=null

    fun homeTap(x:Float,y:Float)=submit{
        val now=SystemClock.elapsedRealtime()
        if(visible&&homeSurface()&&!lockScreenActive()&&!asleepNow&&settings.homeTouch&&displayZone==HouseZone.GARDEN&&IslandCow.canRescue(cow)&&x>.60f){
            if(sandbox.hay>0){wildFeedRequested=true;ranchPlaying=true}
            schedule();return@submit
        }
        if(visible&&homeSurface()&&settings.homeTouch&&!lockScreenActive()&&!asleepNow&&
            now-touchedAt>1700L&&scene?.isResidentHit(x,y)==true){
            touchedAt=now
            surpriseAt=now; schedule()
        }
    }
    @Volatile var displayZone=HouseZone.LIVING
        private set
    private var elapsedHome=0f
    private var demoHome=false
    private var tappedZone:HouseZone?=null
    private var forcedBedside=false
    private var manualHomeActivity:HomeActivity?=null
    private var manualToysUntil=0L
    private var localPoint=RoomPoint(0f,6f)
    private val worldJourney=IslandJourney()
    private var returningFromGrove=false
    private val nav=IslandNavigation.Walker()
    private var navBlockedSeconds=0f
    private var cachedWanderBeat=Long.MIN_VALUE
    private var cachedWanderZone:HouseZone?=null
    private var cachedWander=RoomPoint(0f,6f)
    private var lastSurface:RoomPoint?=null
    private var boarOrigin:RoomPoint?=null
    private var boarSeconds=0f
    private var checkedBoarBeat=-1L
    private val actionEmoji=IslandActionEmoji()
    private var priorHomeActivity:HomeActivity?=null
    private var bedsideMix=0f
    private val sleepBlink=SleepBlink()
    private var restAmount=0f
    private val reactions=ResidentReactions()
    private var gardenStay=0f
    private var ballCelebrated=false
    private var ballStartRotations=emptyMap<Long,Float>()
    private var lastMood:ReactionIcon?=null
    private var zoneBlend=1f
    private var skyFrame=DaySky.at(12f)
    private var dayHour=12
    private var dayNumber=0
    fun startHomeDemo()=submit{
        demoFounding=null;forageDemo=false;forage=null;islandDemo=null;demonstration=null;director.select(Action.AUTO);home.reset();demoHome=true;tappedZone=null;forcedBedside=false;manualHomeActivity=null;manualToysUntil=0L
        elapsedHome=0f;priorHomeActivity=null;schedule()
    }
    fun showZone(zone:HouseZone,face:Boolean=false,activity:HomeActivity?=null)=submit{
        demoFounding=null;forageDemo=false;forage=null;islandDemo=null;demonstration=null;director.select(Action.AUTO);demoHome=false;tappedZone=zone;forcedBedside=face;manualHomeActivity=activity;manualToysUntil=0L;elapsedHome=0f
        priorHomeActivity=null;schedule()
    }
    private val roomPlay=RoomPlay(SystemClock.elapsedRealtime())
    private val gardenPlay=RoomPlay(42L).apply{
        val last=traces.latest(HouseZone.GARDEN)?.takeIf{it.kind==RoomTraceKind.BALL}
        replace(listOf(RoomItem(-104L,ToyKind.BALL,x=last?.x?:.34f,d=last?.d?:6.18f)))
    }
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
    fun surface(surface:Surface,w:Int,h:Int,viewport:WallpaperViewport?=null)=submit{
        if(scene==null){
            check(surface.isValid){"Surface unavailable"}
            initEgl(surface)
        }
        wallpaperViewport=viewport
        width=viewport?.width?:w;height=viewport?.height?:h
        tumble.surface(width,height,SystemClock.elapsedRealtime(),visible)
        schedule()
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
    fun manualCamera()=submit{autoCamera.manual();orbitPauseUntil=SystemClock.elapsedRealtime()+20000L;schedule()}
    fun model(g:Geometry?)=submit{geometry=g;scene?.upload(g);schedule()}
    fun settings(s:SceneSettings)=submit{
        if(s.camera!=settings.camera || s.modelScale!=settings.modelScale || s.modelX!=settings.modelX || s.modelY!=settings.modelY)autoCamera.manual()
        settings=s;habitatClock=clock();lightAt=0;schedule()
    }
    fun visible(v:Boolean)=submit{
        if(visible&&!v){persistSandbox();if(homeSurface())worldStore.saveProvisions(provisions);saveCow();giftStore.sample(SystemClock.elapsedRealtime(),false)}
        if(visible&&!v)residentStatusWriter?.flush(SystemClock.elapsedRealtime())
        visible=v
        if(!v){tumble.clear();autoCamera.pause();cinema.reset();islandOrbit.reset();surpriseAt=null}
        else if(homeSurface()){sandboxSaved=worldStore.sandbox();sandbox=sandboxSaved;provisions=worldStore.provisions();if(farmKey.isEmpty())loadFarm(CraftWorld.Mode.EMPTY)}
        lastFrame=0L;lockCheckAt=Long.MIN_VALUE;schedule()
    }
    fun rotation(quarterTurns:Int,wallVisible:Boolean)=submit{
        tumble.observe(quarterTurns,SystemClock.elapsedRealtime(),wallVisible);schedule()
    }
    fun physicalTurn(side:Int)=submit{
        val now=SystemClock.elapsedRealtime()
        tumble.physical(side,now,visible)
        schedule()
    }
    fun shakeSurprise(strong:Boolean=false)=submit{
        val now=SystemClock.elapsedRealtime()
        val previous=lastSurpriseAt
        if(visible&&homeSurface()&&scene!=null&&!lockScreenActive()&&(previous==null||now-previous>=4200L)){
            strongShake=strong;surpriseAt=now;lastSurpriseAt=now;schedule()
        }
    }
    fun action(a:Action)=submit{if(replayVignette!=null){replayVignette=null;vignette=null;sandboxDemo=null};demoFounding=null;forageDemo=false;forage=null;islandDemo=null;demonstration=null;tappedZone=null;forcedBedside=false;manualHomeActivity=null;manualToysUntil=0L;demoHome=false;priorHomeActivity=null;autoCamera.manual();director.select(a);if(a==Action.PLAY)roomPlay.request()else roomPlay.cancel();schedule()}
    fun roomTheme(theme:RoomTheme)=submit{selectedRoomTheme=theme;scene?.setRoomTheme(theme);schedule()}
    fun room(items:List<RoomItem>,prop:Geometry?)=submit{
        if(items!=layoutItems){layoutItems=items.toList();roomPlay.replace(layoutItems)}
        if(props!==prop){props=prop;scene?.uploadProp(prop)};schedule()
    }
    fun play(id:Long?=null)=submit{if(!lockScreenActive()){autoCamera.manual();manualToysUntil=SystemClock.elapsedRealtime()+18000L;roomPlay.request(id);schedule()}}
    fun tap()=submit{autoCamera.manual();director.tap(.5f,.45f);schedule()}
    fun tap(x:Float,y:Float)=submit{if(width>0&&height>0){autoCamera.manual();director.tap(wallpaperViewport?.touchX(x)?:x/width,wallpaperViewport?.touchY(y)?:y/height)};schedule()}
    fun point(x:Float,y:Float)=submit{if(width>0&&height>0){autoCamera.manual();director.point(wallpaperViewport?.touchX(x)?:x/width,wallpaperViewport?.touchY(y)?:y/height)}}
    private fun schedule(){
        handler.removeCallbacks(frame)
        if(visible&&scene!=null&&!closed&&width>0&&height>0)handler.post(frame)
    }
    private var residentStatusWriter:IslandResidentStatus.Store?=null
    private fun drawSandbox(sc:GpuScene,now:Long,dt:Float){
        val homeVisible=homeSurface()&&visible&&!lockScreen&&power?.isInteractive==true
        val demo=sandboxDemo!=null&&!homeSurface()
        val active=(homeVisible||demo)&&geometry!=null
        var state=if(homeSurface())sandbox else sandboxDemo?:IslandSandbox.start(12L)
        val priorState=state
        state=IslandSandbox.explore(state,(dt*1000).toLong(),active)
        val replay=replayVignette.takeIf{demo}
        val weather=when(replay?.weather){
            IslandVignettes.Weather.WET->IslandWeather.Kind.RAIN
            IslandVignettes.Weather.STORM->IslandWeather.Kind.STORM
            else->if(demo)IslandWeather.Kind.CLEAR else islandWeather
        }
        val rain=weather.wet
        val eventMinute=when(replay?.time){
            IslandVignettes.Time.DAWN->360;IslandVignettes.Time.DAY->780
            IslandVignettes.Time.DUSK->1080;IslandVignettes.Time.NIGHT->1320
            else->shownMinute
        }
        val scenery=IslandScenicTerrain.climate(dayNumber,if(demo)eventMinute else islandWorldMinute,weather)
        if(!active||leisure?.kind?.let{it.weatherCover!=rain||
            (it==IslandLeisure.Kind.TIDE&&!scenery.lowTide)||
            (it==IslandLeisure.Kind.RAIN_TRAIL&&!scenery.afterRain)}==true) {leisure=null;leisureSeconds=0f}
        if(!rain){rainPlayed=false;caveReplaySeconds=0f}
        else if(active&&displayZone==HouseZone.CAVE)caveReplaySeconds=(caveReplaySeconds-dt).coerceAtLeast(0f)
        if(weather!=IslandWeather.Kind.STORM||!active)stormBeganAt=0L
        else if(stormBeganAt==0L)stormBeganAt=now
        val stormPulse=(now-stormBeganAt).takeIf{stormBeganAt>0L&&it in 0..890}?.let{it/890f}
        if(leisure!=null){leisureSeconds+=dt;if(leisureSeconds>=requireNotNull(leisure).kind.duration){leisure=null;leisureSeconds=0f}}
        var packageArrived=false
        if(homeVisible){
            giftStore.sample(now,true)
            if(now>=nextGiftRead){ownedGifts=giftStore.read().gifts;nextGiftRead=now+1500L}
            val claimed=IslandSandbox.claimGifts(state,ownedGifts)
            if(claimed!=state){state=claimed;packageArrived=true}
        }else giftStore.sample(now,false)
        if(active&&rain){
            val center=lastSurface?:IslandSurface.origin(displayZone)
            val feet=RoomPoint(center.x+localPoint.x,center.d+localPoint.d)
            val onUsableDeck=state.bridgeReady&&IslandSurface.isSurface(displayZone)&&
                IslandNavigation.bridgeHeight(feet,true)>.035f
            val wear=state.wear.weather((dt*1000).toInt(),weather==IslandWeather.Kind.STORM,
                roofBuilt=state.houseStage>=3,bridgeBuilt=state.bridgeBuilt&&state.active!=IslandSandbox.Task.CROSS,
                bridgeOccupied=onUsableDeck)
            if(wear!=state.wear)state=state.copy(wear=wear)
        }
        if(encounter!=null&&now-encounterAt>=7500L)encounter=null
        if(now-resultAt>3300L){outcomeLine=null;unlockedBadge=null}
        if(active&&rain&&replay==null)encounter=null
        val showEncounter=encounter?.takeIf{active}
        if(active)vignetteDirector.tick(dt)
        vignette?.let {
            it.elapsed+=dt
            if(!active||displayZone!=it.event.zone||it.elapsed>=it.event.motion.seconds||
                (replay==null&&(rain!=it.underCover))||showEncounter!=null) {
                if(active&&homeVisible&&it.elapsed>=it.event.motion.seconds)IslandVignetteLog.record(context,it.event,dayNumber,shownMinute)
                vignette=null;nav.clear()
            }
        }
        if(!active||rain){boarOrigin=null;boarSeconds=0f}
        if(active&&replay==null&&!rain&&vignette==null&&state.active==null&&finishedTask!=IslandSandbox.Task.REST&&showEncounter==null&&state.count!=checkedBoarBeat){
            checkedBoarBeat=state.count
            if(boarOrigin==null&&IslandBoar.shouldStart(displayZone,state.count,state.seed,localPoint)){
                boarOrigin=localPoint;boarSeconds=0f
            }
        }
        if(active&&boarOrigin!=null){
            boarSeconds+=dt
            if(boarSeconds>=IslandBoar.DURATION+3f){boarOrigin=null;boarSeconds=0f}
        }
        val wildEvent=boarOrigin?.let{IslandBoar.frame(it,boarSeconds)}
        val recovering=wildEvent!=null&&boarSeconds>=IslandBoar.DURATION&&
            Math.floorMod(state.seed xor state.count,4L)==0L
        val seaDock=RoomPoint(-.40f,12.18f)
        val returning=active&&state.canLaunch&&displayZone==HouseZone.SEA&&localPoint.d>12.22f&&showEncounter==null&&
            ((state.active==null&&finishedTask?.needsBoat==true&&now-sandboxFinishedAt>=1350L)||(rain&&state.active?.needsBoat==true))
        var mealState=if(demo)previewProvisions else provisions
        val actorNear=geometry!=null
        val wasUnplanned=state.active==null
        if(active&&state.count==0L&&wasUnplanned&&sandboxBornAt<0L){
            sandboxBornAt=now
            if(homeVisible)worldStore.pinSandbox(state)
        }
        if(active&&replay==null&&!rain&&vignette==null&&leisure==null&&showEncounter==null&&wildEvent==null&&!returning&&
            wasUnplanned&&state.count>0&&vignetteBeat!=state.count&&
            now-sandboxFinishedAt>=1350L&&!mealState.hungry&&worldJourney.isSettled()){
            vignetteBeat=state.count
            vignette=vignetteDirector.start(displayZone,localPoint,IslandVignettes.trigger(finishedTask?:state.journal.lastOrNull()?.task),
                weather,shownMinute,state.seed,state.count)
        }
        if(active&&replay==null&&!rain&&vignette==null&&leisure==null&&showEncounter==null&&wildEvent==null&&!returning&&wasUnplanned&&
            now-sandboxFinishedAt>=1350L&&leisureAfterCount!=state.count&&!mealState.hungry){
            leisureAfterCount=state.count
            val scenicVisit=IslandScenicTerrain.visit(displayZone,localPoint,state.bridgeReady,scenery)
                .takeIf{state.count%3L==0L}
            leisure=scenicVisit?.let{IslandLeisure.Run(it.first,displayZone,localPoint,it.second,
                if(localPoint.x<it.second.x)1f else -1f)}
                ?:IslandLeisure.choose(displayZone,localPoint,state.seed,state.count,false,false,false)
        }
        val settling=state.count==0L&&wasUnplanned&&(sandboxBornAt<0L||now-sandboxBornAt<2400L)
        if(active&&replay==null&&!rain&&showEncounter==null&&wildEvent==null&&!returning&&leisure==null&&vignette==null&&!settling&&now-sandboxFinishedAt>=1350L){
            state=IslandSandbox.plan(state,dayNumber,hungry=mealState.hungry,wet=rain,preferFeed=wildFeedRequested)
            if(wasUnplanned&&state.active!=null){
                if(demo)sandboxDemo=state else {sandbox=state;persistSandbox();state=sandbox}
            }
        }
        val task=state.active
        val holding=returning||showEncounter!=null||(state.active==null&&finishedTask!=null&&now-sandboxFinishedAt<1350L)
        val restIndoors=state.houseStage>=3&&(!rain||!state.roofLeaks)&&state.site!=null&&settings.modelScale<=1.25f
        val dark=eventMinute<330||eventMinute>=1200
        val scheduledRest=task==IslandSandbox.Task.REST
        // Sleeping never diverts a boat before it has reached the dry coast.
        val offLand=displayZone==HouseZone.SEA&&!CrescentCoast.land(localPoint.x,localPoint.d)
        val caveBed=if(IslandCaveCamp.canApproach(returning,offLand)&&IslandCaveCamp.useBed(state,scheduledRest,rain,dark,restIndoors)&&
            active&&replay==null&&showEncounter==null&&wildEvent==null)IslandCaveCamp.bed else null
        if(caveBed!=null){
            if(leisure?.kind?.weatherCover==true){leisure=null;leisureSeconds=0f}
            vignette=null
        }
        val temporary=IslandShelter.temporary(state,settings.modelScale<=1.25f)
        val fallbackRestZone=state.site?.zone?:HouseZone.SEA
        val stormRest=if(restIndoors)null else IslandShelter.stormHighGround(weather,fallbackRestZone,state)
        val restZone=stormRest?.zone?:fallbackRestZone
        val restCenter=IslandSandbox.siteX(state)
        val restAim=if(stormRest!=null)stormRest.point
            else if(restIndoors)RoomPoint(restCenter,IslandCabin.REST_D)
            else if(temporary!=null)temporary.point
            else RoomPoint((restCenter-.12f).coerceIn(-.85f,.80f),7.55f)
        // A trip already aboard returns to the pier before starting a foot route to cover.
        // Keep an interrupted job intact and never spend its progress during the rain.
        val refuge=rainSession.update(weather,active&&rain&&replay==null&&!returning,
            displayZone,state,settings.modelScale<=1.25f)
        val houseNightShelter=rain&&dark&&restIndoors&&refuge?.cover==IslandShelter.Cover.ROOF
        if(houseNightShelter&&displayZone==restZone){
            if(leisure?.kind?.weatherCover==true){leisure=null;leisureSeconds=0f}
            vignette=null
        }
        val mayPlaySheltered=if(displayZone==HouseZone.CAVE)IslandLeisure.canReplayCave(caveReplaySeconds) else !rainPlayed
        if(active&&caveBed==null&&!houseNightShelter&&rain&&mayPlaySheltered&&leisure==null&&vignette==null&&showEncounter==null&&wildEvent==null&&refuge!=null&&displayZone==refuge.zone&&
            hypot(localPoint.x-refuge.point.x,localPoint.d-refuge.point.d)<.27f){
            leisure=IslandLeisure.choose(displayZone,localPoint,state.seed,state.count,true,weather==IslandWeather.Kind.STORM,true)
            if(displayZone==HouseZone.CAVE&&leisure!=null)caveReplaySeconds=IslandLeisure.CAVE_REPLAY_SECONDS
            else rainPlayed=leisure!=null
        }
        if(active&&caveBed==null&&!houseNightShelter&&rain&&refuge!=null&&leisure==null&&vignette==null&&showEncounter==null&&wildEvent==null&&
            displayZone==refuge.zone&&hypot(localPoint.x-refuge.point.x,localPoint.d-refuge.point.d)<.23f){
            vignette=vignetteDirector.start(displayZone,localPoint,IslandVignettes.trigger(finishedTask?:task),weather,eventMinute,state.seed,state.count,true,weatherOnly=true)
        }
        val play=leisure?.let{IslandLeisure.frame(it,leisureSeconds)}
        val vignetteFrame=vignette?.let(IslandVignettes::frame)
        var spot=if(returning)IslandSandbox.Spot(HouseZone.SEA,seaDock)
            else if(caveBed!=null)IslandSandbox.Spot(HouseZone.CAVE,caveBed)
            else if(vignetteFrame!=null)IslandSandbox.Spot(displayZone,vignetteFrame.point)
            else if(play!=null)IslandSandbox.Spot(requireNotNull(leisure).zone,play.point)
            else if(wildEvent!=null)IslandSandbox.Spot(HouseZone.FOREST,wildEvent.resident)
            else if(refuge!=null)IslandSandbox.Spot(refuge.zone,refuge.point)
            else if(replay!=null)IslandSandbox.Spot(displayZone,localPoint)
            else if(holding)IslandSandbox.Spot(displayZone,
            if(returning)seaDock else if(showEncounter==IslandProvisions.Event.BEES)RoomPoint((encounterPoint.x+.7f).coerceIn(-.7f,.7f),encounterPoint.d-.9f) else localPoint)
            else if(task==IslandSandbox.Task.REST)IslandSandbox.Spot(restZone,restAim) else IslandSandbox.target(state,false)
        // Reach the pier on land before the island resident can enter the coastal water.
        val unboarded=task?.needsBoat==true&&state.canLaunch&&!rain&&!holding&&
            (displayZone!=HouseZone.SEA||localPoint.d<12.00f)
        if(unboarded&&vignetteFrame==null&&play==null&&wildEvent==null&&refuge==null)spot=IslandSandbox.Spot(HouseZone.SEA,seaDock)
        if(stormPulse!=null&&refuge!=null&&play==null&&vignetteFrame==null)spot=IslandSandbox.Spot(displayZone,localPoint)
        var portal=if(lockScreen)IslandPortal.Route(spot)else
            IslandPortal.route(state.caveStage,displayZone,localPoint,spot,returningFromGrove)
        portal.transfer?.let { threshold ->
            returningFromGrove=portal.returning
            displayZone=threshold.zone;localPoint=threshold.point
            worldJourney.snap(displayZone,localPoint);lastSurface=IslandSurface.origin(displayZone)
            nav.clear();fieldTime=0f;houseGait=RoomGait();cinema.reset();footprints.clear()
            portal=IslandPortal.route(state.caveStage,displayZone,localPoint,spot,returningFromGrove)
        }
        returningFromGrove=portal.returning
        spot=portal.waypoint
        val before=displayZone
        val fenceVisible=cow.feedVisits>0||state.journal.any{it.task==IslandSandbox.Task.FEED_COW}||task==IslandSandbox.Task.FEED_COW
        val field=nav.terrain(state,if(fenceVisible)IslandCow.frame(cow).fence else null)
        if(active&&task==IslandSandbox.Task.WANDER&&!holding&&refuge==null&&wildEvent==null&&play==null&&vignetteFrame==null&&IslandSurface.isSurface(before)){
            if(cachedWanderBeat!=state.count||cachedWanderZone!=before){
                cachedWanderBeat=state.count;cachedWanderZone=before
                val world=IslandNavigation.world(before,localPoint)
                cachedWander=IslandNavigation.local(before,field.randomNearby(world,state.seed xor (state.count*972663749L)))
            }
            spot=IslandSandbox.Spot(before,cachedWander)
        }
        val goal=if(lockScreen)HouseZone.SEA else spot.zone
        val outdoors=IslandSurface.isSurface(before)&&IslandSurface.isSurface(goal)&&!lockScreen
        val oldCenter=lastSurface
        // Dynamic obstacles can cover the old position; recover to nearby dry ground before routing.
        // This is not a movement route and cannot be used to cross a water body.
        if(IslandSurface.isSurface(before)&&!lockScreen&&worldJourney.isSettled()){
            val current=IslandNavigation.world(before,localPoint)
            val boating=state.canLaunch&&before==HouseZone.SEA&&((task?.needsBoat==true&&!rain&&!unboarded)||returning)
            if(!field.safe(current,boating))field.standNear(current,boating)?.let{
                localPoint=IslandNavigation.local(before,it);worldJourney.snap(before,localPoint);nav.clear()
            }
        }
        val priorLocal=localPoint
        val sceneEntrance=if(before==goal)localPoint else RoomPoint(0f,5.68f)
        val surface=when {
            !outdoors -> worldJourney.snap(goal,sceneEntrance)
            else -> worldJourney.advance(field,before,goal,localPoint,dt)
        }
        val transferring=outdoors&&surface.moving
        val zone=if(transferring)before else goal
        localPoint=surface.actor
        lastSurface=surface.center
        if(zone!=displayZone){
            displayZone=zone;sandboxCrossBack=false;nav.clear()
            if(!outdoors){fieldTime=0f;houseGait=RoomGait();cinema.reset();footprints.clear()}
        }
        fieldTime+=dt
        if(active)sandboxWake+=dt
        val bridgeDetour=state.bridgeBuilt&&!state.bridgeReady&&
            (zone==HouseZone.RIVER||goal==HouseZone.RIVER)&&transferring
        val targetRaw=if(lockScreen)RoomPoint(0f,6.1f) else if(returning)seaDock else spot.point
        val boatPermission=state.canLaunch&&zone==HouseZone.SEA&&((task?.needsBoat==true&&!rain&&!unboarded)||returning)
        val safeMotion=IslandSurface.isSurface(zone)&&!lockScreen&&!transferring
        val target=if(safeMotion){
            val start=IslandNavigation.world(zone,localPoint)
            val goalPoint=IslandNavigation.world(zone,targetRaw)
            IslandNavigation.local(zone,nav.target(field,start,goalPoint,boatPermission))
        }else targetRaw
        val previous=priorLocal
        val dx=target.x-localPoint.x;val dz=target.d-localPoint.d
        val gap=hypot(dx,dz)
        val footing=if(outdoors)IslandFooting.atWorld(zone,RoomPoint(surface.center.x+localPoint.x,
            surface.center.d+localPoint.d),state.bridgeReady,weatherTransition.rain)
            else IslandFooting.at(zone,localPoint,state.bridgeReady,weatherTransition.rain)
        val slope=if(safeMotion)kotlin.math.abs(IslandTerrain.height(zone,target.x,target.d)-IslandTerrain.height(zone,localPoint.x,localPoint.d)) else 0f
        val strideSpeed=(if(vignetteFrame!=null)requireNotNull(vignette).event.motion.speed else if(play!=null)play.speed else if(refuge!=null&&weather==IslandWeather.Kind.STORM)2.22f else if(task==IslandSandbox.Task.CROSS)1.12f else if(showEncounter==IslandProvisions.Event.BEES||wildEvent?.phase==IslandBoar.Phase.RETREAT)2f else 1.42f)*footing.speed*(1f-slope*.55f).coerceAtLeast(.78f)
        val step=houseGait.step(localPoint,target,dt,strideSpeed)
        if(gap>.003f&&!lockScreen&&!transferring){
            val nextPoint=RoomPoint(localPoint.x+dx*step/gap,localPoint.d+dz*step/gap)
            if(!safeMotion||field.canStep(IslandNavigation.world(zone,localPoint),
                    IslandNavigation.world(zone,nextPoint),boatPermission))localPoint=nextPoint
        }
        val safeEnd=if(safeMotion)nav.resolved()?.let{IslandNavigation.local(zone,it)} else spot.point
        val arrived=!portal.interim&&!transferring&&zone==spot.zone&&safeEnd!=null&&
            hypot(safeEnd.x-spot.point.x,safeEnd.d-spot.point.d)<.57f&&hypot(localPoint.x-safeEnd.x,localPoint.d-safeEnd.d)<.105f
        val pathBlocked=surface.blocked||(safeMotion&&safeEnd==null)
        navBlockedSeconds=if(pathBlocked&&active)navBlockedSeconds+dt else 0f
        if(navBlockedSeconds>2.4f&&active&&task!=null&&refuge==null&&wildEvent==null&&vignetteFrame==null){
            // Journal an ordinary walking break rather than repeating an unreachable job forever.
            state=state.copy(active=IslandSandbox.Task.WANDER,elapsed=0)
            nav.clear();worldJourney.snap(before,priorLocal);navBlockedSeconds=0f
        }
        val doTask=active&&!unboarded&&!returning&&play==null&&vignetteFrame==null&&arrived&&task!=null&&showEncounter==null&&refuge==null&&wildEvent==null
        val sleeping=!pathBlocked&&((doTask&&task==IslandSandbox.Task.REST)||(recovering&&arrived)||
            (caveBed!=null&&arrived&&zone==HouseZone.CAVE)||(houseNightShelter&&arrived&&zone==restZone))
        val aboard=state.canLaunch&&zone==HouseZone.SEA&&((task?.needsBoat==true&&!unboarded&&(returning||!rain))||(holding&&finishedTask?.needsBoat==true))&&localPoint.d>=12.04f
        val action=when {lockScreen||pathBlocked->Action.IDLE;aboard->Action.IDLE;vignetteFrame?.moving==true&&gap>.01f->Action.WANDER;vignetteFrame!=null->Action.IDLE;(play?.beat==IslandLeisure.Beat.MOVE||(leisure?.kind==IslandLeisure.Kind.SHALLOWS&&play?.beat==IslandLeisure.Beat.SETTLE))&&gap>.017f->Action.WANDER;play!=null->Action.IDLE;!arrived->Action.WANDER;sleeping->Action.SLEEP;else->Action.IDLE}
        val spent=state.elapsed
        var base=Behavior.pose(fieldTime,10f,action)
        val gaitOrigin=if(outdoors&&oldCenter!=null)RoomPoint(
            priorLocal.x+oldCenter.x-surface.center.x,priorLocal.d+oldCenter.d-surface.center.d)else localPoint
        if(action==Action.WANDER)base=footing.pose(houseGait.pose(gaitOrigin,localPoint,dt,base.copy(roll=0f),
            strideLength=footing.strideLength),geometry?.rig?.hasFeet()==true)
        val trail=if(active&&!lockScreen){
            val worldFrom=RoomPoint(gaitOrigin.x+surface.center.x,gaitOrigin.d+surface.center.d)
            val worldTo=RoomPoint(localPoint.x+surface.center.x,localPoint.d+surface.center.d)
            footprints.update(dt,weatherTransition.rain,worldFrom,worldTo,base.stridePhase,
                walking=outdoors&&action==Action.WANDER&&geometry?.rig?.hasFeet()==true&&
                    !aboard&&((zone==HouseZone.SEA&&localPoint.d<12.54f)||footing==IslandFooting.MUD),
                terrainTone=if(zone==HouseZone.SEA)0x695343 else 0x42503c)
        }else { footprints.clear();emptyList() }
        if(stormPulse!=null&&refuge!=null){
            val rebound=sin(stormPulse*PI.toFloat())
            base=base.copy(jump=base.jump+.075f*rebound,roll=base.roll-.12f*rebound,gazePitch=-9f)
        }
        val shallowDip=if(!lockScreen&&zone==HouseZone.SEA&&localPoint.d>12.38f)play?.dip?:0f else 0f
        if(play!=null){
            val r=requireNotNull(leisure)
            val tilt=if(r.kind==IslandLeisure.Kind.THUNDER) -.16f else .05f*r.side
            base=base.copy(jump=base.jump+play.hop-.14f*shallowDip,gazePitch=if(r.kind in setOf(IslandLeisure.Kind.CRAB,IslandLeisure.Kind.RAIN,IslandLeisure.Kind.SHALLOWS))14f else -3f,
                roll=base.roll+tilt*sin(leisureSeconds*2.4f),gazeYaw=if(r.kind==IslandLeisure.Kind.CAMERA)0f else 12f*r.side)
        }
        if(leisure?.kind==IslandLeisure.Kind.CAVE_PLAY&&play?.beat==IslandLeisure.Beat.POSE){
            val beat=sin(leisureSeconds*9.6f)
            base=when(play.cue){
                "💎"->base.copy(gazePitch=-12f,gazeYaw=18f*requireNotNull(leisure).side,roll=.09f*beat)
                "💧"->base.copy(gazePitch=16f,roll=.07f*beat)
                else->base.copy(gazePitch=11f,roll=.14f*beat,squash=base.squash-.08f)
            }
        }
        val startled=surpriseAt?.let{(now-it)/840f}?.takeIf{it in 0f..1f}?:0f
        if(homeVisible&&!sleeping&&startled>0f){
            val pulse=sin(startled*PI.toFloat())
            base=base.copy(roll=base.roll+.13f*pulse,gazePitch=base.gazePitch-6f*pulse)
        }
        vignetteFrame?.let { f ->
            base=base.copy(gazeYaw=f.yaw,gazePitch=f.pitch,roll=base.roll+f.roll,
                jump=base.jump+f.hop,squash=base.squash-f.crouch)
        }
        if(doTask&&task in setOf(IslandSandbox.Task.FARM,IslandSandbox.Task.TILL_PLOT,
                IslandSandbox.Task.SOW_PLOT,IslandSandbox.Task.HARVEST_PLOT)){
            // Work from the path alongside the bed rather than facing the camera over the flowers.
            base=base.copy(yaw=-PI.toFloat()*.5f,gazePitch=16f)
        }
        val logCarry=active&&vignetteFrame==null&&task==IslandSandbox.Task.HAUL_LOGS&&spent>=1800L&&refuge==null&&play==null&&wildEvent==null
        val motion=if(vignetteFrame!=null&&(vignetteFrame.hand>.01f||vignetteFrame.crouch>.01f))
            ActivityPose(vignetteFrame.hand,0f,0f,0f,vignetteFrame.hand,0f,0f,null,geometry?.rig?.hasHands()!=true,
                vignetteCrouch=vignetteFrame.crouch/.14f,vignetteCheer=vignette?.event?.motion==IslandVignettes.Motion.CELEBRATE)
        else if(logCarry)ActivityPose(1f,0f,0f,0f,0f,0f,0f,null,geometry?.rig?.hasHands()!=true,carryLogs=true)
        else if(doTask)when(task){
            IslandSandbox.Task.CHOP,IslandSandbox.Task.GATHER_BAMBOO->{
                val cut=IslandChopMotion.at(spent)
                base=base.copy(yaw=if(task==IslandSandbox.Task.GATHER_BAMBOO)1.57f else -.22f,gazePitch=8f)
                ActivityPose(1f,0f,0f,0f,0f,0f,0f,null,geometry?.rig==null,chop=cut)
            }
            IslandSandbox.Task.FISH,IslandSandbox.Task.BOAT_FISH->{
                val f=IslandFishing.frame(spent,task.ms)
                base=base.copy(yaw=-.52f,gazePitch=10f-f.rodPull*15f,roll=-.06f*f.rodPull)
                ActivityPose(1f,0f,0f,0f,f.rodPull,0f,0f,null,geometry?.rig?.hasHands()!=true)
            }
            IslandSandbox.Task.EAT->IslandPlanner.movement(IslandLife.Phase.EAT,spent/1000f,geometry?.rig!=null)
            IslandSandbox.Task.FARM,IslandSandbox.Task.SOW_PLOT->IslandPlanner.movement(IslandLife.Phase.WATER,spent/1000f,geometry?.rig!=null)
            IslandSandbox.Task.BRANCH,IslandSandbox.Task.STONE,IslandSandbox.Task.FORAGE,IslandSandbox.Task.DRIFTWOOD,IslandSandbox.Task.FIBER,IslandSandbox.Task.PEBBLES,IslandSandbox.Task.GATHER_LEAVES,IslandSandbox.Task.GATHER_CRAB,IslandSandbox.Task.GATHER_BIRD,IslandSandbox.Task.TILL_PLOT,IslandSandbox.Task.HARVEST_PLOT,IslandSandbox.Task.GATHER_CLAY,IslandSandbox.Task.GATHER_GRASS->
                WorldAct.motion(CraftWorld.start(CraftWorld.Mode.EMPTY).copy(act=CraftWorld.Act.FORAGE,elapsed=spent),geometry?.rig!=null)
            IslandSandbox.Task.MAKE_AXE,IslandSandbox.Task.TOY,IslandSandbox.Task.FOUNDATION,IslandSandbox.Task.WALLS,IslandSandbox.Task.ROOF,
            IslandSandbox.Task.BRIDGE_DECK,IslandSandbox.Task.BRIDGE_RAILS,IslandSandbox.Task.LEAF_SHELTER,IslandSandbox.Task.HUT_UPGRADE,
            IslandSandbox.Task.CLEAR_LAND,IslandSandbox.Task.PLANT,IslandSandbox.Task.CAVE_DIG,IslandSandbox.Task.BUILD_DOCK,IslandSandbox.Task.BUILD_BOAT,
            IslandSandbox.Task.FIRST_FIRE,IslandSandbox.Task.MAKE_KNIFE,IslandSandbox.Task.MAKE_BOW,IslandSandbox.Task.COOK_GAME,IslandSandbox.Task.COOK_FISH,
            IslandSandbox.Task.SAW_PLANKS,IslandSandbox.Task.CUT_STAKES,IslandSandbox.Task.BUILD_LEAN_TO,
            IslandSandbox.Task.FRAME_HUT,IslandSandbox.Task.DRY_LEAVES,IslandSandbox.Task.SPLIT_STONE,IslandSandbox.Task.BUILD_HEARTH,IslandSandbox.Task.BUILD_STOVE,IslandSandbox.Task.DRY_HAY->
                WorldAct.motion(CraftWorld.start(CraftWorld.Mode.EMPTY).copy(act=CraftWorld.Act.BUILD,elapsed=spent),geometry?.rig!=null)
            IslandSandbox.Task.SURVEY,IslandSandbox.Task.LOOK_BIRDS,IslandSandbox.Task.CROSS,
            IslandSandbox.Task.EXPLORE_FARBANK,IslandSandbox.Task.EXPLORE_GROVE,IslandSandbox.Task.EXPLORE_SEA_CAVE->{
                base=base.copy(gazeYaw=19f*sin(spent/560f),gazePitch=if(task==IslandSandbox.Task.SURVEY)12f else -8f,roll=.055f)
                null
            }
            else->null
        }else null
        // Promote legacy saves from real journal entries without inventing progress.
        val savedVisits=state.journal.count{it.task==IslandSandbox.Task.FEED_COW}.coerceAtMost(IslandCow.MAX_VISITS)
        if(homeVisible&&cow.feedVisits==0&&savedVisits>0){cow=cow.copy(feedVisits=savedVisits);saveCow()}
        val ranchReady=cow.feedVisits>0||savedVisits>0
        val cowFrame=if(ranchReady||task==IslandSandbox.Task.FEED_COW)IslandCow.frame(cow)else null
        if(homeVisible&&zone==HouseZone.GARDEN&&cowFrame!=null&&!rain){
            val previousCow=cow
            cow=IslandCow.advance(cow,(dt*1000).toLong(),true,offerFeed=doTask&&task==IslandSandbox.Task.FEED_COW&&state.hay>0&&spent>=850L)
            if(cow.phase!=previousCow.phase||now>=cowSaveAt){saveCow();cowSaveAt=now+5000L}

        }
        val dtMs=(dt*1000).toLong()
        val intensity=when {
            sleeping -> IslandProvisions.Intensity.REST
            showEncounter==IslandProvisions.Event.BEES||wildEvent?.phase==IslandBoar.Phase.RETREAT -> IslandProvisions.Intensity.PLAY
            task in listOf(IslandSandbox.Task.CHOP,IslandSandbox.Task.CAVE_DIG,IslandSandbox.Task.CLEAR_LAND,IslandSandbox.Task.BUILD_BOAT) ->
                IslandProvisions.Intensity.HEAVY
            task==IslandSandbox.Task.WANDER -> IslandProvisions.Intensity.PLAY
            else -> IslandProvisions.Intensity.LIGHT
        }
        mealState=IslandProvisions.tick(mealState,dtMs,active,intensity,settings.personality==ResidentPersonality.OUTDOOR)
        val next=IslandSandbox.advance(state,dtMs,active&&(!rain||replay!=null)&&showEncounter==null&&refuge==null&&wildEvent==null&&vignetteFrame==null,arrived&&!unboarded&&!returning,false,dayNumber,shownMinute,wet=rain)
        val finished=next.count!=state.count
        if(finished){
            if(task==IslandSandbox.Task.FEED_COW){
                wildFeedRequested=false
                if(next.hay<state.hay){cow=IslandCow.journeyFeed(cow);saveCow()}
            }
            sandboxFinishedAt=now; finishedTask=task
            val provisionAction=when(task){
                IslandSandbox.Task.EAT->IslandProvisions.Action.MEAL
                IslandSandbox.Task.FORAGE,IslandSandbox.Task.HARVEST_PLOT->IslandProvisions.Action.FORAGE
                IslandSandbox.Task.FISH,IslandSandbox.Task.BOAT_FISH->IslandProvisions.Action.FISH
                IslandSandbox.Task.READ_NEWS->IslandProvisions.Action.DRIFT
                IslandSandbox.Task.WANDER->IslandProvisions.Action.EXPLORE
                IslandSandbox.Task.REST->IslandProvisions.Action.REST
                else->IslandProvisions.Action.WORK
            }
            val place=when(zone){HouseZone.FOREST->IslandProvisions.Place.WOODS;HouseZone.SEA->IslandProvisions.Place.BEACH;else->IslandProvisions.Place.OTHER}
            val rolled=IslandProvisions.onBoundary(mealState.copy(fire=next.hearth,knife=next.knife),provisionAction,rain,
                state.seed xor (state.count*6364136223846793005L),place)
            mealState=rolled.state
            rolled.event?.let{encounter=it;encounterAt=now;encounterPoint=localPoint}
            resultAt=now
            outcomeLine=when(task){
                IslandSandbox.Task.TILL_PLOT -> "土を耕した。種をまけるね。"
                IslandSandbox.Task.SOW_PLOT -> "種をまいた。大きくなあれ。"
                IslandSandbox.Task.HARVEST_PLOT -> "収穫できた！ またここを使おう。"
                IslandSandbox.Task.BUILD_HEARTH -> "拾った石を並べて炉を作った。"
                IslandSandbox.Task.BUILD_STOVE -> "粘土で隙間を塞いだ。かまどの完成！"
                IslandSandbox.Task.DRY_HAY -> "干し草が乾いた。牛に持っていこう。"
                IslandSandbox.Task.FEED_COW -> "干し草を餌箱に入れた。"
                IslandSandbox.Task.FIRST_FIRE -> if(next.hearth)"火がついた！" else "湿ってつかない。乾かしてから試そう。"
                IslandSandbox.Task.MAKE_KNIFE -> "石の刃ができた。"
                IslandSandbox.Task.FISH,IslandSandbox.Task.BOAT_FISH -> rolled.line ?: if(!next.hearth)"魚は持ち帰ろう。" else "魚が釣れた。"
                IslandSandbox.Task.COOK_GAME -> if(state.rawCrab>0)"カニを調理した。" else "鳥の食材を調理した。"
                IslandSandbox.Task.GATHER_CRAB -> "カニを持ち帰ろう。"
                IslandSandbox.Task.GATHER_BIRD -> "鳥の食材を持ち帰ろう。"
                IslandSandbox.Task.MAKE_BOW -> "島の弓ができた。"
                IslandSandbox.Task.COOK_FISH -> if(next.knife)"下ごしらえして、魚の汁物に。" else "火で魚を焼こう。"
                IslandSandbox.Task.HAUL_LOGS -> "丸太を資材置き場に運んだ。"
                IslandSandbox.Task.SAW_PLANKS -> "板材ができた。"
                IslandSandbox.Task.GATHER_BAMBOO -> "竹を切った。支柱や屋根の補修に使えそう。"
                IslandSandbox.Task.CUT_STAKES -> if(state.bamboo>next.bamboo)"竹で支柱を作った。" else "柱にする木を削った。"
                IslandSandbox.Task.FRAME_HUT -> "小屋の骨組みが立った。"
                IslandSandbox.Task.BUILD_LEAN_TO -> "木のあばら家ができた。"
                IslandSandbox.Task.DRY_LEAVES -> "寝床に使う葉を乾かした。"
                IslandSandbox.Task.LEAF_SHELTER -> "葉っぱの雨よけができた。"
                IslandSandbox.Task.CAVE_DIG -> if(next.caveStage>=IslandPortal.OPEN_STAGE)"風が通る。向こうに出口がある！" else "洞窟に作業場所ができた。"
                IslandSandbox.Task.HUT_UPGRADE -> "小屋を広げられた！"
                IslandSandbox.Task.BUILD_DOCK -> "船をつなげる場所ができた。"
                IslandSandbox.Task.BUILD_BOAT -> "舟ができた。今度は沖で釣ろう。"
                IslandSandbox.Task.EXPLORE_SEA_CAVE -> "入り江から海食洞の入口を見つけた。"
                IslandSandbox.Task.DRIFTWOOD -> "流木を拾った。板に使えそう。"
                IslandSandbox.Task.REPAIR_HUT -> "屋根を直した。これで雨の日も寝られる。"
                IslandSandbox.Task.REPAIR_BRIDGE -> "傷んだ板を交換。橋をまた渡れる。"
                IslandSandbox.Task.MEND_AXE -> "石で斧を研ぎ直した。"
                IslandSandbox.Task.DETOUR -> "今日は橋を渡らず、山道へ。"
                IslandSandbox.Task.CHOP -> if(!state.wear.axeDull&&next.wear.axeDull)"斧の刃が鈍った。石で研ごう。" else rolled.line
                IslandSandbox.Task.READ_NEWS -> null
                else -> rolled.line
            }
        }
        if(demo)previewProvisions=mealState
        else if(homeVisible){
            provisions=mealState
            if(finished||now>=provisionsSaveAt){worldStore.saveProvisions(provisions);provisionsSaveAt=now+6000L}
        }
        if(next!=priorState){
            if(demo)sandboxDemo=next
            else {
                sandbox=next
                if(packageArrived||finished||now>=islandSaveAt){persistSandbox();islandSaveAt=now+3500L}
            }
        }
        asleepNow=sleeping
        val targetRest=if(sleeping)1f else 0f
        restAmount+=(targetRest-restAmount).coerceIn(-dt*2.6f,dt*1.9f)
        if(lockScreen)restAmount=0f
        val blink=if(sc.canCloseEyes())sleepBlink.advance(sleeping&&restAmount>=.60f,dt)else 0f
        bedsideMix=BedsideCamera.advance(bedsideMix,sleeping&&!lockScreen&&sc.canCloseEyes(),dt)
        val actor=if(lockScreen)RoomPoint(0f,6.1f)else localPoint
        val frame=RoomFrame(actor,emptyList(),null,action,base,fieldTime)
        val insideSleep=(sleeping||restAmount>.01f)&&!recovering&&restIndoors&&zone==restZone&&actor.d in 9.06f..10.00f&&kotlin.math.abs(actor.x-restCenter)<.25f
        val onMat=(sleeping||restAmount>.01f)&&!insideSleep&&state.leanTo&&state.dryLeaves>0&&
            temporary?.let{zone==it.zone&&hypot(actor.x-it.point.x,actor.d-it.point.d)<.22f}==true
        val fishingNow=task in setOf(IslandSandbox.Task.FISH,IslandSandbox.Task.BOAT_FISH)&&doTask
        val fishingHeld=holding&&finishedTask in setOf(IslandSandbox.Task.FISH,IslandSandbox.Task.BOAT_FISH)&&!returning
        val fishingVisual=when {
            fishingNow&&task!=null->IslandFishing.frame(spent,task.ms)
            fishingHeld&&finishedTask!=null->IslandFishing.frame(finishedTask!!.ms,finishedTask!!.ms,showEncounter==IslandProvisions.Event.BIG_FISH)
            else->null
        }
        val crossing=task in setOf(IslandSandbox.Task.CROSS,IslandSandbox.Task.EXPLORE_FARBANK)&&zone==HouseZone.RIVER
        val farSea=task in setOf(IslandSandbox.Task.READ_NEWS,IslandSandbox.Task.BUILD_BOAT,IslandSandbox.Task.BUILD_DOCK,IslandSandbox.Task.BOAT_FISH,IslandSandbox.Task.EXPLORE_SEA_CAVE)&&zone==HouseZone.SEA
        val camera=if(crossing||farSea)settings.camera.copy(yaw=settings.camera.yaw-if(crossing)5f else 0f,zoom=settings.camera.zoom*.78f,panX=(settings.camera.panX-if(crossing).20f else .06f).coerceAtLeast(-.45f))else settings.camera
        val orbitAllowed=!lockScreen&&outdoors&&actorNear&&!sleeping&&restAmount<.01f&&
            settings.autoCamera&&settings.homeCamera==HomeCamera.FOLLOW&&now>=orbitPauseUntil&&
            refuge==null&&leisure?.kind!=IslandLeisure.Kind.CAMERA
        val atSummit=!transferring&&zone==HouseZone.MOUNTAIN&&
            hypot(actor.x-IslandTerrain.summit.x,actor.d-IslandTerrain.summit.d)<.72f
        val orbitIntent=when{
            aboard -> IslandOrbit.Intent.BOAT
            atSummit -> IslandOrbit.Intent.SUMMIT
            action==Action.WANDER&&!pathBlocked -> IslandOrbit.Intent.TRAVEL
            doTask||holding -> IslandOrbit.Intent.WORK
            else -> IslandOrbit.Intent.OBSERVE
        }
        val orbitHeading=when(orbitIntent){
            IslandOrbit.Intent.SUMMIT,IslandOrbit.Intent.BOAT -> IslandOrbit.lookToward(
                RoomPoint(surface.center.x+actor.x,surface.center.d+actor.d),
                IslandNavigation.world(HouseZone.SEA,RoomPoint(-.40f,15.90f)),houseGait.heading)
            IslandOrbit.Intent.TRAVEL -> houseGait.heading
            else -> base.yaw
        }
        val orbitShot=islandOrbit.advanceShot(dt,orbitAllowed,orbitIntent,orbitHeading,camera.yaw*.017453293f)
        val plainFraming=cinema.advance(dt,camera,actor,zone,CinematicCamera.intent(action,doTask,sleeping,finished),!lockScreen&&actorNear&&settings.autoCamera&&settings.homeCamera==HomeCamera.FOLLOW,motion=if(fishingVisual!=null).17f else if(holding||doTask).43f else .68f).copy(islandOrbit=orbitShot)
        val framing=if(leisure?.kind==IslandLeisure.Kind.CAMERA){
            val push=((leisureSeconds-.9f)/1.05f).coerceIn(0f,1f)*((3.9f-leisureSeconds)/.7f).coerceIn(0f,1f)
            plainFraming.copy(faceMix=maxOf(plainFraming.faceMix,.64f*push))
        }else plainFraming
        val stormCue=if(stormPulse!=null&&refuge!=null)SpeechCue("⚡",.90f)else null
        val discoverCue=when {
            homeVisible&&now>=resultAt&&now-resultAt<1450L&&finishedTask==IslandSandbox.Task.EXPLORE_FARBANK->SpeechCue("🌸🐦",.91f)
            homeVisible&&now>=resultAt&&now-resultAt<1450L&&finishedTask==IslandSandbox.Task.EXPLORE_GROVE->SpeechCue("🌿✨",.91f)
            homeVisible&&now>=resultAt&&now-resultAt<1450L&&finishedTask==IslandSandbox.Task.CAVE_DIG&&state.caveStage==IslandPortal.OPEN_STAGE->SpeechCue("⛏️✨",.91f)
            else->null
        }
        val playCue=play?.cue?.let{SpeechCue(it,.88f)}
        val touchedCue=if(now-touchedAt in 0L..990L)SpeechCue("♥",.88f)else null
        val reacting=if(finished&&task !in setOf(IslandSandbox.Task.REST,IslandSandbox.Task.WANDER))ReactionIcon.SPARKLE else null
        val reaction=reactions.sample(now,reacting,sleepingUnsupported=sleeping&&settings.sleepDetails,suppressed=(!homeVisible&&!demo)||lockScreen)
        val saving=homeVisible&&power?.isPowerSaveMode==true
        val eventSky=if(replay!=null)DaySky.at(eventMinute/60f) else skyFrame
        val sky=weatherTransition.advance(islandPower.advance(eventSky,saving,settings.powerDusk,dt),weather,dt)
        val ambient=(if(zone==HouseZone.CAVE).68f else light)*(1f-.16f*weatherTransition.rain)
        val uiState=if(finished)next else state
        if(homeVisible&&active){
            val worldPoint=RoomPoint(surface.center.x+actor.x,surface.center.d+actor.d)
            val onDeck=outdoors&&IslandNavigation.bridgeHeight(worldPoint,state.bridgeReady)>.035f
            val place=if(onDeck)HouseZone.RIVER else zone
            val picture=IslandResidentStatus.picture(task,moving=!arrived||transferring,
                working=doTask&&!finished,crossing=onDeck&&(transferring||action==Action.WANDER||task==IslandSandbox.Task.CROSS),
                sleeping=sleeping,sheltering=refuge!=null,playing=play!=null||vignetteFrame!=null,
                encounter=wildEvent!=null||showEncounter!=null)
            val destination=if(picture.phase==IslandResidentStatus.Phase.MOVING)spot.zone else null
            IslandSurface.observe(uiState,place,destination)
            val writer=residentStatusWriter?:IslandResidentStatus.Store(context).also{residentStatusWriter=it}
            writer.observe(IslandResidentStatus.Snapshot(uiState.seed,place,picture.phase,picture.task,destination,
                pasture=fenceVisible&&IslandResidentStatus.isPasture(place,worldPoint,doTask&&task==IslandSandbox.Task.FEED_COW)),now)
        }
        val emojiMode=when {
            !homeVisible||!active||lockScreen -> IslandActionEmoji.Mode.OFF
            sleeping -> IslandActionEmoji.Mode.SLEEP
            bridgeDetour -> IslandActionEmoji.Mode.DETOUR
            refuge!=null -> IslandActionEmoji.Mode.SHELTER
            finished -> IslandActionEmoji.Mode.SUCCESS
            returning -> IslandActionEmoji.Mode.RETURN
            doTask -> IslandActionEmoji.Mode.WORK
            !arrived&&task!=null -> IslandActionEmoji.Mode.TRAVEL
            else -> IslandActionEmoji.Mode.OFF
        }
        val emojiPlace=if(emojiMode==IslandActionEmoji.Mode.TRAVEL&&!arrived)spot.zone else zone
        val emoji=actionEmoji.sample(now,task,emojiMode,emojiPlace)
        val wildCue=if(homeVisible&&wildEvent!=null&&boarSeconds<IslandBoar.DURATION)SpeechCue(when(wildEvent.phase){
            IslandBoar.Phase.RUSTLE->"🐗❗"
            IslandBoar.Phase.RETREAT->"💨"
            IslandBoar.Phase.PEEK->"👀"
            IslandBoar.Phase.CLEAR->"🍃"
        },.80f) else null
        val discoveredBirds=if(!lockScreen&&zone==HouseZone.RIVER&&finishedTask==IslandSandbox.Task.EXPLORE_FARBANK&&now-resultAt in 0L..1800L){
            val t=(now-resultAt)/1800f
            listOf(IslandWildlife.Animal("wild_sparrow",actor.x+.54f+t*.88f,actor.d+.43f+t*.73f,
                .28f+t*1.83f,.80f,40f,.65f+.35f*kotlin.math.abs(sin(t*27f))))
        }else emptyList()
        sc.setHabitat(zone,settings.houseStyle,true,uiState.bridgeBuilt,sandboxWorld=true,caveStage=uiState.caveStage,
            surfaceCenter=surface.center,cabinZone=uiState.site?.zone,cabinX=uiState.site?.let{IslandSandbox.siteX(uiState)})
        sc.setScenery(scenery.lowTide,scenery.afterRain)
        sc.draw(width,height,base,settings,if(dark&&zone!=HouseZone.CAVE)maxOf(.50f,ambient) else ambient,fieldTime,action,frame,
            tumble=tumble.at(now,subtle=lockScreen),lockScreen=lockScreen,autoFraming=framing,bedside=bedsideMix,activity=motion,
            viewport=wallpaperViewport,reclined=sleeping||restAmount>.01f,restAmount=restAmount,reaction=reaction,blink=blink,
            speechCue=if(replay!=null)vignetteFrame?.emoji?.let{SpeechCue(it,.91f)} else if(homeVisible&&!lockScreen)stormCue?:discoverCue?:playCue?:wildCue?:touchedCue?:vignetteFrame?.emoji?.let{SpeechCue(it,.91f)}?:emoji else null,campRest=sleeping||restAmount>.01f,skyFrame=sky,fieldTime=fieldTime,
            wetness=if(zone==HouseZone.CAVE)0f else weatherTransition.rain,cowFrame=cowFrame,windChime=IslandGifts.Gift.LANTERN in ownedGifts,
            ballGift=IslandGifts.Gift.BALL in ownedGifts,sandbox=uiState,sandboxWork=doTask&&!finished,
            rainShelter=rain&&refuge!=null&&zone==refuge.zone&&hypot(actor.x-refuge.point.x,actor.d-refuge.point.d)<.25f,
            islandRainPlay=if(leisure?.kind==IslandLeisure.Kind.RAIN)leisureSeconds else -1f,islandShallowDip=shallowDip,
            islandTorch=homeVisible&&dark&&!saving&&!rain&&!sleeping&&!aboard&&!logCarry&&action==Action.WANDER&&(state.hearth||state.stove),
            aboard=aboard,islandInsideSleep=insideSleep,islandMatSleep=onMat,fishingVisual=fishingVisual,islandEncounter=showEncounter,encounterSeconds=(now-encounterAt).coerceAtLeast(0L)/1000f,
            wildAnimals=if(lockScreen||transferring)emptyList() else IslandWildlife.frame(zone,fieldTime,eventMinute,state.seed,rain).filter{play?.crab==null||it.key!="wild_crab"}+listOfNotNull(wildEvent?.animal,play?.crab,vignetteFrame?.prop?.let{it.copy(y=it.y+IslandTerrain.height(zone,it.x,it.d))})+discoveredBirds+(if(leisure?.kind==IslandLeisure.Kind.MEADOW)IslandScenicTerrain.birds(leisureSeconds) else emptyList()),islandFootprints=trail)
        check(eglSwapBuffers(display,eglSurface)){"EGL swap failed"}
        if(visible&&!closed)handler.postDelayed(frameCallback(),(IslandPower.frameDelayMs(saving,33L)-(SystemClock.elapsedRealtime()-now)).coerceAtLeast(5L))
    }
    private fun frameCallback()=frame
    private fun draw(){
        if(!visible||closed)return
        val sc=scene?:return
        val now=SystemClock.elapsedRealtime()
        try{
            if(now>=lockCheckAt){
                lockScreen=lockScreenActive();lockCheckAt=now+100L
            }
            if(lightAt==0L||now-lightAt>=500L){
                val reading=habitatClock.at(System.currentTimeMillis())
                val worldReading=HabitatClock(firstAnchor,1).at(System.currentTimeMillis())
                shownMinute=reading.minute;islandWorldMinute=worldReading.minute;islandWeather=IslandWeather.at(worldReading.day,worldReading.minute)
                dayHour=reading.minute/60;dayNumber=worldReading.day
                val h=reading.minute/60f
                skyFrame=DaySky.at(h)
                light=.42f+.58f*sin(((h-5.5f)/15f).coerceIn(0f,1f)*PI.toFloat()).coerceAtLeast(0f)
                lightAt=now
            }
            val dt=if(lastFrame==0L)0f else (now-lastFrame)/1000f
            lastFrame=now
            drawSandbox(sc,now,dt.coerceIn(0f,.12f))
        }catch(e:Exception){fail(e)}
    }
    private fun destroyEgl(){
        handler.removeCallbacks(frame)
        lastFrame=0L
        surpriseAt=null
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
        handler.post{try{persistSandbox();if(homeSurface())worldStore.saveProvisions(provisions);saveCow();giftStore.sample(SystemClock.elapsedRealtime(),false);destroyEgl();geometry=null;props=null}finally{thread.quitSafely()}}
    }
}
