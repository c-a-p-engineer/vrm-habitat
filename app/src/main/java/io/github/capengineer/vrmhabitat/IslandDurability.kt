package io.github.capengineer.vrmhabitat

/** Island condition; uses only visible elapsed time and completed work, never wall time. */
internal object IslandDurability {
    const val ROOF_WEAR_MAX=1_200_000
    const val BRIDGE_WEAR_MAX=1_500_000
    const val AXE_HITS_MAX=12
    private const val BRIDGE_WARNING=750_000
    private const val BRIDGE_CROSS_WEAR=42_000

    data class Wear(val roof:Int=0,val bridge:Int=0,val axe:Int=0) {
        val roofLeaking get()=roof>=ROOF_WEAR_MAX
        val bridgeWarning get()=bridge>=BRIDGE_WARNING
        val bridgeClosed get()=bridge>=BRIDGE_WEAR_MAX
        val axeDull get()=axe>=AXE_HITS_MAX

        fun weather(dtMs:Int,storm:Boolean,roofBuilt:Boolean,bridgeBuilt:Boolean,bridgeOccupied:Boolean=false):Wear {
            val wet=dtMs.coerceIn(0,200)*(if(storm)3 else 1)
            if(wet==0)return this
            val roofNext=if(roofBuilt)(roof+wet).coerceAtMost(ROOF_WEAR_MAX)else roof
            // Do not close a usable deck under the resident during an active crossing.
            val bridgeMax=if(bridgeOccupied&&!bridgeClosed) BRIDGE_WEAR_MAX-1 else BRIDGE_WEAR_MAX
            val bridgeNext=if(bridgeBuilt)(bridge+wet).coerceAtMost(bridgeMax)else bridge
            return if(roofNext==roof&&bridgeNext==bridge)this else copy(roof=roofNext,bridge=bridgeNext)
        }

        fun crossed()=copy(bridge=(bridge+BRIDGE_CROSS_WEAR).coerceAtMost(BRIDGE_WEAR_MAX))
        fun chopHit()=copy(axe=(axe+1).coerceAtMost(AXE_HITS_MAX))
        fun repairRoof()=copy(roof=0)
        fun repairBridge()=copy(bridge=0)
        fun mendAxe()=copy(axe=0)
    }
}
