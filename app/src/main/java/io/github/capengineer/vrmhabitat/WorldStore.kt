package io.github.capengineer.vrmhabitat

import android.content.Context

internal class WorldStore(context:Context){
    private val config=context.getSharedPreferences("world_settings",Context.MODE_PRIVATE)
    private val progress=context.getSharedPreferences("craft_progress",Context.MODE_PRIVATE)
    private val islands=context.getSharedPreferences("block-island",Context.MODE_PRIVATE)
    fun provisions()=synchronized(writer){IslandProvisions.decode(islands.getString("provisions",null))}
    fun saveProvisions(state:IslandProvisions.State)=synchronized(writer){
        islands.edit().putString("provisions",IslandProvisions.encode(state)).apply()
    }
    fun mode()=CraftWorld.Mode.EMPTY
    fun sandbox():IslandSandbox.State=synchronized(writer){
        IslandSandbox.decode(islands.getString("run",null))?:IslandSandbox.start(emptyIslandSeed)
    }
    fun pinSandbox(state:IslandSandbox.State)=synchronized(writer){
        if(!islands.contains("run"))islands.edit().putString("run",IslandSandbox.encode(state)).apply()
    }
    fun saveSandbox(expected:IslandSandbox.State,state:IslandSandbox.State):IslandSandbox.State=synchronized(writer){
        val current=sandbox()
        if(current!=expected)return@synchronized current
        if(state!=current)islands.edit().putString("run",IslandSandbox.encode(state)).apply()
        state
    }
    fun founding(mode:CraftWorld.Mode):IslandFounding.State?=synchronized(writer){
        val key="founding_"+mode.name
        if(progress.getString(key,null)=="legacy")return@synchronized null
        IslandFounding.decode(progress.getString(key,null))?.let{return@synchronized it}
        val old=progress.contains(mode.name)||(mode==CraftWorld.Mode.EMPTY&&progress.contains("settlement"))
        if(old){progress.edit().putString(key,"legacy").apply();return@synchronized null}
        val fresh=IslandFounding.start(java.util.Random().nextLong(),mode==CraftWorld.Mode.HOME)
        progress.edit().putString(key,IslandFounding.encode(fresh)).apply()
        fresh
    }
    fun saveFounding(mode:CraftWorld.Mode,expected:IslandFounding.State,state:IslandFounding.State):IslandFounding.State=synchronized(writer){
        val current=founding(mode)?:return@synchronized expected
        if(current!=expected)return@synchronized current
        val tx=progress.edit().putString("founding_"+mode.name,IslandFounding.encode(state))
        if(!state.hasHome&&expected.phase==IslandFounding.Phase.CHOP&&state.phase==IslandFounding.Phase.HOUSE&&!progress.contains(mode.name)){
            val first=CraftWorld.start(mode).copy(project=CraftWorld.Project.FLOOR,act=CraftWorld.Act.CRAFT,wood=true,stone=true)
            tx.putString(mode.name,CraftWorld.encode(first))
        }
        tx.apply()
        state
    }
    fun region()=FieldTravel.selection(config.getString("world_region","auto"))
    fun settlement()=IslandSettlement.decode(progress.getString("settlement",null),progress.contains(CraftWorld.Mode.EMPTY.name))
    fun saveSettlement(expected:IslandSettlement.State,state:IslandSettlement.State):IslandSettlement.State=synchronized(writer){
        val current=settlement()
        if(current!=expected)return@synchronized current
        val tx=progress.edit().putString("settlement",IslandSettlement.encode(state))
        if(state.phase==IslandSettlement.Phase.READY&&expected.surveying&&!progress.contains(CraftWorld.Mode.EMPTY.name)){
            val first=CraftWorld.start(CraftWorld.Mode.EMPTY).copy(project=CraftWorld.Project.FLOOR,
                act=CraftWorld.Act.CRAFT,wood=true,stone=true)
            tx.putString(CraftWorld.Mode.EMPTY.name,CraftWorld.encode(first))
        }
        tx.apply()
        state
    }
    fun load(mode:CraftWorld.Mode)=CraftWorld.decode(progress.getString(mode.name,null))
        ?.takeIf{it.mode==mode}?:CraftWorld.start(mode)
    fun save(expected:CraftWorld.State,state:CraftWorld.State):CraftWorld.State=synchronized(writer){
        val current=load(state.mode)
        if(current!=expected)return@synchronized current
        if(state!=current)progress.edit().putString(state.mode.name,CraftWorld.encode(state)).apply()
        state
    }
    private companion object { val writer=Any();val emptyIslandSeed=java.util.Random().nextLong() }
}
