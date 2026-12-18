package io.github.capengineer.vrmhabitat

/** Shared geometry and water occupancy, sea mouth → established creek → mountain spring. */
internal object IslandRiver {
    data class Bank(val left:Float,val right:Float)
    data class Row(val d:Float,val bank:Bank,val elevation:Float=.012f)
    data class Reach(val start:Row,val end:Row) {
        fun bank(d:Float):Bank? {
            if(d<start.d||d>end.d)return null
            val u=(d-start.d)/(end.d-start.d)
            return Bank(start.bank.left+(end.bank.left-start.bank.left)*u,start.bank.right+(end.bank.right-start.bank.right)*u)
        }
    }
    private val at=IslandSurface.origin(HouseZone.RIVER)
    private fun row(x:Float,d:Float,width:Float,y:Float=.012f)=Row(d,Bank(x-width*.5f,x+width*.5f),y)
    private fun creekRow(i:Int,width:Float)=Row(at.d+2f+i*.88f,Bank(
        at.x+IslandNavigation.riverBank(i),at.x+IslandNavigation.riverBank(i)+width))
    val creek=(0..28).map{ i->
        val width=IslandNavigation.riverWidth(i)
        Reach(creekRow(i,width),creekRow(i+1,width))
    }
    val toSea=listOf(
        row(-8.05f,20.80f,1.45f,-.008f),
        row(-9.75f,21.72f,1.20f),
        row(-10.42f,23.19f,1.36f),
        row(-11.13f,24.61f,1.35f),
        creek.first().start
    ).zipWithNext(::Reach)
    val toSource=listOf(
        creek.last().end,
        row(-14.20f,54.20f,1.02f),
        row(-12.26f,55.40f,.92f),
        row(-10.10f,56.06f,.84f),
        row(-8.70f,56.32f,.71f,.045f),
        row(-7.77f,56.49f,.60f,.28f),
        row(-7.15f,56.68f,.48f,.72f)
    ).zipWithNext(::Reach)
    // Garden watershed: spring → pond → ocean. The renderer and land mask share these reaches.
    private val garden=IslandSurface.origin(HouseZone.GARDEN)
    val gardenStream=listOf(
        row(-7.80f,19.65f,.58f,-.008f),
        row(-9.85f,19.80f,.44f,.014f),
        row(-11.62f,19.96f,.39f,.014f),
        row(garden.x+IslandNavigation.POND_X,garden.d+IslandNavigation.POND_D,.48f,.014f),
        row(-14.24f,21.30f,.40f,.014f),
        row(-14.50f,22.93f,.34f,.021f),
        row(-14.98f,24.29f,.29f,.052f)
    ).zipWithNext(::Reach)
    val extensions=toSea+toSource+gardenStream
    fun isExtensionWater(p:RoomPoint,padding:Float):Boolean=extensions.any {
        val bank=it.bank(p.d)
        bank!=null&&p.x>=bank.left-padding&&p.x<=bank.right+padding
    }
}
