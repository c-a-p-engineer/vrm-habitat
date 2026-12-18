package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class VrmImportBudgetTest {
    private fun counter()=VrmImportBudget.Count(VrmGeometry.MAX_TRIANGLES,VrmGeometry.MAX_VERTICES)
    private fun glbHeader(length:Int)=ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN)
        .putInt(0x46546c67).putInt(2).putInt(length).array()

    @Test fun largeIndexedSceneFitsButNotWithInsufficientHeap(){
        val count=counter()
        repeat(300){count.add(870,3000,false)}
        assertEquals(300_000,count.triangles)
        val estimate=count.estimatedHeap(14_000_000,380_000)
        assertTrue(estimate in 55_000_000..65_000_000)
        val low=assertThrows(VrmImportBudget.Exceeded::class.java){
            VrmImportBudget.check(VrmImportBudget.Limit.MEMORY,estimate,32*VrmImportBudget.MIB)
        }
        assertEquals(VrmImportBudget.Limit.MEMORY,low.limit)
        assertTrue(low.localized(true).contains("32.0 MiB"))
        assertTrue(estimate<VrmImportBudget.available(192*VrmImportBudget.MIB,24*VrmImportBudget.MIB))
    }

    @Test fun capCountsIndexExpansionAndEachMeshInstanceSeparately(){
        val count=counter()
        count.add(99_000,600_000,false)
        val e=assertThrows(VrmImportBudget.Exceeded::class.java){count.add(99_000,600_000,false)}
        assertEquals(VrmImportBudget.Limit.TRIANGLES,e.limit)
        assertEquals(400_000L,e.actual)
        assertEquals(350_000L,e.maximum)
        assertTrue(e.localized(true).contains("三角形数"))

        val vertexHeavy=counter()
        vertexHeavy.add(350_000,3,false)
        val v=assertThrows(VrmImportBudget.Exceeded::class.java){vertexHeavy.add(1,3,false)}
        assertEquals(VrmImportBudget.Limit.VERTICES,v.limit)
        assertEquals(350_001L,v.actual)
    }

    @Test fun readingRejectsOversizedFilesBeforePayloadAllocation(){
        val n=68*1024*1024
        val f=assertThrows(VrmImportBudget.Exceeded::class.java){
            VrmGeometry.readBytes(glbHeader(n).inputStream(),heapBudget=256*VrmImportBudget.MIB)
        }
        assertEquals(VrmImportBudget.Limit.FILE,f.limit)
        val m=assertThrows(VrmImportBudget.Exceeded::class.java){
            VrmGeometry.readBytes(glbHeader(14_000_000).inputStream(),heapBudget=10*VrmImportBudget.MIB)
        }
        assertEquals(VrmImportBudget.Limit.MEMORY,m.limit)
        val original=glbHeader(28)+ByteArray(16)
        assertArrayEquals(original,VrmGeometry.readBytes(original.inputStream(),heapBudget=1000L))
    }

    @Test fun optionalMorphsAreCountedInHeapAndCallerLimitsRemainInForce(){
        val a=counter().apply{add(1_200,6000,false)}
        val b=counter().apply{add(1_200,6000,true)}
        assertTrue(b.estimatedHeap(200_000,16_000)>a.estimatedHeap(200_000,16_000))
        val small=VrmImportBudget.Count(150,450)
        assertThrows(VrmImportBudget.Exceeded::class.java){small.add(3,453,false)}
    }
}
