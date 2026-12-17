package io.github.capengineer.vrmhabitat

import android.content.Context
import java.util.Calendar

enum class HomeCamera { FOLLOW, HIGH, MANUAL }
enum class MaterialStyle { TOON, MATTE, GLOSS, FLAT }
data class SceneSettings(val timeSync:Boolean=true,val style:MaterialStyle=MaterialStyle.TOON,
    val modelScale:Float=1f,val modelX:Float=0f,val modelY:Float=0f,val camera:CameraFraming=CameraFraming.lockScreenSafe,
    val autoCamera:Boolean=true, val homeCamera:HomeCamera=HomeCamera.FOLLOW,
    val houseStyle:HouseStyle=HouseStyle.entries.first(), val personality:ResidentPersonality=ResidentPersonality.BALANCED,
    val homeTouch:Boolean=true,val sleepDetails:Boolean=true,val homeSpeech:Boolean=true, val clockRate:Int=1, val clockAnchor:Long=0L, val clockOrigin:Int=420,
    val worldLook:WorldLook=WorldLook.ORIGINAL,val powerDusk:Boolean=false,val targetPlay:Boolean=false){
    fun layout()=ModelLayout(modelScale,modelX,modelY,.82f)
    fun light():Float {
        if(!timeSync)return 1f
        val h=Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when(h){in 0..5,in 20..23->.42f;in 6..8,in 17..19->.75f;else->1f}
    }
}
object SceneStore {
    private fun prefs(c:Context)=c.getSharedPreferences("scene",Context.MODE_PRIVATE)
    fun read(c:Context):SceneSettings {
        val p=prefs(c)
        val savedCamera=CameraFraming.clamped(p.getFloat("cameraX",0f),p.getFloat("cameraY",0f),p.getFloat("cameraYaw",0f),p.getFloat("cameraPitch",0f),p.getFloat("cameraZoom",1f))
        return SceneSettings(
            p.getBoolean("time",true),
            runCatching{MaterialStyle.valueOf(p.getString("style","TOON")!!)}.getOrDefault(MaterialStyle.TOON),
            ModelLayout.safe(p.getFloat("modelScale",1f),.5f,1.8f,1f),
            ModelLayout.safe(p.getFloat("modelX",0f),-.20f,.20f,0f),
            ModelLayout.safe(p.getFloat("modelY",0f),-.15f,.15f,0f),
            CameraFraming.initial(savedCamera,p.getBoolean("cameraExplicit",false)),
            p.getBoolean("autoCamera",p.all.isEmpty()),
            runCatching{HomeCamera.valueOf(p.getString("homeCamera", "FOLLOW")!!)}.getOrDefault(HomeCamera.FOLLOW),
            runCatching{HouseStyle.valueOf(p.getString("houseStyle", "")!!)}.getOrElse{HouseStyle.entries.first()},
            runCatching{ResidentPersonality.valueOf(p.getString("personality", "")!!)}.getOrDefault(ResidentPersonality.BALANCED),
            p.getBoolean("homeTouch",true),p.getBoolean("sleepDetails",true),p.getBoolean("homeSpeech",true),
            p.getInt("clockRate",1).takeIf{it in HabitatClock.normalRates}?:1,p.getLong("clockAnchor",0L),p.getInt("clockOrigin",420),WorldLook.from(p.getString(WorldLook.preferenceKey,null)),p.getBoolean("power_dusk",false),p.getBoolean("target_play",false))
    }
    fun write(c:Context,s:SceneSettings){
        prefs(c).edit().putBoolean("time",s.timeSync).putString("style",s.style.name).putBoolean("autoCamera",s.autoCamera)
            .putString("homeCamera",s.homeCamera.name).putString("houseStyle",s.houseStyle.name).putString("personality",s.personality.name)
            .putBoolean("homeTouch",s.homeTouch).putBoolean("sleepDetails",s.sleepDetails).putBoolean("homeSpeech",s.homeSpeech)
            .putInt("clockRate",s.clockRate).putLong("clockAnchor",s.clockAnchor).putInt("clockOrigin",s.clockOrigin)
            .putBoolean("power_dusk",s.powerDusk).putBoolean("target_play",s.targetPlay).putString(WorldLook.preferenceKey,s.worldLook.name).putFloat("modelScale",s.modelScale).putFloat("modelX",s.modelX).putFloat("modelY",s.modelY)
            .putBoolean("cameraExplicit",true).putFloat("cameraX",s.camera.panX).putFloat("cameraY",s.camera.panY)
            .putFloat("cameraYaw",s.camera.yaw).putFloat("cameraPitch",s.camera.pitch).putFloat("cameraZoom",s.camera.zoom).apply()
    }
}
