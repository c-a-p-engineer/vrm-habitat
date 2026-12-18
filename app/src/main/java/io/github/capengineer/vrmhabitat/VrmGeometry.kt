package io.github.capengineer.vrmhabitat

import android.opengl.Matrix
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.*

data class Geometry(val xyz: FloatArray, val colors: IntArray,
    val normals: FloatArray? = null, val joints: ByteArray? = null,
    val weights: FloatArray? = null, val rig: HumanoidRig? = null,
    val emissive: IntArray? = null,
    val blinkDelta: FloatArray? = null, val blinkNormal: FloatArray? = null,
    val blinkBinary: Boolean = false) {
    val triangleCount get() = colors.size
}

/** Bounded glTF geometry, humanoid weights and authored VRM blink morphs. Not a full validator. */
object VrmGeometry {
    const val MAX_TRIANGLES = VrmImportBudget.MAX_TRIANGLES
    const val MAX_VERTICES = VrmImportBudget.MAX_VERTICES

    fun readBytes(input: InputStream, progress: (Int) -> Unit = {}, maxBytes:Int=GlbHeader.MAX_DECLARED_BYTES.toInt(), heapBudget:Long=VrmImportBudget.available()): ByteArray {
        val header = ByteArray(12)
        var n = 0
        while (n < 12) {
            val b = input.read(header, n, 12 - n)
            require(b > 0) { "Truncated GLB header" }
            n += b
        }
        val raw = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        require(raw.int == 0x46546c67 && raw.int == 2) { "GLB 2.0 header required" }
        val declaredSize = raw.int.toLong() and 0xffffffffL
        VrmImportBudget.check(VrmImportBudget.Limit.FILE,declaredSize,minOf(maxBytes.toLong(),GlbHeader.MAX_DECLARED_BYTES))
        VrmImportBudget.check(VrmImportBudget.Limit.MEMORY,declaredSize,heapBudget)
        val size = GlbHeader.declaredLength(header.inputStream())?.toInt() ?: error("Invalid GLB length")
        val all = ByteArray(size)
        header.copyInto(all)
        n = 12
        var last = -1
        while (n < size) {
            val b = input.read(all, n, size - n)
            require(b > 0) { "Truncated GLB data" }
            n += b
            val percent = (n.toLong()*100/size).toInt()
            if(percent != last){last=percent;progress(percent)}
        }
        require(input.read() == -1) { "Extra bytes after declared GLB length" }
        return all
    }

