package io.github.capengineer.vrmhabitat
import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

object RoomStore{
    private fun prefs(c:Context)=c.getSharedPreferences("room-layout",Context.MODE_PRIVATE)
    private fun prop(c:Context)=AtomicFile(File(c.filesDir,"room-prop.glb"))
    fun theme(c:Context)=RoomTheme.fromSaved(prefs(c).getString("theme",null))
    fun writeTheme(c:Context,v:RoomTheme){prefs(c).edit().putString("theme",v.name).apply()}
    @Synchronized fun read(c:Context):List<RoomItem>{
        val raw=prefs(c).getString("items",null)
        if(raw==null)return listOf(
            RoomItem(1,ToyKind.STAR,-.57f,5.65f),
            RoomItem(2,ToyKind.DUCK,-.53f,6.92f),
            RoomItem(3,ToyKind.BALL,.55f,5.48f),
            RoomItem(4,ToyKind.PLUSH,.54f,7.17f)
        )
        return runCatching{
            val arr=JSONArray(raw)
            (0 until minOf(arr.length(),RoomWorld.MAX_ITEMS)).mapNotNull{i->
                runCatching{val o=arr.getJSONObject(i);RoomWorld.safeItem(RoomItem(o.getLong("id"),ToyKind.valueOf(o.getString("kind")),o.getDouble("x").toFloat(),o.getDouble("d").toFloat()))}.getOrNull()
            }.distinctBy{it.id}
        }.getOrDefault(emptyList())
    }
    @Synchronized fun write(c:Context,items:List<RoomItem>){
        val arr=JSONArray()
        for(i in items.take(RoomWorld.MAX_ITEMS).map(RoomWorld::safeItem))arr.put(JSONObject().put("id",i.id).put("kind",i.kind.name).put("x",i.x.toDouble()).put("d",i.d.toDouble()))
        prefs(c).edit().putString("items",arr.toString()).apply()
    }
    @Synchronized fun loadProp(c:Context):Geometry?=runCatching{
        prop(c).openRead().use{VrmGeometry.parse(VrmGeometry.readBytes(it,maxBytes=8*1024*1024),requireVrm=false,maxTriangles=20000)}
    }.getOrNull()
    @Synchronized fun importProp(c:Context,uri:Uri):Geometry{
        val data=c.contentResolver.openInputStream(uri)?.use{VrmGeometry.readBytes(it,maxBytes=8*1024*1024)}?:error("Cannot open GLB")
        val g=VrmGeometry.parse(data,requireVrm=false,maxTriangles=20000)
        val f=prop(c);val out=f.startWrite()
        try{out.write(data);f.finishWrite(out)}catch(e:Exception){f.failWrite(out);throw e}
        return g
    }
}
