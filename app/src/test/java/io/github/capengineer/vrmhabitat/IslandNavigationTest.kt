package io.github.capengineer.vrmhabitat

import org.junit.Assert.*
import org.junit.Test

class IslandNavigationTest {
    private val blank=IslandSandbox.start(123L)
    @Test fun riverHasNoOnFootRouteAcrossFormerFordOrAroundEitherEnd() {
        fun at(x:Float,d:Float)=IslandNavigation.world(HouseZone.RIVER,RoomPoint(x,d))
        for(state in listOf(blank,blank.copy(bridgeStage=1),blank.copy(bridgeStage=2,
            wear=blank.wear.copy(bridge=IslandDurability.BRIDGE_WEAR_MAX)))){
            val t=IslandNavigation.Terrain(state)
            assertFalse(t.safe(at(1.05f,IslandNavigation.FORD_D)))
            assertFalse(t.safe(at(1.05f,IslandNavigation.BRIDGE_D)))
            for(d in listOf(6f,7.9f,10.5f)){
                val west=at(-.3f,d);val east=at(2.7f,d)
                assertTrue("outbound with bridge unavailable at $d",t.route(west,east).isEmpty())
                assertTrue("return with bridge unavailable at $d",t.route(east,west).isEmpty())
            }
        }
    }
    @Test fun bridgeEnablesStraightWalkAndSeaOnlyAllowsSkiffLane() {
        val t=IslandNavigation.Terrain(blank.copy(bridgeStage=2))
        fun r(x:Float)=IslandNavigation.world(HouseZone.RIVER,RoomPoint(x,7.90f))
        assertTrue(t.clear(r(-.15f),r(2.29f)))
        val sea=IslandNavigation.world(HouseZone.SEA,CrescentCoast.fishingGround)
        assertFalse(t.safe(sea))
        assertTrue(t.safe(sea,boat=true))
        assertFalse(t.safe(IslandNavigation.world(HouseZone.SEA,RoomPoint(35f,26f)),boat=true))
    }
    @Test fun trunksBlockButOverhangingCanopyDoesNot() {
        val t=IslandNavigation.Terrain(blank)
        fun f(x:Float)=IslandNavigation.world(HouseZone.FOREST,RoomPoint(x,4.83f))
        assertFalse(t.safe(f(2.23f)))
        assertTrue(t.safe(f(2.57f)))
        assertFalse(t.clear(f(1.6f),f(2.8f)))
        val path=t.route(f(1.6f),f(2.8f))
        assertTrue(path.size>=3)
        assertTrue(path.zipWithNext().all{(a,b)->t.clear(a,b)})
    }
    @Test fun builtHutUsesDoorAndSampledDestinationsStayWalkable() {
        val built=blank.copy(site=IslandSandbox.Site.GARDEN,houseStage=3)
        val t=IslandNavigation.Terrain(built,IslandCow.Fence.SOUND)
        val x=IslandSandbox.siteX(built)
        fun g(x:Float,d:Float)=IslandNavigation.world(HouseZone.GARDEN,RoomPoint(x,d))
        val door=t.route(g(x,7.7f),g(x,IslandCabin.REST_D))
        assertTrue(door.size>=2)
        assertTrue(door.zipWithNext().all{(a,b)->t.clear(a,b)})
        assertFalse(t.safe(g(x+IslandCabin.WALL_X,10f)))
        assertFalse(t.safe(g(IslandCow.RIGHT,(IslandCow.FRONT+IslandCow.BACK)*.5f)))
        val from=g(-1.1f,6.5f)
        val goals=(1L..128).map{t.randomNearby(from,it*73856093L)}
        assertTrue(goals.toSet().size>20)
        assertTrue(goals.all{t.safe(it)&&t.clear(from,it)})
    }
    @Test fun continuousJourneyStaysOnWalkableSurface() {
        val t=IslandNavigation.Terrain(blank)
        val actor=RoomPoint(0f,6.2f)
        val journey=IslandJourney()
        journey.snap(HouseZone.FOREST,actor)
        for(i in 0..900){
            val frame=journey.advance(t,HouseZone.FOREST,HouseZone.RIVER,actor,.04f)
            assertFalse("journey blocked at step $i",frame.blocked)
            assertTrue(t.safe(RoomPoint(frame.center.x+frame.actor.x,frame.center.d+frame.actor.d)))
            if(!frame.moving){
                assertEquals(IslandSurface.origin(HouseZone.RIVER),frame.center)
                return
            }
        }
        fail("journey never arrived")
    }