    fun parse(data: ByteArray,requireVrm:Boolean=true,maxTriangles:Int=MAX_TRIANGLES, heapBudget:Long=VrmImportBudget.available()+data.size): Geometry {
        require(maxTriangles in 1..MAX_TRIANGLES)
        val maxVertices=if(requireVrm)MAX_VERTICES else minOf(MAX_VERTICES,maxTriangles*3)
        require(GlbHeader.declaredLength(data.inputStream()) == data.size.toLong())
        val b = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        val jsonLen = b.getInt(12)
        VrmImportBudget.check(VrmImportBudget.Limit.JSON,jsonLen.toLong(),4L*VrmImportBudget.MIB)
        require(jsonLen in 4..(data.size-28) && jsonLen%4==0)
        VrmImportBudget.check(VrmImportBudget.Limit.MEMORY,data.size.toLong()+jsonLen.toLong()*10+VrmImportBudget.MIB,heapBudget)
        require(b.getInt(16) == 0x4e4f534a)
        val root = JSONObject(String(data, 20, jsonLen, Charsets.UTF_8).trim())
        val binHeader = 20 + jsonLen
        val binLen = b.getInt(binHeader)
        require(binLen >= 0 && binLen.toLong() + binHeader + 8 == data.size.toLong())
        require(b.getInt(binHeader + 4) == 0x004e4942)
        val binStart = binHeader + 8
        val ext = root.optJSONObject("extensions") ?: JSONObject()
        require(!requireVrm || ext.has("VRMC_vrm") || ext.has("VRM")) { "VRM 0.x or 1.0 extension required" }
        val v0 = !ext.has("VRMC_vrm")
        val buffers = root.getJSONArray("buffers")
        require(buffers.length() == 1 && !buffers.getJSONObject(0).has("uri"))
        val declared = buffers.getJSONObject(0).getInt("byteLength")
        require(declared in 1..binLen)
        val views = root.getJSONArray("bufferViews")
        val access = root.getJSONArray("accessors")
        val nodes = root.getJSONArray("nodes")
        VrmImportBudget.check(VrmImportBudget.Limit.NODES,nodes.length().toLong(),VrmImportBudget.MAX_NODES.toLong())
        require(nodes.length()>0)
        val meshes = root.getJSONArray("meshes")
        val materials = root.optJSONArray("materials") ?: JSONArray()
        val blink = if(requireVrm) VrmBlinkBindings.read(ext,v0,if(v0)meshes.length() else nodes.length()) else null
        data class BlinkSlice(val start: Int, val position:FloatArray?, val normal:FloatArray?)
        val blinkSlices=ArrayList<BlinkSlice>()
        val blinkCovered=mutableSetOf<Pair<Int,Int>>()
        var badBlink=false
        val boneNames = HumanoidRig.NAMES
        val boneNodes = IntArray(boneNames.size) { -1 }
        val humanoid = if(v0) ext.optJSONObject("VRM")?.optJSONObject("humanoid") else ext.optJSONObject("VRMC_vrm")?.optJSONObject("humanoid")
        if(v0){
            val hb=humanoid?.optJSONArray("humanBones") ?: JSONArray()
            for(i in 0 until hb.length()){
                val item=hb.getJSONObject(i);val id=boneNames.indexOf(item.optString("bone"))
                if(id>=0)boneNodes[id]=item.optInt("node",-1)
            }
        }else{
            val hb=humanoid?.optJSONObject("humanBones")
            for(i in boneNames.indices)boneNodes[i]=hb?.optJSONObject(boneNames[i])?.optInt("node",-1)?:-1
        }
        val parents=IntArray(nodes.length()){ -1 }
        for(i in 0 until nodes.length()){
            val ch=nodes.getJSONObject(i).optJSONArray("children")?:JSONArray()
            for(k in 0 until ch.length()){val id=ch.getInt(k);require(id in parents.indices && parents[id]==-1);parents[id]=i}
        }
        val pivots=FloatArray(boneNames.size*3)
        val boneParents=IntArray(boneNames.size){-1}
        fun nearest(nodeIndex:Int):Int {
            var q=nodeIndex
            var guard=0
            while(q in parents.indices && guard++<128){
                val id=boneNodes.indexOf(q)
                if(id>=0)return id
                q=parents[q]
            }
            return 0
        }
        for(i in 1 until boneNodes.size){
            val n=boneNodes[i]
            if(n in parents.indices)boneParents[i]=nearest(parents[n])
        }
        val skins=root.optJSONArray("skins")?:JSONArray()
        var tris = 0
        val visited = BooleanArray(nodes.length())

        data class Span(val start: Int, val stride: Int, val count: Int, val type: Int)
        fun span(index: Int, shape: String, width: Int, allowed: Set<Int>): Span {
            val a = access.getJSONObject(index)
            require(!a.has("sparse") && a.getString("type") == shape) { "Unsupported accessor (sparse or wrong type)" }
            val component = a.getInt("componentType")
            require(component in allowed)
            val size = when(component) { 5121 -> 1; 5123 -> 2; else -> 4 }
            val v = views.getJSONObject(a.getInt("bufferView"))
            require(v.getInt("buffer") == 0)
            val vo = v.optInt("byteOffset",0)
            val vl = v.getInt("byteLength")
            val ao = a.optInt("byteOffset",0)
            val count = a.getInt("count")
            val element = size * width
            val stride = v.optInt("byteStride",element)
            require(vo >= 0 && vl >= 0 && vo.toLong()+vl <= declared)
            require(ao >= 0 && count >= 1 && stride >= element && stride <= 252)
            require(ao.toLong() + (count-1L)*stride + element <= vl)
            return Span(binStart+vo+ao,stride,count,component)
        }
        // Count only the visible scene. Multiple nodes sharing a mesh each expand its primitives.
        val scene=root.getJSONArray("scenes").getJSONObject(root.optInt("scene",0)).getJSONArray("nodes")
        val count=VrmImportBudget.Count(maxTriangles,maxVertices)
        val counted=BooleanArray(nodes.length())
        fun preflight(index:Int,depth:Int) {
            require(index in 0 until nodes.length()&&!counted[index]&&depth<128)
            counted[index]=true
            val node=nodes.getJSONObject(index)
            if(node.has("mesh")) {
                val mesh=node.getInt("mesh")
                val primitives=meshes.getJSONObject(mesh).getJSONArray("primitives")
                val mayBlink=blink?.groups?.get(if(v0)mesh else index)!=null
                for(i in 0 until primitives.length()){
                    val prim=primitives.getJSONObject(i)
                    require(prim.optInt("mode",4)==4){"Only triangle primitives supported"}
                    val pos=span(prim.getJSONObject("attributes").getInt("POSITION"),"VEC3",3,setOf(5126))
                    val ids=if(prim.has("indices"))span(prim.getInt("indices"),"SCALAR",1,setOf(5121,5123,5125)) else null
                    count.add(pos.count,ids?.count?:pos.count,mayBlink)
                }
            }
            val children=node.optJSONArray("children")?:JSONArray()
            for(i in 0 until children.length())preflight(children.getInt(i),depth+1)
        }
        for(i in 0 until scene.length())preflight(scene.getInt(i),0)
        require(count.triangles>0){"No triangles in selected scene"}
        VrmImportBudget.check(VrmImportBudget.Limit.MEMORY,count.estimatedHeap(data.size,jsonLen),heapBudget)
        val ntri=count.triangles
        val positions=FloatArray(ntri*9)
        val colors=IntArray(ntri)
        val emissive=IntArray(ntri)
        val normals=FloatArray(ntri*9)
        val joints=ByteArray(ntri*12)
        val weights=FloatArray(ntri*12)
        // The regular mesh parser keeps its deliberately narrow dense layout. Optional
        // morph accessors support glTF sparse stores without changing base import behavior.
        fun morph(index:Int,expectedCount:Int):FloatArray {
            val a=access.getJSONObject(index)
            require(a.getString("type")=="VEC3" && a.getInt("componentType")==5126 &&
                a.getInt("count")==expectedCount)
            val dst=FloatArray(expectedCount*3)
            if(a.has("bufferView")){
                val v=views.getJSONObject(a.getInt("bufferView"))
                val offset=v.optInt("byteOffset",0)
                val length=v.getInt("byteLength")
                val ao=a.optInt("byteOffset",0)
                val stride=v.optInt("byteStride",12)
                require(v.getInt("buffer")==0 && offset>=0 && length>=0 && offset.toLong()+length<=declared &&
                    ao>=0 && stride in 12..252 && ao.toLong()+(expectedCount-1L)*stride+12<=length)
                val base=binStart+offset+ao
                for(i in 0 until expectedCount) for(k in 0..2) dst[i*3+k]=b.getFloat(base+i*stride+k*4)
            } else require(a.optInt("byteOffset",0)==0)
            val sparse=a.optJSONObject("sparse")
            if(sparse!=null){
                val n=sparse.getInt("count")
                require(n in 1..expectedCount)
                val indices=sparse.getJSONObject("indices")
                val values=sparse.getJSONObject("values")
                val it=indices.getInt("componentType")
                val step=when(it){5121->1;5123->2;5125->4;else->error("Invalid sparse indices")}
                fun start(j:JSONObject,bytes:Int):Int{
                    val v=views.getJSONObject(j.getInt("bufferView"))
                    val offset=v.optInt("byteOffset",0)
                    val length=v.getInt("byteLength")
                    val joff=j.optInt("byteOffset",0)
                    require(v.getInt("buffer")==0 && !v.has("byteStride") && offset>=0 &&
                        length>=0 && offset.toLong()+length<=declared &&
                        joff>=0 && joff.toLong()+bytes<=length)
                    return binStart+offset+joff
                }
                val ids=start(indices,n*step)
                val vals=start(values,n*12)
                var prev=-1
                for(i in 0 until n){
                    val at=ids+i*step
                    val vi=when(it){5121->b.get(at).toInt() and 255;5123->b.getShort(at).toInt() and 65535;else->b.getInt(at)}
                    require(vi>prev&&vi in 0 until expectedCount)
                    prev=vi
                    for(k in 0..2)dst[vi*3+k]=b.getFloat(vals+i*12+k*4)
                }
            } else require(a.has("bufferView"))
            require(dst.all { it.isFinite() && abs(it)<1e6f })
            return dst
        }
        fun color(index: Int): Int {
            val a = materials.optJSONObject(index)?.optJSONObject("pbrMetallicRoughness")?.optJSONArray("baseColorFactor")
            fun channel(i: Int) = ((a?.optDouble(i,1.0) ?: 1.0).coerceIn(0.0,1.0).pow(1.0/2.2)*255).toInt()
            return Color.rgb(channel(0),channel(1),channel(2))
        }
        fun emission(index:Int):Int {
            val material=materials.optJSONObject(index)
            val e=material?.optJSONArray("emissiveFactor")
            val strength=(material?.optJSONObject("extensions")?.optJSONObject("KHR_materials_emissive_strength")?.optDouble("emissiveStrength",1.0)?:1.0).coerceIn(0.0,16.0)
            fun channel(i:Int)=(((e?.optDouble(i,0.0)?:0.0)*strength).coerceIn(0.0,1.0).pow(1.0/2.2)*255).toInt()
            return Color.rgb(channel(0),channel(1),channel(2))
        }
        fun identity() = FloatArray(16).also { Matrix.setIdentityM(it,0) }
        fun visit(index: Int, parent: FloatArray, depth: Int) {
            require(index in 0 until nodes.length() && !visited[index] && depth < 128)
            visited[index] = true
            val node = nodes.getJSONObject(index)
            val local = identity()
            val mat = node.optJSONArray("matrix")
            if(mat != null) {
                require(mat.length()==16)
                for(i in 0..15) local[i]=mat.getDouble(i).toFloat()
            } else {
                val t=node.optJSONArray("translation")
                val q=node.optJSONArray("rotation")
                val s=node.optJSONArray("scale")
                if(t!=null) Matrix.translateM(local,0,t.getDouble(0).toFloat(),t.getDouble(1).toFloat(),t.getDouble(2).toFloat())
                if(q!=null) {
                    val x=q.getDouble(0).toFloat();val y=q.getDouble(1).toFloat();val z=q.getDouble(2).toFloat();val w=q.getDouble(3).toFloat()
                    val mag=sqrt(x*x+y*y+z*z+w*w); require(mag.isFinite()&&mag>0.00001f)
                    val nw=(w/mag).coerceIn(-1f,1f); val axis=sqrt(x*x+y*y+z*z)
                    if(axis>0.00001f) Matrix.rotateM(local,0,(2*acos(nw)*180/PI).toFloat(),x/axis,y/axis,z/axis)
                }
                if(s!=null) Matrix.scaleM(local,0,s.getDouble(0).toFloat(),s.getDouble(1).toFloat(),s.getDouble(2).toFloat())
            }
            val world=FloatArray(16)
            Matrix.multiplyMM(world,0,parent,0,local,0)
            require(world.all { it.isFinite() })
            val boneId=boneNodes.indexOf(index)
            if(boneId>0){
                pivots[boneId*3]=world[12]*(if(v0)-1 else 1)
                pivots[boneId*3+1]=world[13]
                pivots[boneId*3+2]=world[14]*(if(v0)-1 else 1)
            }
            if(node.has("mesh")) {
                val meshIndex=node.getInt("mesh")
                val ps=meshes.getJSONObject(meshIndex).getJSONArray("primitives")
                val blinkBinds=blink?.groups?.get(if(v0)meshIndex else index)
                for(p in 0 until ps.length()){
                    val prim=ps.getJSONObject(p)
                    require(prim.optInt("mode",4)==4) { "Only triangle primitives supported" }
                    val attr=prim.getJSONObject("attributes")
                    val pos=span(attr.getInt("POSITION"),"VEC3",3,setOf(5126))
                    val verts=FloatArray(pos.count*3)
                    val ns=if(attr.has("NORMAL"))span(attr.getInt("NORMAL"),"VEC3",3,setOf(5126)) else null
                    val js=if(attr.has("JOINTS_0")&&node.has("skin"))span(attr.getInt("JOINTS_0"),"VEC4",4,setOf(5121,5123)) else null
                    val ws=if(js!=null&&attr.has("WEIGHTS_0"))span(attr.getInt("WEIGHTS_0"),"VEC4",4,setOf(5121,5123,5126)) else null
                    val skin=if(js!=null)skins.getJSONObject(node.getInt("skin")).getJSONArray("joints") else null
                    require(ns==null||ns.count==pos.count)
                    require(js==null||js.count==pos.count)
                    require(ws==null||ws.count==pos.count)
                    val normalMatrix=FloatArray(16)
                    val inverse=FloatArray(16)
                    val canNormal=Matrix.invertM(inverse,0,world,0)
                    if(canNormal)Matrix.transposeM(normalMatrix,0,inverse,0)
                    fun weightAt(s:Span,vi:Int,k:Int):Float{
                        val offset=s.start+vi*s.stride
                        return when(s.type){5121->(b.get(offset+k).toInt() and 255)/255f;5123->(b.getShort(offset+k*2).toInt() and 65535)/65535f;else->b.getFloat(offset+k*4)}
                    }
                    val src=FloatArray(4);val dst=FloatArray(4);src[3]=1f
                    for(i in 0 until pos.count){
                        val off=pos.start+i*pos.stride
                        for(k in 0..2)src[k]=b.getFloat(off+k*4)
                        Matrix.multiplyMV(dst,0,world,0,src,0)
                        require((0..2).all { dst[it].isFinite() && abs(dst[it])<1e6f })
                        verts[i*3]=dst[0]*(if(v0)-1 else 1)
                        verts[i*3+1]=dst[1]
                        verts[i*3+2]=dst[2]*(if(v0)-1 else 1)
                    }
                    val ids=if(prim.has("indices")) span(prim.getInt("indices"),"SCALAR",1,setOf(5121,5123,5125)) else null
                    val count=ids?.count ?: pos.count
                    require(count%3==0) { "Invalid triangle index count" }
                    check(tris+count/3<=ntri)
                    val material=prim.optInt("material",-1)
                    var blinkPos:FloatArray?=null
                    var blinkNorm:FloatArray?=null
                    val start=tris*9
                    if(!badBlink && blinkBinds!=null) {
                        // Prepare local indexed deltas then expand them in the very same order
                        // as the base renderer, before applying the normal/pivot normalization.
                        val targetArray=prim.optJSONArray("targets")
                        val flip=if(v0)-1f else 1f
                        fun accumulate(raw:FloatArray, accum:FloatArray?, transform:FloatArray, gain:Float):FloatArray {
                            val dest=accum?:FloatArray(raw.size)
                            for(v in raw.indices step 3){
                                val x=raw[v];val y=raw[v+1];val z=raw[v+2]
                                dest[v]+=(transform[0]*x+transform[4]*y+transform[8]*z)*gain*flip
                                dest[v+1]+=(transform[1]*x+transform[5]*y+transform[9]*z)*gain
                                dest[v+2]+=(transform[2]*x+transform[6]*y+transform[10]*z)*gain*flip
                            }
                            require(dest.all { it.isFinite() && abs(it)<1e6f })
                            return dest
                        }
                        try {
                            for(bind in blinkBinds) {
                                val target=targetArray?.getJSONObject(bind.target)?:error("Missing blink target")
                                if(target.has("POSITION"))
                                    blinkPos=accumulate(morph(target.getInt("POSITION"),pos.count),blinkPos,world,bind.weight)
                                if(target.has("NORMAL")&&ns!=null&&canNormal)
                                    blinkNorm=accumulate(morph(target.getInt("NORMAL"),pos.count),blinkNorm,normalMatrix,bind.weight)
                                blinkCovered+=bind.subject to bind.target
                            }
                        } catch(_:Exception) {
                            badBlink=true;blinkSlices.clear();blinkPos=null;blinkNorm=null
                        }
                    }
                    val expandedPos=blinkPos?.let{FloatArray(count*3)}
                    val expandedNorm=blinkNorm?.let{FloatArray(count*3)}
                    val col=color(material)
                    val glow=emission(material)
                    for(i in 0 until count){
                        val vi=if(ids==null)i else {
                            val off=ids.start+i*ids.stride
                            when(ids.type){5121->b.get(off).toInt() and 255;5123->b.getShort(off).toInt() and 65535;else->b.getInt(off)}
                        }
                        require(vi in 0 until pos.count)
                        val out=tris*9+(i%3)*3
                        verts.copyInto(positions,out,vi*3,vi*3+3)
                        if(expandedPos!=null) blinkPos!!.copyInto(expandedPos,i*3,vi*3,vi*3+3)
                        if(expandedNorm!=null) blinkNorm!!.copyInto(expandedNorm,i*3,vi*3,vi*3+3)
                        if(ns!=null&&canNormal){
                            val no=ns.start+vi*ns.stride
                            val x=b.getFloat(no);val y=b.getFloat(no+4);val z=b.getFloat(no+8)
                            val flip=if(v0)-1f else 1f
                            normals[out]=(normalMatrix[0]*x+normalMatrix[4]*y+normalMatrix[8]*z)*flip
                            normals[out+1]=normalMatrix[1]*x+normalMatrix[5]*y+normalMatrix[9]*z
                            normals[out+2]=(normalMatrix[2]*x+normalMatrix[6]*y+normalMatrix[10]*z)*flip
                        }
                        val wout=(tris*3+i%3)*4
                        if(js!=null&&ws!=null&&skin!=null){
                            var sum=0f
                            val off=js.start+vi*js.stride
                            for(k in 0..3){
                                val ji=if(js.type==5121)b.get(off+k).toInt() and 255 else b.getShort(off+k*2).toInt() and 65535
                                require(ji in 0 until skin.length())
                                joints[wout+k]=nearest(skin.getInt(ji)).toByte()
                                val wt=weightAt(ws,vi,k)
                                require(wt.isFinite()&&wt>=0f)
                                weights[wout+k]=wt;sum+=wt
                            }
                            if(sum>0.000001f)for(k in 0..3)weights[wout+k]/=sum
                            else weights[wout]=1f
                        }else weights[wout]=1f
                        if(i%3==2){colors[tris]=col;emissive[tris]=glow;tris++}
                    }
                    if(expandedPos!=null||expandedNorm!=null) blinkSlices+=BlinkSlice(start,expandedPos,expandedNorm)
                }
            }
            val children=node.optJSONArray("children")?:JSONArray()
            for(i in 0 until children.length())visit(children.getInt(i),world,depth+1)
        }
        for(i in 0 until scene.length())visit(scene.getInt(i),identity(),0)
        check(tris==ntri)
        var minX=Float.POSITIVE_INFINITY;var maxX=Float.NEGATIVE_INFINITY
        var minY=Float.POSITIVE_INFINITY;var maxY=Float.NEGATIVE_INFINITY
        var minZ=Float.POSITIVE_INFINITY;var maxZ=Float.NEGATIVE_INFINITY
        for(i in 0 until tris*9 step 3){
            minX=min(minX,positions[i]);maxX=max(maxX,positions[i])
            minY=min(minY,positions[i+1]);maxY=max(maxY,positions[i+1])
            minZ=min(minZ,positions[i+2]);maxZ=max(maxZ,positions[i+2])
        }
        val extent=maxOf(maxX-minX,maxY-minY,maxZ-minZ)
        require(extent>0.00001f)
        val scale=1f/extent
        for(i in 0 until tris*9 step 3){
            positions[i]=(positions[i]-(minX+maxX)*.5f)*scale
            positions[i+1]=(positions[i+1]-minY)*scale
            positions[i+2]=(positions[i+2]-(minZ+maxZ)*.5f)*scale
        }
        for(i in 1 until boneNames.size){
            pivots[i*3]=(pivots[i*3]-(minX+maxX)*.5f)*scale
            pivots[i*3+1]=(pivots[i*3+1]-minY)*scale
            pivots[i*3+2]=(pivots[i*3+2]-(minZ+maxZ)*.5f)*scale
        }
        val rig=if(requireVrm&&boneNodes[1]>=0)HumanoidRig(pivots,boneParents) else null
        val completeBlink=blink!=null && !badBlink &&
            blink.groups.values.flatten().all { it.subject to it.target in blinkCovered } &&
            blinkSlices.any { slice -> slice.position?.any { abs(it*scale)>1e-6f }==true }
        val blinkDelta=if(completeBlink)FloatArray(tris*9)else null
        val blinkNormal=if(completeBlink&&blinkSlices.any{it.normal!=null})FloatArray(tris*9)else null
        if(blinkDelta!=null)for(slice in blinkSlices){
            slice.position?.let { a -> for(i in a.indices)blinkDelta[slice.start+i]=a[i]*scale }
            if(blinkNormal!=null) slice.normal?.copyInto(blinkNormal,slice.start)
        }
        return Geometry(positions,colors,normals,joints,weights,rig,emissive,
            blinkDelta,blinkNormal,completeBlink&&blink?.binary==true)
    }
}
