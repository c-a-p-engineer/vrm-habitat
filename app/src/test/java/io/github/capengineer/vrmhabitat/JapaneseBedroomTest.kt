package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class JapaneseBedroomTest {
    private fun highestInBeddingFootprint(g:Geometry):Float =
        g.xyz.asList().chunked(3).filter { (x,_,z) -> x in -1.90f..-.70f && z in -10.61f..-7.89f }
            .maxOf { it[1] }

    private fun extremaForColor(g:Geometry, rgb:Int, axis:Int,minY:Float=Float.NEGATIVE_INFINITY):Pair<Float,Float>{
        val matching=g.colors.indices.filter { (g.colors[it] and 0xffffff)==rgb }.flatMap {
            val base=9*it
            listOf(base,base+3,base+6).filter { v -> g.xyz[v+1]>=minY }.map { v -> g.xyz[v+axis] }
        }
        assertTrue("Expected painted surface $rgb",matching.isNotEmpty())
        return matching.min() to matching.max()
    }

    @Test fun japaneseBeddingStaysOnTatamiAndBelowSleepRoot(){
        val n=HouseStyle.JAPANESE
        val futon=RoomMeshes.bedroom(n)
        val pillowTop=extremaForColor(futon,0xffefd8,1).second
        assertEquals(RoomMeshes.sleepPillowTop(n),pillowTop,.0002f)
        assertEquals(pillowTop,highestInBeddingFootprint(futon),.0002f)
        assertTrue(RoomMeshes.sleepSupportHeight(n)>pillowTop)
        assertTrue(RoomMeshes.sleepSupportHeight(n)<.23f)
        for(style in HouseStyle.entries.filter{ it!=n }){
            assertTrue(RoomMeshes.sleepSupportHeight(style)>.55f)
            assertTrue(RoomMeshes.sleepPillowTop(style)>.60f)
            assertTrue(highestInBeddingFootprint(RoomMeshes.bedroom(style))>.59f)
        }
    }

    @Test fun shojiPaperIsInFrontOfItsBacking(){
        val g=RoomMeshes.bedroom(HouseStyle.JAPANESE)
        val paperFront=extremaForColor(g,0xffefcf,2).second
        val backingFront=extremaForColor(g,0x715043,2,minY=2f).second
        assertTrue("Shoji paper should not be hidden behind backing",paperFront > backingFront)
        assertTrue(extremaForColor(g,0xa57556,2).second > paperFront)
    }
}