    @Test fun farBankExcursionUsesBridgeInBothDirectionsAndStopsWhenDamaged() {
        val open=IslandNavigation.Terrain(blank.copy(bridgeStage=2))
        val closed=IslandNavigation.Terrain(blank.copy(bridgeStage=2,wear=blank.wear.copy(bridge=IslandDurability.BRIDGE_WEAR_MAX)))
        fun at(x:Float,d:Float)=IslandNavigation.world(HouseZone.RIVER,RoomPoint(x,d))
        val home=at(-.30f,7.40f)
        val lookout=IslandNavigation.FAR_BANK_LOOKOUT
        assertTrue(lookout.d>IslandNavigation.BRIDGE_D+3f)
        val far=at(lookout.x,lookout.d)
        val bridge=listOf(at(-.15f,IslandNavigation.BRIDGE_D),at(2.39f,IslandNavigation.BRIDGE_D))
        fun has(route:List<RoomPoint>,segment:List<RoomPoint>)=route.zipWithNext().any{a->listOf(a.first,a.second)==segment}
        val out=open.route(home,far)
        assertTrue(out.all{open.safe(it)})
        assertTrue(has(out,bridge))
        val back=open.route(far,home)
        assertTrue(back.zipWithNext().all{(a,b)->open.clear(a,b)})
        assertTrue(has(back,bridge.reversed()))
        val damaged=closed.route(far,home)
        assertTrue(damaged.isEmpty())
        assertTrue(closed.route(home,far).isEmpty())
    }
    @Test fun strandedReturnHoldsResidentInPlaceWithoutTeleporting(){
        val damaged=blank.copy(bridgeStage=2,wear=blank.wear.copy(bridge=IslandDurability.BRIDGE_WEAR_MAX))
        val terrain=IslandNavigation.Terrain(damaged)
        val from=IslandNavigation.FAR_BANK_LOOKOUT
        val journey=IslandJourney()
        val baseline=journey.snap(HouseZone.RIVER,from)
        assertTrue(terrain.safe(IslandNavigation.world(HouseZone.RIVER,from)))
        repeat(100){
            val blocked=journey.advance(terrain,HouseZone.RIVER,HouseZone.GARDEN,from,.08f)
            assertTrue(blocked.blocked)
            assertEquals(baseline.center,blocked.center)
            assertEquals(baseline.actor,blocked.actor)
        }
    }

    @Test fun bridgeReadyStopsUsingFordEvenOutsideTheFarBankTarget(){
        val t=IslandNavigation.Terrain(blank.copy(bridgeStage=2))
        val a=IslandNavigation.world(HouseZone.RIVER,RoomPoint(.48f,6f))
        val b=IslandNavigation.world(HouseZone.RIVER,RoomPoint(2.23f,6f))
        for((start,goal) in listOf(a to b,b to a)){
            val way=t.route(start,goal)
            assertTrue("no bridge route: "+way,way.size>=3)
            assertTrue(way.zipWithNext().all{(x,y)->t.clear(x,y,allowFord=false)})
        }
    }
    @Test fun mountainCaveMouthIsReachableOnFoot(){
        val t=IslandNavigation.Terrain(blank)
        val start=IslandNavigation.world(HouseZone.MOUNTAIN,RoomPoint(0f,6.4f))
        val mouth=IslandNavigation.world(HouseZone.MOUNTAIN,IslandPortal.mountainThreshold)
        assertTrue("cave entrance is blocked",t.safe(mouth))
        val route=t.route(start,mouth)
        assertTrue("no approach to cave",route.size>=2)
        assertEquals(mouth,route.last())
    }

