package io.github.capengineer.vrmhabitat
import org.junit.Assert.*
import org.junit.Test

class RoomTracesTest {
    private class Memory: RoomTraces.Storage {
        val items=mutableMapOf<String,String>()
        var writes=0
        override fun read(key:String)=items[key]
        override fun write(key:String,value:String){writes++;items[key]=value}
    }

    @Test fun storesOnlyNewestTraceInEachRoom(){
        val store=Memory()
        val logs=RoomTraces.withStore(store)
        logs.record(RoomTraceKind.LEAF)
        logs.record(RoomTraceKind.BALL,.46f,7f)
        logs.record(RoomTraceKind.BOOK)
        logs.record(RoomTraceKind.BOOK)
        val reopened=RoomTraces.withStore(store)
        assertEquals(RoomTraceKind.BOOK,reopened.latest(HouseZone.LIVING)?.kind)
        assertEquals(RoomTrace(RoomTraceKind.BALL,.46f,7f),reopened.latest(HouseZone.GARDEN))
        assertNull(reopened.latest(HouseZone.BEDROOM))
        assertEquals(3,store.writes)
        assertEquals(2,store.items.size)
    }

    @Test fun rejectedCrossRoomOrInvalidTrace(){
        assertNull(RoomTraces.decode(HouseZone.LIVING,"BALL|0|6"))
        assertNull(RoomTraces.decode(HouseZone.GARDEN,"BALL|Infinity|6"))
        assertEquals(RoomTrace(RoomTraceKind.BALL,1.6f,3.35f),
            RoomTraces.normalize(RoomTraceKind.BALL,100f,-10f))
    }

    @Test fun traceMeshesAreFiniteWithUnshiftedFloorAnchors(){
        for(kind in RoomTraceKind.entries){
            val g=RoomTraceMeshes.mesh(kind)
            assertTrue(g.triangleCount in 8..1600)
            assertEquals(g.triangleCount*9,g.xyz.size)
            assertTrue(g.xyz.all(Float::isFinite))
            assertEquals(0f,g.xyz.filterIndexed{idx,_->idx%3==1}.min(),.009f)
        }
    }
}
