package io.github.capengineer.vrmhabitat

import android.content.Context

/** Completed ambient vignettes only; catalog previews never write here. */
internal object IslandVignetteLog {
    data class Entry(val id:String,val day:Int,val minute:Int)
    private const val FILE="island_vignette_log_v1"
    private const val KEY="recent"
    private const val MAX=20
    fun read(context:Context):List<Entry> = context.getSharedPreferences(FILE,Context.MODE_PRIVATE).getString(KEY,null).orEmpty()
        .lineSequence().mapNotNull { line ->
            val x=line.split('|')
            if(x.size!=3||!x[0].matches(Regex("[a-z]+_[0-9]{2}")))null
            else x[1].toIntOrNull()?.let{day->x[2].toIntOrNull()?.takeIf{it in 0..1439}?.let{Entry(x[0],day,it)}}
        }.take(MAX).toList()
    @Synchronized fun record(context:Context,event:IslandVignettes.Event,day:Int,minute:Int) {
        val entries=(listOf(Entry(event.id,day,Math.floorMod(minute,1440)))+read(context)).take(MAX)
        context.getSharedPreferences(FILE,Context.MODE_PRIVATE).edit()
            .putString(KEY,entries.joinToString("\n"){"${it.id}|${it.day}|${it.minute}"}).apply()
    }
}
