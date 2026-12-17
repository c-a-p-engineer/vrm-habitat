package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class HouseStyleMeshesTest {
    @Test fun allThemesProduceDistinctAndValidGeometry() {
        val signatures = mutableSetOf<Pair<Int,Int>>()
        for (style in HouseStyle.entries) {
            val living = RoomMeshes.themed(style)
            signatures.add(living.xyz.contentHashCode() to living.colors.contentHashCode())
            val rooms = listOf(living, RoomMeshes.bedroom(style), RoomMeshes.kitchen(style), RoomMeshes.garden(style))
            for (room in rooms) {
                assertTrue(room.triangleCount in 1..50_000)
                assertEquals(room.triangleCount*9, room.xyz.size)
                assertEquals(room.xyz.size, room.normals!!.size)
                assertTrue(room.xyz.all { it.isFinite() })
                assertTrue(room.normals!!.all { it.isFinite() })
            }
        }
        assertEquals(HouseStyle.entries.size, signatures.size)
    }

    @Test fun themeRugsKeepWalkableCenterAndClearFarFloor() {
        for (style in HouseStyle.entries) {
            assertTrue(RoomMeshes.themedRugHeight(style,0f,6.1f)>0f)
            assertEquals(0f,RoomMeshes.themedRugHeight(style,0f,10f),0f)
        }
    }
}
