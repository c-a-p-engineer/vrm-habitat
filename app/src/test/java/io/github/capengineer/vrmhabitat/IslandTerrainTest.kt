package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.PI

class IslandTerrainTest {
    @Test fun peakAndEdgeMatchMeshAndWorldSupport(){
        val zone=HouseZone.MOUNTAIN
        val h=IslandTerrain.hills(zone).first()
        val origin=IslandSurface.origin(zone)
        assertEquals(h.height,IslandTerrain.height(zone,h.x,h.d),.00001f)
        assertEquals(h.height*.5f,IslandTerrain.height(zone,h.x+h.radiusX*.5f,h.d),.00001f)
        assertEquals(0f,IslandTerrain.height(zone,h.x+h.radiusX,h.d),.00001f)
        assertEquals(h.height,IslandTerrain.worldHeight(origin.x+h.x,origin.d+h.d),.0001f)
        assertEquals(h.height,FieldLife.surfaceHeight(zone,h.x,h.d),.0001f)
        val geom=requireNotNull(BlockIslandMeshes.mesh(zone))
        assertTrue(geom.xyz.indices.step(3).any{i->geom.xyz[i]==h.x&&geom.xyz[i+1]==h.height&&geom.xyz[i+2]==-h.d})
    }

    @Test fun footprintsAlternateAndRequireMovement(){
        val t=IslandFootprints.Trail()
        val p=PI.toFloat()
        fun tick(phase:Float,moving:Boolean=true)=t.update(.1f,0f,RoomPoint(0f,8f),RoomPoint(0f,if(moving)7.84f else 8f),phase,true,0)
        assertTrue(tick(p-.2f).isEmpty())
        assertTrue(tick(p+.2f).single().left)
        tick(2*p-.2f)
        val pair=tick(.2f)
        assertEquals(listOf(true,false),pair.map{it.left})
        assertTrue(pair.first().x<0f && pair.last().x>0f)
        tick(p-.2f,false)
        assertEquals(2,tick(p+.2f,false).size)
    }

    @Test fun cascadeIsBoundedAndRainFadesItFaster(){
        fun sample(wet:Float):List<IslandFootprints.Mark>{
            val t=IslandFootprints.Trail()
            val p=PI.toFloat()
            for(i in 0..95)t.update(.035f,0f,RoomPoint(0f,8f),RoomPoint(0f,7.93f),i*p/2f+.2f,true,0)
            val dry=t.update(0f,0f,RoomPoint(0f,8f),RoomPoint(0f,8f),0f,false,0)
            assertEquals(IslandFootprints.MAX_MARKS,dry.size)
            var last=dry
            repeat(24){last=t.update(.2f,wet,RoomPoint(0f,8f),RoomPoint(0f,8f),0f,false,0)}
            return last
        }
        assertTrue(sample(0f).isNotEmpty())
        assertTrue(sample(1f).isEmpty())
    }
}
