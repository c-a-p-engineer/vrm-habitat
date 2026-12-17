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
        row(4.32f,15.35f,2.70f,.031f),
        row(5.65f,16.60f,2.23f),
        row(7.75f,18.25f,1.75f),
        row(10.28f,21.17f,1.58f),
        row(11.80f,23.26f,1.33f),
        creek.first().start
    ).zipWithNext(::Reach)
    val toSource=listOf(
        creek.last().end,
        row(8.69f,53.24f,1.08f),
        row(7.17f,55.80f,.92f),
        row(5.14f,57.71f,.82f),
        row(3.17f,59.65f,.75f,.025f),
        row(2.40f,60.30f,.72f,.055f),
        row(1.20f,60.58f,.56f,.51f),
        row(.65f,60.83f,.49f,1.89f),
        row(.58f,61.07f,.42f,1.907f)
    ).zipWithNext(::Reach)
    val extensions=toSea+toSource
    fun isExtensionWater(p:RoomPoint,padding:Float):Boolean=extensions.any {
        val bank=it.bank(p.d)
        bank!=null&&p.x>=bank.left-padding&&p.x<=bank.right+padding
    }
}
