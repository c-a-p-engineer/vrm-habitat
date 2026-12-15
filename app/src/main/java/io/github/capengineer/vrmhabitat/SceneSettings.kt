package io.github.capengineer.vrmhabitat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.util.Calendar

enum class Backdrop(val asset:String?,val floor:Float) {
    MEADOW("meadow.png",.86f), ROOM("room.png",.82f),
    SPACE(null,.83f), SUNSET(null,.83f), CUSTOM(null,.83f),
    SKY("sky.png",.94f), BEACH("beach.png",.91f), ROOM_3D(null,.82f);
    companion object { val illustrated=listOf(SKY,MEADOW,BEACH,ROOM) }
}
enum class MaterialStyle { TOON, MATTE, GLOSS, FLAT }
data class SceneSettings(val backdrop:Backdrop=Backdrop.MEADOW,val timeSync:Boolean=true,val style:MaterialStyle=MaterialStyle.TOON,val revision:Long=0L,
    val modelScale:Float=1f,val modelX:Float=0f,val modelY:Float=0f){
    fun layout()=ModelLayout(modelScale,modelX,modelY,backdrop.floor)
    fun light():Float {
        if(!timeSync)return 1f
        val h=Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        return when(h){in 0..5,in 20..23->.42f;in 6..8,in 17..19->.75f;else->1f}
    }
}
object SceneStore {
    private fun prefs(c:Context)=c.getSharedPreferences("scene",Context.MODE_PRIVATE)
    private fun image(c:Context)=AtomicFile(File(c.filesDir,"scene-background.jpg"))
    fun read(c:Context):SceneSettings {
        val p=prefs(c)
        return SceneSettings(
            runCatching{Backdrop.valueOf(p.getString("backdrop","MEADOW")!!)}.getOrDefault(Backdrop.MEADOW),
            p.getBoolean("time",true),
            runCatching{MaterialStyle.valueOf(p.getString("style","TOON")!!)}.getOrDefault(MaterialStyle.TOON),
            p.getLong("revision",0L),
            ModelLayout.safe(p.getFloat("modelScale",1f),.5f,1.8f,1f),
            ModelLayout.safe(p.getFloat("modelX",0f),-.20f,.20f,0f),
            ModelLayout.safe(p.getFloat("modelY",0f),-.15f,.15f,0f))
    }
    fun write(c:Context,s:SceneSettings){
        prefs(c).edit().putString("backdrop",s.backdrop.name).putBoolean("time",s.timeSync).putString("style",s.style.name).putLong("revision",s.revision)
            .putFloat("modelScale",s.modelScale).putFloat("modelX",s.modelX).putFloat("modelY",s.modelY).apply()
    }
    fun bitmap(c:Context,backdrop:Backdrop,sample:Int=1):Bitmap?=try{
        val opts=BitmapFactory.Options().apply{inSampleSize=sample.coerceAtLeast(1)}
        if(backdrop==Backdrop.CUSTOM)image(c).openRead().use{BitmapFactory.decodeStream(it,null,opts)}
        else backdrop.asset?.let{c.assets.open("backgrounds/"+it).use{input->BitmapFactory.decodeStream(input,null,opts)}}
    }catch(_:Exception){null}
    fun importImage(c:Context,uri:Uri):Long {
        val max=16*1024*1024
        val bytes=c.contentResolver.openInputStream(uri)?.use{input->
            val out=java.io.ByteArrayOutputStream()
            val buf=ByteArray(32768)
            while(true){val n=input.read(buf);if(n<0)break;require(n>0);require(out.size().toLong()+n<=max){"Image exceeds 16 MiB"};out.write(buf,0,n)}
            out.toByteArray()
        }?:error("Cannot read image")
        val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,bounds)
        require(bounds.outWidth in 1..16384 && bounds.outHeight in 1..16384){"Invalid or oversized image"}
        var sample=1
        while(maxOf(bounds.outWidth,bounds.outHeight)/sample>2048)sample*=2
        val b=BitmapFactory.decodeByteArray(bytes,0,bytes.size,BitmapFactory.Options().apply{inSampleSize=sample})?:error("Cannot decode image")
        val f=image(c);val out=f.startWrite()
        try{check(b.compress(Bitmap.CompressFormat.JPEG,90,out));f.finishWrite(out)}
        catch(e:Exception){f.failWrite(out);throw e}
        finally{b.recycle()}
        return System.currentTimeMillis()
    }
}
