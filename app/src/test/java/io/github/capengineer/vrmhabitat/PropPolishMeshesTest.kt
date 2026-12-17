package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.*

class PropPolishMeshesTest {
    private fun geometry(g:Geometry,max:Int){
        assertTrue(g.triangleCount in 8..max)
        assertEquals(g.colors.size*9,g.xyz.size)
        assertTrue(g.xyz.all{it.isFinite()})
        g.normals?.let{n->
            assertEquals(g.xyz.size,n.size)
            assertTrue(n.all{it.isFinite()})
        }
    }

    @Test fun allRoomsKeepFiniteResponsiveMeshBudgets(){
        for(style in HouseStyle.entries){
            val living=RoomMeshes.themed(style)
            val kitchen=RoomMeshes.kitchen(style)
            val garden=RoomMeshes.garden(style)
            for(room in listOf(living,kitchen,garden)) {
                geometry(room,14500)
                assertTrue(room.colors.toSet().size>=12)
            }
        }
    }

    @Test fun ballIsRoundAndItsFloorAnchorUnchanged(){
        val g=RoomMeshes.toy(ToyKind.BALL)
        geometry(g,1200)
        for(i in g.xyz.indices step 3){
            val x=g.xyz[i];val y=g.xyz[i+1]-.5f;val z=g.xyz[i+2]
            assertEquals(.5f,sqrt(x*x+y*y+z*z),.0001f)
        }
        assertTrue(g.colors.toSet().size>=7)
        assertEquals(0f,g.xyz.filterIndexed{i,_-> i%3==1}.min(),.0001f)
    }

    @Test fun leafFitsAHandSizedFloorSaucer(){
        val g=RoomMeshes.leafSouvenir()
        geometry(g,500)
        assertTrue(g.colors.toSet().size>=6)
        for(i in g.xyz.indices step 3){
            assertTrue(abs(g.xyz[i])<=.23f)
            assertTrue(g.xyz[i+1] in 0f..0.099f)
            assertTrue(abs(g.xyz[i+2])<=.23f)
        }
    }

    @Test fun toysKeepFiniteAndWithinExistingPropEnvelope(){
        for(kind in ToyKind.entries.filterNot{it==ToyKind.IMPORTED}){
            val g=RoomMeshes.toy(kind)
            geometry(g,5600)
            assertTrue(g.colors.distinct().size>=3)
            for(i in g.xyz.indices step 3){
                assertTrue(kind.name,abs(g.xyz[i])<=.59f)
                assertTrue(kind.name,g.xyz[i+1] in -.015f..1.055f)
                assertTrue(kind.name,abs(g.xyz[i+2])<=.59f)
            }
        }
    }

    @Test fun handheldPropsRespectHandsAndHingeEnvelope(){
        for(g in listOf(ActivityMeshes.book(),ActivityMeshes.page(),ActivityMeshes.controller())){
            geometry(g,1600)
            for(i in g.xyz.indices step 3){
                assertTrue(abs(g.xyz[i])<=.210f)
                assertTrue(g.xyz[i+1] in -.05f..0.075f)
                assertTrue(abs(g.xyz[i+2])<=.167f)
            }
        }
        val page=ActivityMeshes.page().xyz
        assertTrue(page.filterIndexed{i,_->i%3==0}.max()<=0f)
    }
}
