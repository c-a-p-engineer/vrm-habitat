package io.github.capengineer.vrmhabitat

import android.content.Context

internal object IslandBadges {
    private val names=linkedMapOf(
        "LEAF_SHELTER" to ("葉っぱの雨よけ" to "A roof of leaves"),
        "FIRST_FIRE" to ("最初の火" to "The first flame"),
        "MAKE_AXE" to ("島で作った最初の斧" to "First island axe"),
        "ROOF" to ("小屋ができた" to "A proper home"),
        "PLANT" to ("はじめての植樹" to "The first sapling"),
        "HUT_UPGRADE" to ("小屋を増築した" to "Room to grow"),
        "CAVE_DIG" to ("洞窟を切り開いた" to "Into the cave"),
        "BUILD_BOAT" to ("はじめての舟" to "The first boat"),
        "BOAT_FISH" to ("沖で釣った一匹" to "An offshore catch"),
        "COOK_FISH" to ("魚のごちそう" to "Fish for supper"))
    private fun prefs(context:Context)=context.getSharedPreferences("island-achievements",Context.MODE_PRIVATE)
    fun earned(context:Context,state:IslandSandbox.State):List<Pair<String,String>>{
        val recorded=prefs(context).getStringSet("earned",emptySet()).orEmpty()
        val legacy=buildSet{
            if(state.axe)add("MAKE_AXE")
            if(state.houseStage>=3)add("ROOF")
            if(state.shelter)add("LEAF_SHELTER")
            if(state.hearth)add("FIRST_FIRE")
            if(state.replanted>0)add("PLANT")
            if(state.upgraded)add("HUT_UPGRADE")
            if(state.caveStage>0)add("CAVE_DIG")
            if(state.boat)add("BUILD_BOAT")
        }
        return names.filterKeys{it in recorded||it in legacy}.values.toList()
    }
    @Synchronized fun record(context:Context,before:IslandSandbox.State,after:IslandSandbox.State):Pair<String,String>?{
        if(after.count!=before.count+1L)return null
        val id=after.journal.lastOrNull()?.task?.name?:return null
        val badge=names[id]?:return null
        val progressed=when(id){
            "LEAF_SHELTER" -> !before.shelter&&after.shelter
            "FIRST_FIRE" -> !before.hearth&&after.hearth
            "MAKE_AXE" -> !before.axe&&after.axe
            "ROOF" -> before.houseStage<3&&after.houseStage==3
            "PLANT" -> before.replanted<after.replanted
            "HUT_UPGRADE" -> !before.upgraded&&after.upgraded
            "CAVE_DIG" -> before.caveStage<after.caveStage
            "BUILD_BOAT" -> !before.boat&&after.boat
            "BOAT_FISH" -> before.rawFish<after.rawFish
            "COOK_FISH" -> before.food<after.food
            else -> false
        }
        if(!progressed)return null
        val p=prefs(context)
        val old=p.getStringSet("earned",emptySet()).orEmpty()
        if(id in old)return null
        p.edit().putStringSet("earned",old+id).apply()
        return badge
    }
}
