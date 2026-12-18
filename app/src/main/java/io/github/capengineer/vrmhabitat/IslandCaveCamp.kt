package io.github.capengineer.vrmhabitat

/** Reuses the protected cave interior; no scene entrance or new save field. */
internal object IslandCaveCamp {
    val bed=RoomPoint(.33f,8.18f)
    fun canApproach(returning:Boolean,offLand:Boolean)=!returning&&!offLand
    fun useBed(state:IslandSandbox.State,scheduledRest:Boolean,rain:Boolean,dark:Boolean,fitsDryCabin:Boolean):Boolean {
        if(fitsDryCabin||!(scheduledRest||(rain&&dark)))return false
        val hasHouse=state.houseStage>=3&&state.site!=null
        return !hasHouse||(rain&&state.roofLeaks)
    }
}
