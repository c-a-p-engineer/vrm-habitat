package io.github.capengineer.vrmhabitat

/** Forest thickets use the same stem centres for meshes and walking footprints. */
internal object IslandBamboo {
    const val STOCK_CAP = 3
    val centers = listOf(RoomPoint(4.56f,9.62f), RoomPoint(-4.72f,11.47f))
    val approach = RoomPoint(3.66f,9.64f)
    data class Stem(val x:Float,val d:Float,val h:Float,val radius:Float,val hue:Int)
    private val offsets = listOf(
        Stem(-.25f,-.27f,1.63f,.050f,0x6b9654),
        Stem(.18f,-.29f,2.25f,.061f,0x8eac59),
        Stem(-.41f,.14f,2.06f,.056f,0x7ba556),
        Stem(-.01f,.09f,2.48f,.064f,0x66964e),
        Stem(.47f,.12f,1.78f,.047f,0x9bab5e),
        Stem(.24f,.48f,2.33f,.059f,0x79a355),
        Stem(-.16f,.43f,1.89f,.054f,0x5f8c4a)
    )
    val stems = centers.flatMap { center -> offsets.map { it.copy(x=center.x+it.x,d=center.d+it.d) } }
}
