package io.github.capengineer.vrmhabitat

import java.util.Locale

/** Estimates allocations for the expanded renderer input before converting a mesh. */
internal object VrmImportBudget {
    const val MIB=1024L*1024L
    const val MAX_TRIANGLES=350_000
    const val MAX_VERTICES=350_000
    const val MAX_NODES=4_096
    const val MAX_PRIMITIVES=4_096
    enum class Limit(val ja:String,val en:String,val bytes:Boolean=false) {
        FILE("ファイルサイズ","File size",true), JSON("構造データ","Structure data",true),
        TRIANGLES("三角形数","Triangles"), VERTICES("頂点数","Vertices"),
        NODES("ノード数","Nodes"), PARTS("描画パーツ数","Mesh primitives"),
        MEMORY("読み込みメモリ（推定）","Estimated import memory",true)
    }
    class Exceeded(val limit:Limit,val actual:Long,val maximum:Long) : IllegalArgumentException() {
        fun localized(ja:Boolean):String {
            fun fmt(n:Long)=if(limit.bytes)String.format(Locale.ROOT,"%.1f MiB",n.toDouble()/MIB) else n.toString()
            return if(ja)"${limit.ja}が上限を超えました（${fmt(actual)}／上限 ${fmt(maximum)}）。軽量版を試してください。"
                else "${limit.en} exceeds the limit (${fmt(actual)} / ${fmt(maximum)}). Try a lighter model."
        }
    }
    fun check(limit:Limit,value:Long,max:Long){if(value>max)throw Exceeded(limit,value,max)}
    fun available(max:Long,used:Long):Long =
        minOf(128*MIB,((max-used).coerceAtLeast(0)*4/5-12*MIB).coerceAtLeast(0))
    fun available():Long=Runtime.getRuntime().let{available(it.maxMemory(),it.totalMemory()-it.freeMemory())}
    class Count(private val triangleLimit:Int,private val vertexLimit:Int) {
        var triangles=0
            private set
        private var vertices=0
        private var parts=0
        private var largest=0
        private var blink=false
        fun add(positionCount:Int,indexCount:Int,mayBlink:Boolean){
            require(positionCount>0&&indexCount>0&&indexCount%3==0){"Invalid triangle index count"}
            check(Limit.TRIANGLES,triangles.toLong()+indexCount/3,triangleLimit.toLong())
            check(Limit.VERTICES,vertices.toLong()+positionCount,vertexLimit.toLong())
            check(Limit.PARTS,parts.toLong()+1,MAX_PRIMITIVES.toLong())
            triangles+=indexCount/3;vertices+=positionCount;parts++
            largest=maxOf(largest,positionCount)
            blink=blink||mayBlink
        }
        fun estimatedHeap(file:Int,json:Int)=file.toLong()+json.toLong()*10+MIB+
            triangles.toLong()*(if(blink)284 else 140)+largest.toLong()*(if(blink)60 else 12)
    }
}
