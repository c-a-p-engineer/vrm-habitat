package io.github.capengineer.vrmhabitat

import android.content.Context
import android.net.Uri
import android.util.AtomicFile
import java.io.File

object ModelStore {
    private fun file(context: Context) = AtomicFile(File(context.filesDir,"selected.vrm"))
    @Synchronized fun load(context: Context): Geometry? = try {
        file(context).openRead().use { VrmGeometry.parse(VrmGeometry.readBytes(it)) }
    } catch (_: Exception) { null }

    @Synchronized fun select(context: Context, uri: Uri, progress: (Int) -> Unit = {}): Geometry {
        val data = context.contentResolver.openInputStream(uri)?.use { VrmGeometry.readBytes(it, progress) }
            ?: error("Cannot open model")
        progress(101)
        val geometry = VrmGeometry.parse(data)
        val f=file(context)
        val out=f.startWrite()
        try { out.write(data);f.finishWrite(out) }
        catch(e:Exception){f.failWrite(out);throw e}
        return geometry
    }
}
