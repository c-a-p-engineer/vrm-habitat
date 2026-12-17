package io.github.capengineer.vrmhabitat

internal object IslandChopMotion {
    const val PERIOD_MS=980L
    data class Frame(val shoulder:Float,val elbow:Float,val toolTilt:Float,val wind:Float,val hit:Boolean,
        val torsoPitch:Float=0f)
    private fun smooth(v:Float)=v.coerceIn(0f,1f).let{it*it*(3f-2f*it)}
    private fun mix(a:Float,b:Float,t:Float)=a+(b-a)*t
    fun at(ms:Long):Frame {
        val t=(ms.coerceAtLeast(0)%PERIOD_MS)/PERIOD_MS.toFloat()
        val (from,to,w)=when {
            t<.48f -> Triple(REST,WIND,smooth(t/.48f))
            t<.57f -> Triple(WIND,WIND,0f)
            t<.72f -> Triple(WIND,STRIKE,smooth((t-.57f)/.15f))
            t<.80f -> Triple(STRIKE,STRIKE,0f)
            else -> Triple(STRIKE,REST,smooth((t-.80f)/.20f))
        }
        return Frame(mix(from.shoulder,to.shoulder,w),mix(from.elbow,to.elbow,w),
            mix(from.toolTilt,to.toolTilt,w),mix(from.wind,to.wind,w),t>=.72f&&t<.80f,
            mix(from.torsoPitch,to.torsoPitch,w))
    }
    private val REST=Frame(-23f,-26f,-16f,0f,false,0f)
    private val WIND=Frame(-111f,-42f,68f,1f,false,-5f)
    private val STRIKE=Frame(-48f,-11f,-56f,0f,false,10f)
}
