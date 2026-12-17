package io.github.capengineer.vrmhabitat

import kotlin.math.PI
import kotlin.math.sin

internal object FieldTravel {
    val regions = listOf(HouseZone.GARDEN, HouseZone.FOREST, HouseZone.RIVER, HouseZone.SEA, HouseZone.MOUNTAIN)
    fun selection(raw: String?): HouseZone? = (regions+HouseZone.CAVE).firstOrNull { it.name.equals(raw, ignoreCase = true) }
    fun isOutdoor(zone: HouseZone) = zone in regions || zone==HouseZone.HIDDEN_GROVE

    private val routes = mapOf(
        HouseZone.GARDEN to listOf(RoomPoint(-.53f,5.8f),RoomPoint(.32f,6.2f),RoomPoint(.22f,7.6f),RoomPoint(-.58f,8.85f)),
        HouseZone.FOREST to listOf(RoomPoint(-.48f,5.65f),RoomPoint(.66f,6.55f),RoomPoint(.36f,8.0f),RoomPoint(-.55f,9.45f)),
        HouseZone.RIVER to listOf(RoomPoint(-.62f,5.75f),RoomPoint(.23f,6.68f),RoomPoint(FieldLife.riverX(1.30f),7.90f),RoomPoint(-.32f,9.5f)),
        HouseZone.SEA to listOf(RoomPoint(-.73f,5.65f),RoomPoint(.52f,6.65f),RoomPoint(.66f,8.0f),RoomPoint(-.32f,8.95f)),
        HouseZone.CAVE to listOf(RoomPoint(0f,5.65f),RoomPoint(-.30f,6.75f),RoomPoint(.12f,7.65f),RoomPoint(.36f,8.40f)),
        HouseZone.MOUNTAIN to listOf(RoomPoint(-.57f,5.75f),RoomPoint(.50f,6.5f),RoomPoint(.22f,8.2f),RoomPoint(-.45f,9.8f))
    )
    fun walk(zone: HouseZone, seconds: Float): RoomPoint {
        val r=routes[zone]?:routes.getValue(HouseZone.GARDEN)
        val t=(seconds.takeIf{it.isFinite()}?:0f).coerceAtLeast(0f)%42f
        val path=intArrayOf(0,1,2,3,2,1,0)
        val s=(t/7f).toInt().coerceIn(0,5)
        val q=((t%7f)/4.9f).coerceIn(0f,1f)
        val blend=q*q*(3f-2f*q)
        val a=r[path[s]]; val b=r[path[s+1]]
        return RoomPoint(a.x+(b.x-a.x)*blend,a.d+(b.d-a.d)*blend)
    }
    fun doOnTrail(zone:HouseZone,seconds:Float):HomeActivity{
        if(!seconds.isFinite()||seconds%7f<5.15f)return HomeActivity.IDLE
        return when(zone){
            HouseZone.MOUNTAIN->HomeActivity.STRETCH
            HouseZone.SEA,HouseZone.RIVER->HomeActivity.SUN
            else->HomeActivity.IDLE
        }
    }
    fun dayTrip(elapsed:Float,day:Int,personality:ResidentPersonality): HouseZone? {
        val slot = 52f
        val minute=(elapsed.coerceAtLeast(0f)/slot).toInt()
        if(elapsed%slot < (if(personality==ResidentPersonality.OUTDOOR) 17f else 26f))return null
        return regions[1+Math.floorMod(day+minute,regions.size-1)]
    }
    fun camera(base: CameraFraming, point:RoomPoint, shownFor:Float, viewWork:Boolean, zone:HouseZone):CameraFraming {
        val curve=(shownFor/2f).coerceIn(0f,1f)
        val settle=curve*curve*(3f-2f*curve)
        val width=if(viewWork).88f else .82f
        return CameraFraming.clamped(base.panX+(point.x*.16f).coerceIn(-.13f,.13f),
            base.panY,base.yaw+sin(shownFor.coerceAtMost(3f)*PI.toFloat()/6f)*1.6f,
            base.pitch+(if(zone==HouseZone.RIVER)-4f else if(viewWork)3.6f else 6.2f)*settle,
            base.zoom+(width-base.zoom)*settle)
    }
}
