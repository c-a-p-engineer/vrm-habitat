package io.github.capengineer.vrmhabitat

import kotlin.math.roundToInt

/** Independent choices emerge from preferences, not a permanent class or save switch. */
internal object IslandVocation {
    enum class Leaning { FARMER, HUNTER, CRAFTER }

    data class Profile(val farmer:Int,val hunter:Int,val crafter:Int) {
        fun weight(leaning:Leaning):Int=when(leaning) {
            Leaning.FARMER->farmer
            Leaning.HUNTER->hunter
            Leaning.CRAFTER->crafter
        }
        val leaning:Leaning get()=Leaning.entries.maxBy(::weight)

        /** A gentle bias, applied only after the planner has admitted a valid action. */
        fun bonus(task:IslandSandbox.Task):Int =
            family(task)?.let{((weight(it)-10)*.83f).roundToInt().coerceIn(-3,11)}?:0
    }

    private const val BLOCK=16L

    fun profile(state:IslandSandbox.State):Profile {
        val segment=state.count/BLOCK
        val t0=(state.count%BLOCK)/BLOCK.toFloat()
        val t=t0*t0*(3f-2f*t0)
        val experience=IntArray(Leaning.entries.size)
        val repeats=IntArray(IslandSandbox.Task.entries.size)
        for(entry in state.journal.takeLast(18)) {
            if(repeats[entry.task.ordinal]++>=2)continue
            family(entry.task)?.let{experience[it.ordinal]++}
        }
        fun affinity(role:Leaning):Int {
            val i=role.ordinal
            val legacy=6+draw(state.seed,1_102L+i*37,10)
            val a=draw(state.seed,2_101L+segment*109+i*29,10)-4
            val b=draw(state.seed,2_101L+(segment+1)*109+i*29,10)-4
            return (legacy+(a+(b-a)*t).roundToInt()+experience[i].coerceAtMost(6)).coerceIn(2,24)
        }
        return Profile(affinity(Leaning.FARMER),affinity(Leaning.HUNTER),affinity(Leaning.CRAFTER))
    }

    private fun draw(seed:Long,salt:Long,bound:Int):Int {
        var z=seed+salt*-7046029254386353131L
        z=(z xor (z ushr 30))*-4658895280553007687L
        z=(z xor (z ushr 27))*-7723592293110705685L
        return Math.floorMod(z xor (z ushr 31),bound.toLong()).toInt()
    }

    private fun family(task:IslandSandbox.Task):Leaning? = when(task) {
        IslandSandbox.Task.PLANT,IslandSandbox.Task.FARM,IslandSandbox.Task.TILL_PLOT,
        IslandSandbox.Task.SOW_PLOT,IslandSandbox.Task.HARVEST_PLOT,IslandSandbox.Task.FEED_COW,
        IslandSandbox.Task.GATHER_GRASS,IslandSandbox.Task.DRY_HAY->Leaning.FARMER
        IslandSandbox.Task.FISH,IslandSandbox.Task.BOAT_FISH,IslandSandbox.Task.MAKE_BOW,
        IslandSandbox.Task.GATHER_CRAB,IslandSandbox.Task.GATHER_BIRD,IslandSandbox.Task.COOK_GAME->Leaning.HUNTER
        IslandSandbox.Task.CUT_STAKES,IslandSandbox.Task.GATHER_BAMBOO,IslandSandbox.Task.MAKE_KNIFE,
        IslandSandbox.Task.SAW_PLANKS,IslandSandbox.Task.BUILD_STOVE,IslandSandbox.Task.BUILD_DOCK,
        IslandSandbox.Task.BUILD_BOAT,IslandSandbox.Task.HUT_UPGRADE,IslandSandbox.Task.GATHER_CLAY->Leaning.CRAFTER
        else->null
    }
}
