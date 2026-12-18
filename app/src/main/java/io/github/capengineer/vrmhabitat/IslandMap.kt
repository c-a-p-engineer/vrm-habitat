package io.github.capengineer.vrmhabitat

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.text.TextUtils
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import kotlin.math.roundToInt

/** A scalable illustrated island map. Native accessible buttons invoke preview only. */
internal class IslandMap(
    context:Context,
    private val japanese:Boolean=true,
    private val onPreview:(HouseZone)->Unit
):ViewGroup(context){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val route=Path()
    private var selected:HouseZone?=null
    private var mapState:IslandSurface.MapState?=null
    fun update(value:IslandSurface.MapState){
        if(mapState==value)return
        mapState=value
        setTrail(IslandSurface.getTrail(value))
        refreshPins()
        invalidate()
    }
    // A deliberately simplified arrival map, not an interpolated collision or GPS view.
    private fun key(zone:HouseZone)=when(zone){
        HouseZone.MOUNTAIN->.265f to .245f
        HouseZone.CAVE->.540f to .175f
        HouseZone.FOREST->.220f to .505f
        HouseZone.RIVER->.480f to .455f
        HouseZone.GARDEN->.225f to .708f
        HouseZone.SEA->.480f to .790f
        else->.50f to .50f
    }
    private fun atlasX(x:Float)=36f+(x+38f)*(326f/76f)
    private fun atlasY(d:Float)=36f+(64f-d)*(239f/66f)
    private fun atlasAnchor(zone:HouseZone):Pair<Float,Float> {
        // Zone anchors define field origins, not the resident's exact XY.
        val p=IslandSurface.origin(zone)
        return atlasX(p.x) to atlasY(p.d)
    }
    private data class CoastInk(val land:Path,val shore:Path)
    private val coastInk by lazy {
        // Sample the renderer/navigation coast once per map instance. Joining the
        // row spans into a single path avoids thousands of paint calls on taps.
        val grid=100
        val stepX=76f/grid
        val stepD=66f/grid
        val mask=Array(grid){j->BooleanArray(grid){i->
            CrescentCoast.land(-38f+(i+.5f)*stepX,-2f+(j+.5f)*stepD)
        }}
        val land=Path()
        val shore=Path()
        fun edge(x:Float,d:Float,ex:Float,ed:Float){
            shore.moveTo(atlasX(x),atlasY(d));shore.lineTo(atlasX(ex),atlasY(ed))
        }
        for(j in 0 until grid){
            var first=-1
            val d=-2f+j*stepD
            for(i in 0..grid){
                val solid=i<grid&&mask[j][i]
                if(solid&&first<0)first=i
                if(!solid&&first>=0){
                    land.addRect(atlasX(-38f+first*stepX),atlasY(d+stepD),
                        atlasX(-38f+i*stepX),atlasY(d),Path.Direction.CW)
                    first=-1
                }
                if(!solid)continue
                val x=-38f+i*stepX
                if(i==0||!mask[j][i-1])edge(x,d,x,d+stepD)
                if(i==grid-1||!mask[j][i+1])edge(x+stepX,d,x+stepX,d+stepD)
                if(j==0||!mask[j-1][i])edge(x,d,x+stepX,d)
                if(j==grid-1||!mask[j+1][i])edge(x,d+stepD,x+stepX,d+stepD)
            }
        }
        CoastInk(land,shore)
    }
    private var trail:List<HouseZone> = emptyList()
    private val pins=IslandRoutes.markers.map { marker -> TextView(context).apply {
        text=if(japanese)marker.jp else marker.en
        textSize=13f; typeface=Typeface.DEFAULT_BOLD
        maxLines=2;ellipsize=TextUtils.TruncateAt.END;setPadding(dp(2),0,dp(2),0)
        gravity=Gravity.CENTER
        isFocusable=true
        setOnClickListener { setSelected(marker.zone);onPreview(marker.zone) }
        addView(this,LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT))
    } }
    init { setWillNotDraw(false);refreshPins() }

    fun setSelected(zone:HouseZone?) {
        if (selected==zone)return
        selected=zone; refreshPins();invalidate()
    }
    fun setTrail(zones:List<HouseZone>){
        trail=zones.filter{zone->IslandRoutes.markers.any{it.zone==zone}}.takeLast(8)
        invalidate()
    }
    private fun refreshPins(){
        pins.forEachIndexed { index, pin ->
            val m=IslandRoutes.markers[index]
            val active=m.zone==selected
            val here=m.zone==mapState?.current
            val destination=m.zone==mapState?.destination
            val label=if(japanese)m.jp else m.en
            pin.isSelected=active
            val suffix=buildList {
                if(m.zone==mapState?.current)add(if(japanese)"最終地点" else "Last location")
                if(m.zone==mapState?.destination)add(if(japanese)"目的地" else "Destination")
                if(m.zone==mapState?.site)add(if(mapState?.shelter==true)if(japanese)"住まい" else "Shelter" else if(japanese)"候補地" else "Camp site")
            }.joinToString("・")
            pin.text=if(suffix.isBlank())label else "$label\n$suffix"
            pin.contentDescription=pin.text
            pin.setTextColor(rgb(if(active||here)0xffffff else 0x123e34))
            pin.background=RippleDrawable(ColorStateList.valueOf(0x28004d39),
                GradientDrawable().apply{
                    cornerRadius=dp(22).toFloat()
                    setColor(rgb(when{here->0x204d58;active->0x174e43;destination->0xe4f2ff;else->0xfff8e7}))
                    setStroke(dp(if(here||destination)2 else 1),rgb(when{here||active->0xc1f5df;destination->0x376c91;else->0x749a80}))
                },null)
        }
    }
    private fun dp(n:Int)=(n*resources.displayMetrics.density).roundToInt()
    private fun rgb(hex:Int)=hex or Color.BLACK
    override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int){
        val width=resolveSize(dp(360),widthMeasureSpec)
        val zoom=(resources.configuration.fontScale-1.15f).coerceIn(0f,.85f)
        val height=resolveSize(maxOf(dp(252),(width*(.75f+zoom*.27f)).toInt()),heightMeasureSpec)
        val pinWidth=maxOf(dp(48), (width*.222f).toInt())
        val pinHeight=maxOf(dp(48),(height*.17f).toInt())
        pins.forEach { it.measure(MeasureSpec.makeMeasureSpec(pinWidth,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(pinHeight,MeasureSpec.EXACTLY)) }
        setMeasuredDimension(width,height)
    }
    override fun onLayout(changed:Boolean,l:Int,t:Int,r:Int,b:Int){
        pins.forEachIndexed{ index,pin->
            val marker=IslandRoutes.markers[index]
            val x=(key(marker.zone).first*width-pin.measuredWidth/2).toInt().coerceIn(0,maxOf(0,width-pin.measuredWidth))
            val y=(key(marker.zone).second*height-pin.measuredHeight/2).toInt().coerceIn(0,maxOf(0,height-pin.measuredHeight))
            pin.layout(x,y,x+pin.measuredWidth,y+pin.measuredHeight)
        }
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        if(width<=0||height<=0)return
        canvas.save()
        canvas.scale(width/400f,height/320f)
        fun fill(hex:Int){paint.color=rgb(hex);paint.style=Paint.Style.FILL}
        fun outline(hex:Int,px:Float){
            paint.color=rgb(hex);paint.style=Paint.Style.STROKE;paint.strokeWidth=px
            paint.strokeJoin=Paint.Join.ROUND;paint.strokeCap=Paint.Cap.ROUND
        }
        fun oval(x:Float,y:Float,rx:Float,ry:Float,hex:Int){
            fill(hex);canvas.drawOval(x-rx,y-ry,x+rx,y+ry,paint)
        }
        fun path(hex:Int,width:Float=0f,build:Path.()->Unit){
            route.reset();route.build()
            if(width>0f)outline(hex,width) else fill(hex)
            canvas.drawPath(route,paint)
        }
        fun line(x:Float,y:Float,ex:Float,ey:Float,hex:Int,px:Float){
            outline(hex,px);canvas.drawLine(x,y,ex,ey,paint)
        }
        fun text(x:Float,y:Float,jp:String,en:String,size:Float,hex:Int,center:Boolean=false){
            fill(hex);paint.textSize=size;paint.typeface=Typeface.DEFAULT_BOLD
            paint.textAlign=if(center)Paint.Align.CENTER else Paint.Align.LEFT
            canvas.drawText(if(japanese)jp else en,x,y,paint)
            paint.textAlign=Paint.Align.LEFT
        }
        fill(0x236574);canvas.drawRoundRect(0f,0f,400f,320f,24f,24f,paint)
        oval(atlasX(24f),atlasY(23f),105f,62f,0x388d92)
        oval(atlasX(21f),atlasY(22f),85f,45f,0x54a8a4)
        outline(0x79b5ad,10f);canvas.drawPath(coastInk.shore,paint)
        outline(0xf1d6a0,4f);canvas.drawPath(coastInk.shore,paint)
        fill(0xa8bd7f);canvas.drawPath(coastInk.land,paint)
        canvas.save()
        canvas.clipPath(coastInk.land)
        path(0x729276){
            moveTo(88f,67f);cubicTo(125f,48f,172f,43f,208f,53f)
            cubicTo(175f,72f,147f,99f,135f,136f)
            cubicTo(121f,176f,86f,209f,72f,226f)
            cubicTo(43f,191f,27f,121f,88f,67f);close()
        }
        path(0x728274,3.1f){
            moveTo(64f,207f);cubicTo(32f,154f,45f,109f,85f,77f)
            cubicTo(111f,52f,130f,46f,157f,41f)
        }
        path(0x879b87,2f){
            moveTo(81f,214f);cubicTo(49f,167f,63f,123f,91f,92f)
            cubicTo(107f,67f,148f,56f,165f,50f)
        }
        // Forest fringe on the start side; the open northern pasture is not built at arrival.
        for((i,v) in listOf(67f to 116f,84f to 110f,100f to 125f,55f to 136f,77f to 148f,
            94f to 166f,109f to 153f,63f to 189f,83f to 199f,109f to 212f,126f to 191f).withIndex()){
            val (x,y)=v;val h=9f+(i%3)*2
            line(x,y+4f,x,y+9f,0x725642,2f)
            path(if(i%3==0)0x486f58 else 0x366653){
                moveTo(x,y-h);lineTo(x-6f,y+5f);lineTo(x+6f,y+5f);close()
            }
        }
        path(0xb8ce85){
            moveTo(224f,67f);cubicTo(265f,65f,291f,82f,306f,107f)
            cubicTo(269f,106f,234f,114f,212f,132f)
            cubicTo(203f,108f,207f,82f,224f,67f);close()
        }
        for(i in 0..13){
            val x=236f+(i*11%57);val y=88f+(i*17%19)
            oval(x,y,1.4f,1.4f,if(i%2==0)0xffe5ae else 0xe8c4ba)
        }
        canvas.restore()
        // The water reaches (including source and mouth) are the same as the world renderer.
        val waterways=IslandRiver.toSea+IslandRiver.creek+IslandRiver.toSource
        fun waterReach(reach:IslandRiver.Reach,stroke:Int,px:Float){
            val a=reach.start
            val b=reach.end
            line(atlasX((a.bank.left+a.bank.right)/2f),atlasY(a.d),
                atlasX((b.bank.left+b.bank.right)/2f),atlasY(b.d),stroke,px)
        }
        waterways.forEach{waterReach(it,0x6a806e,13f)}
        waterways.forEach{waterReach(it,0x2c7a87,7f)}
        waterways.forEach{waterReach(it,0x9ad5cb,3f)}
        val source=IslandRiver.toSource.lastOrNull()?.end
        if(source!=null)oval(atlasX((source.bank.left+source.bank.right)/2),atlasY(source.d),3f,3f,0xf2eee1)
        val bridge=mapState?.crossing?:0
        val river=IslandSurface.origin(HouseZone.RIVER)
        val d=river.d+IslandNavigation.BRIDGE_D
        val bank=IslandRiver.creek.firstNotNullOfOrNull{it.bank(d)}
        val bx=atlasX(if(bank==null)river.x else (bank.left+bank.right)*.5f)
        val by=atlasY(d)
        line(bx-15f,by,bx-7f,by,0xaf8151,2.4f)
        line(bx+7f,by,bx+15f,by,0xaf8151,2.4f)
        if(bridge==2){
            line(bx-14f,by+1f,bx+14f,by+1f,0x624935,8f)
            line(bx-14f,by,bx+14f,by,0xdbac6b,4f)
        }else if(bridge==1||bridge==3){
            line(bx-14f,by,bx-3f,by,if(bridge==3)0xa96756 else 0xbd8b52,4f)
            if(bridge==3)line(bx+5f,by,bx+14f,by,0xa96756,4f)
        }else{
            oval(bx-2f,by,1.7f,1.7f,0xf8d19d)
            oval(bx+2f,by,1.7f,1.7f,0xf8d19d)
        }
        fun wave(x:Float,y:Float){
            path(0x95cbc4,1f){moveTo(x,y);quadTo(x+5f,y-2f,x+10f,y);quadTo(x+15f,y+2f,x+20f,y)}
        }
        for((x,y) in listOf(16f to 87f,38f to 66f,215f to 20f,281f to 46f,330f to 243f,253f to 270f,
            100f to 286f,16f to 233f,295f to 187f,243f to 204f))wave(x,y)
        // Off the opening, staggered rocks and surf separate bay navigation from the outer sea.
        for(i in 0..6){
            val x=343f+(i%2)*9;val y=143f+i*11
            oval(x,y+3f,8f,4f,0x92c5b9)
            path(0x576b67){moveTo(x-7f,y+2f);lineTo(x-4f,y-5f);lineTo(x+3f,y-7f);lineTo(x+8f,y+2f);close()}
        }
        for(i in 0..9){
            val q=i/9f
            val x=214f+q*63f;val y=227f-20f*kotlin.math.sin(q*3.14159f)
            oval(x,y,1.65f,1.65f,0xecfbf1)
        }
        // Mouth drawn in the cliff on the water side, not on the north ridge.
        oval(278f,228f,12f,7f,0x747d6e)
        oval(277f,229f,6f,4.2f,0x25454d)
        IslandRoutes.markers.forEach { m ->
            val (x,y)=key(m.zone)
            val (ax,ay)=atlasAnchor(m.zone)
            // Coast/river geometry is sampled above; links are just label call-outs.
            line(ax,ay,x*400f,y*320f,0x5b7767,1.1f)
            oval(ax,ay,2.8f,2.8f,0xfff8e7)
            if(m.zone in trail){
                outline(0xf8e0ac,1.4f);canvas.drawCircle(ax,ay,5.4f,paint)
            }
        }
        text(163f,23f,"三日月島","Crescent Isle",13f,0xf0fbef,true)
        text(270f,67f,"北の原っぱ","North meadow",11f,0x35554a,true)
        text(265f,171f,"内湾・舟釣り","Bay fishing",11f,0xedfff5,true)
        text(293f,247f,"海食洞","Sea cave",10f,0x294b43,true)
        text(369f,178f,"外海","Sea",10f,0xeefff2,true)
        text(360f,135f,"岩礁","Reef",10f,0xeefff2,true)
        text(bx,by+15f,when(bridge){2->"橋";3->"橋・破損";else->"橋の候補地"},
            when(bridge){2->"Bridge";3->"Bridge damaged";else->"Bridge site"},9.4f,0x4c452d,true)
        text(369f,42f,"北","N",11f,0xf0fbef,true)
        path(0xf0fbef){moveTo(369f,46f);lineTo(364f,58f);lineTo(374f,58f);close()}
        line(30f,294f,49f,294f,0xdbac6b,3f)
        text(53f,298f,"橋を架けて対岸へ","Bridge to far bank",9.6f,0xf3f7e5)
        for(i in 0..3)oval(198f+i*5f,294f,1.4f,1.4f,0xf3f7e5)
        text(219f,298f,"舟で海食洞へ","Boat to sea cave",9.6f,0xf3f7e5)
        text(200f,311f,"位置関係の目安","Schematic overview",8.2f,0xb4ddd8,true)
        canvas.restore()
    }
}
