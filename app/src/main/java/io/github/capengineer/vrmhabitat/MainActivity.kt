package io.github.capengineer.vrmhabitat

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.concurrent.Executors

class MainActivity : Activity() {
    private val worker = Executors.newSingleThreadExecutor()
    private lateinit var status: TextView
    private lateinit var choose: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val density = resources.displayMetrics.density
        val pad = (24 * density).toInt()
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }
        val scroll = ScrollView(this).apply { addView(content) }
        scroll.setOnApplyWindowInsetsListener { v, insets ->
            @Suppress("DEPRECATION")
            v.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
            insets
        }
        fun label(res: Int, size: Float) = TextView(this).apply {
            setText(res); textSize = size
            setPadding(0, 0, 0, pad / 2)
            content.addView(this)
        }
        label(R.string.app_name, 30f)
        label(R.string.headline, 20f)
        label(R.string.scaffold_note, 16f)
        choose = Button(this).apply {
            setText(R.string.choose_model)
            setOnClickListener {
                try {
                    @Suppress("DEPRECATION")
                    startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                        addCategory(Intent.CATEGORY_OPENABLE)
                        type = "*/*"
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }, PICK)
                } catch (_: android.content.ActivityNotFoundException) {
                    status.setText(R.string.read_error)
                }
            }
            content.addView(this)
        }
        status = label(R.string.no_model, 16f).apply {
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        setContentView(scroll)
    }

    @Deprecated("Platform Activity result callback; replace with Activity Result API if AndroidX UI is introduced.")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != PICK || resultCode != RESULT_OK) return
        val uri = data?.data ?: return
        choose.isEnabled = false
        status.setText(R.string.checking)
        worker.execute {
            val message = try {
                contentResolver.openInputStream(uri)?.use { input ->
                    val length = GlbHeader.declaredLength(input)
                    if (length == null) getString(R.string.header_bad)
                    else getString(R.string.header_ok, length)
                } ?: getString(R.string.read_error)
            } catch (_: java.io.IOException) {
                getString(R.string.read_error)
            } catch (_: SecurityException) {
                getString(R.string.read_error)
            }
            runOnUiThread {
                if (!isDestroyed && !isFinishing) {
                    status.text = message
                    choose.isEnabled = true
                }
            }
        }
    }

    override fun onDestroy() {
        worker.shutdownNow()
        super.onDestroy()
    }

    companion object { private const val PICK = 42 }
}
