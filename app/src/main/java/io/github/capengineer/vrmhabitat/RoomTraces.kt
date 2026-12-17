package io.github.capengineer.vrmhabitat

import android.content.Context
import kotlin.math.*

internal enum class RoomTraceKind(val zone: HouseZone, val x: Float, val d: Float) {
    LEAF(HouseZone.LIVING, -.82f, 7.1f),
    BOOK(HouseZone.LIVING, -.78f, 7.18f),
    BALL(HouseZone.GARDEN, .34f, 6.18f)
}

internal data class RoomTrace(val kind: RoomTraceKind, val x: Float, val d: Float)

/** Only the latest visible object in each room. Never stores a click or movement history. */
internal class RoomTraces private constructor(private val store: Storage) {
    internal interface Storage {
        fun read(key: String): String?
        fun write(key: String, value: String)
    }

    constructor(context: Context) : this(object : Storage {
        private val prefs=context.getSharedPreferences("room-traces", Context.MODE_PRIVATE)
        override fun read(key: String)=prefs.getString(key,null)
        override fun write(key: String,value: String){prefs.edit().putString(key,value).apply()}
    })

    private val current=arrayOfNulls<RoomTrace>(HouseZone.entries.size)
    private val loaded=BooleanArray(HouseZone.entries.size)

    fun record(kind: RoomTraceKind, x: Float=kind.x, d: Float=kind.d) {
        val trace=normalize(kind,x,d)
        val encoded="${trace.kind.name}|${trace.x}|${trace.d}"
        val key=kind.zone.name
        if(latest(kind.zone)==trace)return
        store.write(key,encoded)
        current[kind.zone.ordinal]=trace
    }

    fun latest(zone: HouseZone): RoomTrace? {
        val slot=zone.ordinal
        if(!loaded[slot]){
            current[slot]=decode(zone,store.read(zone.name))
            loaded[slot]=true
        }
        return current[slot]
    }

    companion object {
        internal fun withStore(store: Storage)=RoomTraces(store)
        internal fun normalize(kind: RoomTraceKind,x: Float,d: Float): RoomTrace =
            if(kind!=RoomTraceKind.BALL)RoomTrace(kind,kind.x,kind.d)
            else RoomTrace(kind, x.takeIf(Float::isFinite)?.coerceIn(-1.6f,1.6f)?:kind.x,
                d.takeIf(Float::isFinite)?.coerceIn(3.35f,11.25f)?:kind.d)

        internal fun decode(zone: HouseZone, raw: String?): RoomTrace? {
            val v=raw?.takeIf{it.length<=72}?.split('|')?:return null
            if(v.size!=3)return null
            val kind=RoomTraceKind.entries.firstOrNull{it.name==v[0]&&it.zone==zone}?:return null
            val x=v[1].toFloatOrNull()?.takeIf(Float::isFinite)?:return null
            val d=v[2].toFloatOrNull()?.takeIf(Float::isFinite)?:return null
            return normalize(kind,x,d)
        }
    }
}

internal object RoomTraceMeshes {
    fun mesh(kind: RoomTraceKind): Geometry = when(kind){
        RoomTraceKind.LEAF->RoomMeshes.leafSouvenir()
        RoomTraceKind.BALL->RoomMeshes.toy(ToyKind.BALL).let { g->
            g.copy(xyz=FloatArray(g.xyz.size){g.xyz[it]*ToyKind.BALL.size})
        }
        RoomTraceKind.BOOK->book()
    }

    private fun book():Geometry{
        val positions=ArrayList<Float>()
        val colors=ArrayList<Int>()
        fun rect(a:FloatArray,b:FloatArray,c:FloatArray,d:FloatArray,col:Int){
            for(v in arrayOf(a,b,c,a,c,d))for(p in v)positions+=p
            repeat(2){colors+=0xff000000.toInt() or col}
        }
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,col:Int){
            val q=Array(8){i->floatArrayOf(x+(if((i and 1)==0)-w else w)/2,
                y+(if((i and 2)==0)0f else h),z+(if((i and 4)==0)-d else d)/2)}
            for(f in listOf(intArrayOf(0,1,3,2),intArrayOf(4,6,7,5),intArrayOf(0,4,5,1),
                intArrayOf(2,3,7,6),intArrayOf(0,2,6,4),intArrayOf(1,5,7,3))){
                rect(q[f[0]],q[f[1]],q[f[2]],q[f[3]],col)
            }
        }
        box(0f,.004f,0f,.28f,.016f,.34f,0xb86886)
        box(0f,.020f,0f,.262f,.035f,.320f,0xffe9cb)
        box(0f,.054f,0f,.280f,.018f,.34f,0xc88293)
        box(-.132f,.016f,0f,.020f,.056f,.343f,0xa95777)
        box(.030f,.072f,-.020f,.154f,.003f,.116f,0xf4dec0)
        box(.030f,.075f,-.035f,.084f,.002f,.008f,0x885e69)
        box(.030f,.075f,-.008f,.061f,.002f,.006f,0x9e7280)
        box(.093f,.031f,.179f,.040f,.005f,.054f,0x518e82)
        return Geometry(positions.toFloatArray(), colors.toIntArray())
    }
}