    @Test fun crossingJourneyStaysOnDeckEvenWhenFrameCenterPansAwayFromRiver() {
        val t=IslandNavigation.Terrain(blank.copy(bridgeStage=2))
        val entry=IslandNavigation.FAR_BANK_LOOKOUT
        val journey=IslandJourney()
        journey.snap(HouseZone.RIVER,entry)
        var walkedDeck=false
        var pannedOnDeck=false
        var arrived=false
        for(i in 0..900){
            val frame=journey.advance(t,HouseZone.RIVER,HouseZone.GARDEN,entry,.04f)
            val world=RoomPoint(frame.center.x+frame.actor.x,frame.center.d+frame.actor.d)
            assertFalse("return blocked at step $i",frame.blocked)
            assertTrue(t.safe(world,allowFord=false))
            if(IslandNavigation.bridgeHeight(world,built=true)>.20f){
                walkedDeck=true
                val origin=IslandSurface.origin(HouseZone.RIVER)
                if(IslandNavigation.distance(origin,frame.center)>.65f)pannedOnDeck=true
                assertEquals(0f,IslandNavigation.bridgeHeight(world,built=false),.001f)
                assertEquals(IslandFooting.PAVED,IslandFooting.atWorld(HouseZone.GARDEN,world,true,1f))
            }
            if(!frame.moving){arrived=true;break}
        }
        assertTrue("return never arrived",arrived)
        assertTrue("no traversal over elevated deck",walkedDeck)
        assertTrue("journey never used a genuinely panning deck",pannedOnDeck)
    }

    @Test fun openBridgeRejectsNewFordStepsAndRailTraffic() {
        val open=IslandNavigation.Terrain(blank.copy(bridgeStage=2))
        fun r(x:Float,d:Float)=IslandNavigation.world(HouseZone.RIVER,RoomPoint(x,d))
        assertFalse(open.canStep(r(.20f,IslandNavigation.FORD_D),r(1.05f,IslandNavigation.FORD_D)))
        assertFalse(open.canStep(r(1.05f,IslandNavigation.FORD_D),r(.30f,IslandNavigation.FORD_D)))
        assertTrue(open.clear(r(-.15f,IslandNavigation.BRIDGE_D),r(2.39f,IslandNavigation.BRIDGE_D)))
        assertFalse(open.safe(r(1.02f,IslandNavigation.BRIDGE_D+.585f)))
        assertFalse(open.canStep(r(1.02f,IslandNavigation.BRIDGE_D),r(1.02f,IslandNavigation.BRIDGE_D+.77f)))
    }

    @Test fun raisedBedsBlockWalkingButFarmingTargetsAreReachableFromTheirPath() {
        fun g(at:RoomPoint)=IslandNavigation.world(HouseZone.GARDEN,at)
        val walker=IslandNavigation.Walker()
        val soil=g(IslandCultivation.soilCenter(1))
        val before=walker.terrain(blank,null)
        assertTrue(before.safe(soil))
        val afterState=blank.copy(cultivation=IslandCultivation.State(
            plots=List(IslandCultivation.SLOT_COUNT){IslandCultivation.Plot(true,5000L)},activePlot=1))
        val after=walker.terrain(afterState,null)
        assertNotSame(before,after)
        assertFalse(after.safe(soil))
        val a=RoomPoint(soil.x-1f,soil.d)
        val b=RoomPoint(soil.x+1f,soil.d)
        assertTrue(after.safe(a))
        assertTrue(after.safe(b))
        assertFalse(after.canStep(a,b))
        val detour=after.route(a,b)
        assertTrue(detour.size>=3)
        assertTrue(detour.zipWithNext().all{(p,q)->after.canStep(p,q)})
        for(index in 0 until IslandCultivation.SLOT_COUNT){
            for(task in listOf(IslandSandbox.Task.TILL_PLOT,IslandSandbox.Task.SOW_PLOT,IslandSandbox.Task.HARVEST_PLOT)){
                val target=IslandSandbox.target(afterState.copy(active=task,cultivation=afterState.cultivation.copy(activePlot=index)))
                assertEquals(HouseZone.GARDEN,target.zone)
                val point=g(target.point)
                assertTrue("bed $index work point is blocked",after.safe(point))
                val path=after.route(b,point)
                assertTrue(path.isNotEmpty())
                assertEquals(point,path.last())
            }
        }
        val harvested=afterState.copy(cultivation=IslandCultivation.update(afterState.cultivation,1,IslandCultivation.Plot(true)))
        assertSame("harvesting does not remove or relocate the bed",after,walker.terrain(harvested,null))
    }

}
