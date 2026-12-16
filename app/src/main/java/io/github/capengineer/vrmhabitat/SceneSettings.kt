package io.github.capengineer.vrmhabitat

import android.content.Context
import java.util.Calendar

enum class MaterialStyle { TOON, MATTE, GLOSS, FLAT }
data class SceneSettings(val timeSync:Boolean=true,val style:MaterialStyle=MaterialStyle.TOON,
    val modelScale:Float=1f,val modelX:Float=0f,val modelY:Float=0f,val camera:CameraFraming=CameraFraming.lockScreenSafe){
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
            CameraFraming.initial(savedCamera,p.getBoolean("cameraExplicit",false)))
    }
    fun write(c:Context,s:SceneSettings){
        prefs(c).edit().putBoolean("time",s.timeSync).putString("style",s.style.name)
            .putFloat("modelScale",s.modelScale).putFloat("modelX",s.modelX).putFloat("modelY",s.modelY)
            .putBoolean("cameraExplicit",true).putFloat("cameraX",s.camera.panX).putFloat("cameraY",s.camera.panY)
            .putFloat("cameraYaw",s.camera.yaw).putFloat("cameraPitch",s.camera.pitch).putFloat("cameraZoom",s.camera.zoom).apply()
    }
}
