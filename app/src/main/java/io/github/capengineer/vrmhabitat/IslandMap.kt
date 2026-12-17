package io.github.capengineer.vrmhabitat

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import kotlin.math.atan2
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
    private fun key(m:IslandRoutes.Marker)=IslandSurface.origin(m.zone).let { p ->
        (.52f + p.x*.0135f) to (.77f - p.d*.0125f)
    }
    private var trail:List<HouseZone> = emptyList()
    private val pins=IslandRoutes.markers.map { marker -> TextView(context).apply {
        text=if(japanese)marker.jp else marker.en
        textSize=13f; typeface=Typeface.DEFAULT_BOLD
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
            val label=if(japanese)m.jp else m.en
            pin.isSelected=active
            val suffix=buildList {
                if(m.zone==mapState?.current)add(if(japanese)"最終地点" else "Last location")
                if(m.zone==mapState?.destination)add(if(japanese)"目的地" else "Destination")
                if(m.zone==mapState?.site)add(if(mapState?.shelter==true)if(japanese)"住まい" else "Shelter" else if(japanese)"候補地" else "Camp site")
            }.joinToString("・")
            pin.text=if(suffix.isBlank())label else "$label\n$suffix"
            pin.contentDescription=pin.text
            pin.setTextColor(rgb(if(active)0xffffff else 0x123e34))
            pin.background=RippleDrawable(ColorStateList.valueOf(0x28004d39),
                GradientDrawable().apply{
                    cornerRadius=dp(22).toFloat()
                    setColor(rgb(if(active)0x174e43 else 0xfff8e7))
                    setStroke(dp(1),rgb(if(active)0xc1f5df else 0x749a80))
                },null)
        }
    }
    private fun dp(n:Int)=(n*resources.displayMetrics.density).roundToInt()
    private fun rgb(hex:Int)=hex or Color.BLACK
    override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int){
        val width=resolveSize(dp(360),widthMeasureSpec)
        val zoom=(resources.configuration.fontScale-1.15f).coerceIn(0f,.85f)
        val height=resolveSize(maxOf(dp(252),(width*(.75f+zoom*.27f)).toInt()),heightMeasureSpec)
        val pinWidth=maxOf(dp(48), (width*.235f).toInt())
        val pinHeight=maxOf(dp(48),(height*.17f).toInt())
        pins.forEach { it.measure(MeasureSpec.makeMeasureSpec(pinWidth,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(pinHeight,MeasureSpec.EXACTLY)) }
        setMeasuredDimension(width,height)
    }
    override fun onLayout(changed:Boolean,l:Int,t:Int,r:Int,b:Int){
        pins.forEachIndexed{ index,pin->
            val marker=IslandRoutes.markers[index]
            val x=(key(marker).first*width-pin.measuredWidth/2).toInt().coerceIn(0,maxOf(0,width-pin.measuredWidth))
            val y=(key(marker).second*height-pin.measuredHeight/2).toInt().coerceIn(0,maxOf(0,height-pin.measuredHeight))
            pin.layout(x,y,x+pin.measuredWidth,y+pin.measuredHeight)
        }
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        val w=width.toFloat();val h=height.toFloat()
        if(w<=0f||h<=0f)return
        canvas.save()
        canvas.scale(w/400f,h/320f)
        fun color(hex:Int){paint.color=rgb(hex);paint.style=Paint.Style.FILL}
        fun oval(x:Float,y:Float,rx:Float,ry:Float,hex:Int){color(hex);canvas.drawOval(x-rx,y-ry,x+rx,y+ry,paint)}
        fun polygon(hex:Int,vararg xy:Float){
            route.reset();route.moveTo(xy[0],xy[1]);for(i in 2 until xy.size step 2)route.lineTo(xy[i],xy[i+1]);route.close()
            color(hex);canvas.drawPath(route,paint)
        }
        color(0x9ed9dc);canvas.drawRoundRect(0f,0f,400f,320f,24f,24f,paint)
        for(i in 0..8){
            val x=(i*109%380+9).toFloat();val y=(i*73%300+9).toFloat()
            color(0xd7f2eb);canvas.drawRoundRect(x,y,x+22f,y+2f,1f,1f,paint)
        }
        oval(201f,176f,157f,119f,0x73bdba)
        oval(198f,169f,153f,130f,0xefcd8c)
        oval(196f,159f,142f,117f,0xa6c989)
        oval(170f,118f,96f,59f,0x9abc7c)
        // River visibly goes from the mountain saddle to the beach.
        route.reset();route.moveTo(183f,86f);route.cubicTo(242f,104f,245f,139f,222f,179f)
        route.cubicTo(205f,209f,279f,229f,291f,279f)
        paint.color=rgb(0x5ca6b6);paint.style=Paint.Style.STROKE;paint.strokeWidth=13f
        paint.strokeCap=Paint.Cap.ROUND;canvas.drawPath(route,paint)
        paint.color=rgb(0xa5dde3);paint.strokeWidth=7f;canvas.drawPath(route,paint)
        polygon(0x5b8584,99f,107f,152f,26f,215f,105f)
        polygon(0xe4eee0,128f,64f,152f,26f,182f,63f,160f,56f,153f,68f,139f,57f)
        polygon(0x759891,166f,103f,202f,55f,234f,105f)
        polygon(0xe4eee0,190f,72f,202f,55f,216f,77f,202f,70f)
        color(0x23575b);paint.textSize=11f
        canvas.drawText(if(japanese)"水源" else "Spring",193f,88f,paint)
        canvas.drawText(if(japanese)"河口" else "Estuary",298f,290f,paint)
        for(i in 0..5){
            val x=67f+(i%3)*25f+(i/3)*8f;val y=117f+(i/3)*31f
            polygon(0x487d5f,x-10f,y+18f,x,y-9f,x+10f,y+18f)
            color(0x70492e);canvas.drawRect(x-1.5f,y+18f,x+1.5f,y+22f,paint)
        }
        oval(302f,110f,26f,20f,0x7c8b80);oval(303f,114f,16f,13f,0x315050)
        for(i in 0..4)oval(243f+i*4f,188f+i*1.9f,2.8f,2.1f,0xe8e4bc) // shallow ford
        if((mapState?.crossing?:0)>0){
            color(when(mapState?.crossing){2->0x8b6543;3->0x9e483f;else->0xc78c3b})
            canvas.drawRoundRect(239f,165f,269f,174f,3f,3f,paint)
        }
        val current=trail
        val lookup=IslandRoutes.markers.associateBy{it.zone}
        current.zipWithNext().forEach{ (a,b) ->
            val m=lookup[a]?:return@forEach;val n=lookup[b]?:return@forEach
            val x0=key(m).first*400f;val y0=key(m).second*320f;val ex=key(n).first*400f-x0;val ey=key(n).second*320f-y0
            val angle=Math.toDegrees(atan2(ey,ex).toDouble()).toFloat()+90f
            for(i in 1..8){
                val q=i/9f;val x=x0+ex*q+if(i%2==0)3f else -3f;val y=y0+ey*q
                canvas.save();canvas.rotate(angle,x,y)
                oval(x,y,2.2f,3.5f,0x3b6753)
                canvas.restore()
            }
        }
        color(0x21574e);paint.textSize=13f;paint.typeface=Typeface.DEFAULT_BOLD
        canvas.drawText(if(japanese)"北" else "N",355f,36f,paint)
        polygon(0x21574e,359f,45f,354f,57f,364f,57f)
        canvas.restore()
    }
}
