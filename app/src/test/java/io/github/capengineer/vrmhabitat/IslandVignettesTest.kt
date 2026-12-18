package io.github.capengineer.vrmhabitat

import java.io.File
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class IslandVignettesTest {
    private val catalog by lazy {
        sequenceOf("app/src/main/assets/island/vignettes.tsv","src/main/assets/island/vignettes.tsv")
            .map(::File).first(File::isFile).bufferedReader().useLines(IslandVignettes::parse)
    }
    private val sky=buildSet {
        for(day in 0..365)for(minute in 0..1439 step 15)add(IslandWeather.at(day,minute) to minute)
    }
    @Test fun authoredAndReachableInConditionMatrix(){
        assertEquals(210,catalog.size)
        assertEquals(210,catalog.map{listOf(it.zone,it.trigger,it.weather,it.time,it.motion,it.prop)}.toSet().size)
        assertEquals(7,catalog.map{it.zone}.toSet().size)
        assertEquals(12,catalog.map{it.motion}.toSet().size)
        for(e in catalog){
            assertTrue(e.id,sky.any{(w,t)->IslandVignettes.eligible(e,e.zone,e.trigger,w,t)})
            assertFalse(e.id,IslandVignettes.eligible(e,HouseZone.LIVING,e.trigger,IslandWeather.Kind.CLEAR,650))
        }
    }
    @Test fun everyEventCanBeSelectedByTheSameDirectorUsedOnWallpaper(){
        for(e in catalog){
            val (w,t)=sky.first{(w,t)->IslandVignettes.eligible(e,e.zone,e.trigger,w,t)}
            val d=IslandVignettes.Director(listOf(e))
            assertNull(d.start(e.zone,RoomPoint(0f,8f),e.trigger,w,t,43L,1L))
            repeat(100){d.tick(.15f)}
            assertEquals(e,d.start(e.zone,RoomPoint(0f,8f),e.trigger,w,t,43L,3L)?.event)
            assertNull(d.start(e.zone,RoomPoint(0f,8f),e.trigger,w,t,43L,4L))
        }
    }
    @Test fun everyEventRunsBoundedWithTwoEmojiPhasesAndResolvableProps(){
        for(e in catalog){
            val origin=RoomPoint(.24f,8.24f)
            val run=IslandVignettes.Run(e,origin,-1f)
            assertEquals(e.cue,IslandVignettes.frame(run).emoji)
            run.elapsed=e.motion.seconds*.70f
            assertEquals(e.payoff,IslandVignettes.frame(run).emoji)
            if(e.prop.key!=null){
                assertNotNull(IslandVignettes.frame(run).prop)
                val k=e.prop.key!!
                assertNotNull(k,IslandVignettes.mesh(k)?:IslandLifeExtras.mesh(k)?:IslandWildlife.mesh(k)?:BlockIslandProps.mesh(k))
            }
            for(i in 0..40){
                run.elapsed=e.motion.seconds*i/40f
                val frame=IslandVignettes.frame(run)
                assertTrue(e.id,abs(frame.point.x-origin.x)<.72f&&abs(frame.point.d-origin.d)<.52f)
                assertTrue(e.id,frame.hop.isFinite()&&frame.pitch.isFinite())
            }
            assertEquals(origin,IslandVignettes.frame(run).point)
            assertNull(IslandVignettes.frame(run).prop)
        }
    }
    @Test fun shelterDoesNotMoveActorAndNoImmediateRepeats(){
        val pool=catalog.filter{it.zone==HouseZone.GARDEN&&it.weather==IslandVignettes.Weather.WET&&it.trigger==IslandVignettes.Trigger.ANY&&it.time in listOf(IslandVignettes.Time.ANY,IslandVignettes.Time.DAY)}
        assertTrue(pool.size>=2)
        val d=IslandVignettes.Director(pool)
        val seen=mutableListOf<String>()
        repeat(8){j->
            repeat(260){d.tick(.15f)}
            val r=d.start(HouseZone.GARDEN,RoomPoint(.47f,8f),IslandVignettes.Trigger.ANY,IslandWeather.Kind.RAIN,840,7L,j.toLong(),true,true)!!
            r.elapsed=r.event.motion.seconds*.45f
            val f=IslandVignettes.frame(r)
            assertEquals(r.origin,f.point);assertFalse(f.moving)
            seen+=r.event.id
        }
        assertTrue(seen.zipWithNext().all{it.first!=it.second})
    }
}
