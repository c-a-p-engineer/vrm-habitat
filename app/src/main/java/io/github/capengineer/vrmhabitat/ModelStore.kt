package io.github.capengineer.vrmhabitat

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.io.FileNotFoundException

enum class BuiltInModel(val asset: String, val japanese: String, val english: String) {
    CAT("cat.vrm", "お月見ねこ", "Moon Mochi Cat"),
    RABBIT("rabbit.vrm", "桃色うさぎ", "Peach Bunny"),
    SLIME("slime.vrm", "空色スライム", "Sky Sprout Slime");
}

object ModelStore {
    private const val CUSTOM = "custom"
    private const val SOURCE = "source"
    private fun file(context: Context) = AtomicFile(File(context.filesDir,"selected.vrm"))
    private fun prefs(context: Context) = context.getSharedPreferences("habitat_model", Context.MODE_PRIVATE)

    // Preserve installed versions' imported model. Clean installs start with the bundled cat.
    private fun source(context: Context): String = prefs(context).getString(SOURCE, null)
        ?: if (hasCustom(context)) CUSTOM else BuiltInModel.CAT.name

    @Synchronized fun hasCustom(context: Context): Boolean =
        try {
            file(context).openRead().use { true }
        } catch (_: FileNotFoundException) {
            false
        }
    @Synchronized fun activeBuiltIn(context: Context): BuiltInModel? =
        source(context).let { key ->
            if (key == CUSTOM) null else BuiltInModel.entries.firstOrNull { it.name == key } ?: BuiltInModel.CAT
        }

    private fun readBuiltIn(context: Context, model: BuiltInModel): Geometry =
        context.assets.open("mascots/${model.asset}").use {
            VrmGeometry.parse(VrmGeometry.readBytes(it, maxBytes = 2 * 1024 * 1024))
        }

    private fun readCustom(context: Context): Geometry {
        val budget=VrmImportBudget.available()
        return file(context).openRead().use {
            VrmGeometry.parse(VrmGeometry.readBytes(it,heapBudget=budget),heapBudget=budget)
        }
    }

    private fun setSource(context: Context, key: String) {
        check(prefs(context).edit().putString(SOURCE, key).commit()) { "Cannot save model selection" }
    }

    @Synchronized fun load(context: Context): Geometry? {
        val chosen = source(context)
        return try {
            if (chosen == CUSTOM) readCustom(context)
            else readBuiltIn(context, BuiltInModel.entries.firstOrNull { it.name == chosen } ?: BuiltInModel.CAT)
        } catch (_: Exception) {
            runCatching { readBuiltIn(context, BuiltInModel.CAT) }.getOrNull()
        }
    }

    @Synchronized fun selectBuiltIn(context: Context, model: BuiltInModel): Geometry =
        readBuiltIn(context, model).also { setSource(context, model.name) }

    @Synchronized fun selectSavedCustom(context: Context): Geometry =
        readCustom(context).also { setSource(context, CUSTOM) }

    @Synchronized fun select(context: Context, uri: Uri, progress: (Int) -> Unit = {}): Geometry {
        val budget=VrmImportBudget.available()
        val data = context.contentResolver.openInputStream(uri)?.use { VrmGeometry.readBytes(it, progress, heapBudget=budget) }
            ?: error("Cannot open model")
        progress(101)
        val geometry = VrmGeometry.parse(data,heapBudget=budget)
        val f=file(context)
        val out=f.startWrite()
        try { out.write(data);f.finishWrite(out) }
        catch(e:Exception){f.failWrite(out);throw e}
        setSource(context, CUSTOM)
        return geometry
    }
}
