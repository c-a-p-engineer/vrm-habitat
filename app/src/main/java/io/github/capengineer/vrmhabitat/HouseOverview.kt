package io.github.capengineer.vrmhabitat

import android.app.AlertDialog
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
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt

/** A schematic room picker. It changes the preview only when a room is selected. */
internal object HouseOverview {
    private fun Context.dp(v: Int) = (v * resources.displayMetrics.density).roundToInt()
    private fun color(hex: String) = Color.parseColor(hex)

    private fun Context.panel(fill: String, border: String, radius: Int) =
        GradientDrawable().apply {
            setColor(color(fill))
            setStroke(dp(1), color(border))
            cornerRadius = dp(radius).toFloat()
        }

    private class Cutaway(context: Context) : View(context) {
        private val ink = Paint(Paint.ANTI_ALIAS_FLAG)
        init { importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO }
        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            canvas.save()
            val scale = minOf(width / 300f, height / 112f)
            canvas.translate((width - 300 * scale) / 2, (height - 112 * scale) / 2)
            canvas.scale(scale, scale)
            fun iso(x: Float, z: Float, y: Float = 0f) =
                (130 + x * 18 - z * 12) to (28 + x * 5 + z * 5 - y * 13)
            fun poly(fill: String, vararg xy: Pair<Float, Float>) {
                val path = Path().apply {
                    moveTo(xy[0].first, xy[0].second)
                    for (v in xy.drop(1)) lineTo(v.first, v.second)
                    close()
                }
                ink.color = color(fill)
                canvas.drawPath(path, ink)
            }
            fun floor(x: Float, z: Float, w: Float, d: Float, fill: String, y: Float = 0f) {
                poly(fill, iso(x,z,y), iso(x+w,z,y), iso(x+w,z+d,y), iso(x,z+d,y))
            }
            fun wall(x: Float, z: Float, w: Float, d: Float, h: Float, fill: String) {
                poly(fill, iso(x,z), iso(x+w,z+d), iso(x+w,z+d,h), iso(x,z,h))
            }
            fun block(x: Float,z: Float,w: Float,d: Float,h: Float,top: String,side: String) {
                wall(x,z+d,w,0f,h,side)
                wall(x+w,z,0f,d,h,side)
                floor(x,z,w,d,top,h)
            }
            floor(0f,0f,6.4f,5.9f,"#EFDFC9")
            floor(.1f,.12f,3f,2.2f,"#DCC6EA")
            floor(3.22f,.12f,3f,2.2f,"#FFE6B9")
            floor(.1f,2.46f,6.14f,2.1f,"#C4DEEF")
            floor(1.5f,4.74f,4.73f,1.05f,"#C7DFAD")
            wall(0f,0f,6.4f,0f,1.55f,"#C2A6A0")
            wall(0f,0f,0f,4.56f,1.55f,"#DEC2B4")
            wall(3.12f,0f,0f,1.5f,1.05f,"#A9859B")
            block(.62f,.45f,1.28f,1.18f,.48f,"#FFF4F7","#B37B9B")
            floor(.78f,.54f,.90f,.28f,"#FFFFFF",.49f)
            block(4.06f,.32f,1.8f,.7f,.8f,"#FFF9ED","#BA8E69")
            floor(4.93f,.47f,.62f,.34f,"#637895",.81f)
            block(.8f,2.71f,2.02f,.64f,.68f,"#EEF3FD","#6B94AA")
            block(3.54f,2.71f,1.03f,.62f,.37f,"#F6E3C5","#A9866E")
            val (tx, ty) = iso(5.3f,5.25f,.62f)
            ink.color = color("#5D905C"); canvas.drawCircle(tx,ty,7f,ink)
            canvas.restore()
        }
    }

    fun show(context: Context, current: HouseZone? = null, onSelect: (HouseZone) -> Unit) {
        with(context) {
            val core = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(18), dp(6), dp(18), dp(14))
            }
            fun caption(label: String) = TextView(this).apply {
                text = label
                textSize = 13f
                setTextColor(color("#4E4654"))
                gravity = Gravity.CENTER
                setPadding(0, dp(8), 0, dp(8))
            }
            core.addView(Cutaway(this), MATCH_PARENT, dp(112))
            core.addView(caption("部屋を選んで近くから見る"), MATCH_PARENT, WRAP_CONTENT)
            val floor = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = panel("#F9F6F1", "#50505B", 16)
                setPadding(dp(7), dp(7), dp(7), dp(7))
            }
            core.addView(floor, MATCH_PARENT, WRAP_CONTENT)
            val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            floor.addView(top, MATCH_PARENT, WRAP_CONTENT)

            val scroll = ScrollView(this).apply {
                isFillViewport = false
                addView(core, MATCH_PARENT, WRAP_CONTENT)
            }
            val dialog = AlertDialog.Builder(this)
                .setTitle("家を見る")
                .setView(scroll)
                .setNegativeButton("閉じる", null)
                .create()

            fun room(zone: HouseZone, label: String, detail: String, fill: String): Button {
                val active = zone == current
                return Button(this, null, android.R.attr.borderlessButtonStyle).apply {
                    val title = if (active) "● $label" else label
                    text = "$title\n$detail"
                    contentDescription = if (active) "$label、現在地、$detail" else "$label、$detail"
                    textSize = 15f
                    setTextColor(color("#22212C"))
                    setTypeface(typeface, if (active) Typeface.BOLD else Typeface.NORMAL)
                    isAllCaps = false
                    gravity = Gravity.CENTER
                    minHeight = dp(72)
                    setPadding(dp(6), dp(8), dp(6), dp(8))
                    background = RippleDrawable(
                        ColorStateList.valueOf(color("#33512C65")),
                        panel(fill, if (active) "#7B3B9D" else "#706676", 10),
                        null
                    )
                    setOnClickListener {
                        dialog.dismiss()
                        onSelect(zone)
                    }
                }
            }

            top.addView(room(HouseZone.BEDROOM, "寝室", "ベッド・窓", "#F3E6F8"),
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginEnd = dp(4) })
            top.addView(room(HouseZone.KITCHEN, "キッチン", "おやつ棚", "#FFF0D7"),
                LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = dp(4) })

            floor.addView(room(HouseZone.LIVING, "リビング", "読書・遊び", "#E3EFFF"),
                LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = dp(8) })
            val passage = caption("玄関  ↓").apply { importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO }
            core.addView(passage, MATCH_PARENT, WRAP_CONTENT)
            core.addView(room(HouseZone.GARDEN, "庭", "外遊び・ひなた", "#E3F4E5"), MATCH_PARENT, WRAP_CONTENT)
            if (current != null) core.addView(caption("● 住人のいる場所"), MATCH_PARENT, WRAP_CONTENT)
            dialog.show()
        }
    }
}
