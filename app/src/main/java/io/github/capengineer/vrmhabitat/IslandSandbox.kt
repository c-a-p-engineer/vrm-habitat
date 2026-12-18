package io.github.capengineer.vrmhabitat

internal object IslandSandbox {
    enum class Task(val ms:Long){ BRANCH(1500), STONE(1500), FORAGE(1800), MAKE_AXE(2300), CHOP(2950), SURVEY(2100), FOUNDATION(3200), WALLS(3300), ROOF(3500), BRIDGE_DECK(3100), BRIDGE_RAILS(2900), TOY(2600), EAT(1600), WANDER(1400), FISH(6300), READ_NEWS(5500), REST(4500), CROSS(1700), FEED_COW(4900), FARM(4200), LOOK_BIRDS(2300),
        FIBER(1800), LEAF_SHELTER(3500), HUT_UPGRADE(4900), PLANT(2900), CLEAR_LAND(4300),
        CAVE_DIG(5000), BUILD_DOCK(5200), BUILD_BOAT(5300), BOAT_FISH(6300),
        DRIFTWOOD(2300), PEBBLES(2000), FIRST_FIRE(4300), MAKE_KNIFE(2400), COOK_FISH(4100), GATHER_LEAVES(2400), DRY_LEAVES(2400), SPLIT_STONE(3000),
        CUT_STAKES(3200), BUILD_LEAN_TO(4400), HAUL_LOGS(3400), SAW_PLANKS(4800), FRAME_HUT(5200), BUILD_HEARTH(3000), GATHER_CLAY(2300), BUILD_STOVE(4400), GATHER_GRASS(2400), DRY_HAY(2500), REPAIR_HUT(4200), REPAIR_BRIDGE(3900), MEND_AXE(2400), DETOUR(1800), TILL_PLOT(3500), SOW_PLOT(2600), HARVEST_PLOT(2900), EXPLORE_FARBANK(4200), EXPLORE_GROVE(4600), MAKE_BOW(3400), GATHER_CRAB(3100), GATHER_BIRD(3800), COOK_GAME(3900), GATHER_BAMBOO(2700), EXPLORE_SEA_CAVE(4900);
        val needsBoat get()=this==BOAT_FISH||this==EXPLORE_SEA_CAVE
    }
    enum class Site(val zone:HouseZone,val x:Float){ BEACH(HouseZone.SEA,-.47f), GARDEN(HouseZone.GARDEN,-.54f), FOREST(HouseZone.FOREST,.38f) }
    data class Spot(val zone:HouseZone,val point:RoomPoint)
    data class Entry(val day:Int,val task:Task,val zone:HouseZone,val minute:Int=0)
    enum class ForageKind { BERRY, NUT, FRUIT }
    data class State(val seed:Long,val site:Site?=null,val branch:Int=0,val stone:Int=0,val logs:Int=0,val food:Int=0,
        val axe:Boolean=false,val houseStage:Int=0,val bridgeStage:Int=0,val toy:Boolean=false,
        val active:Task?=null,val elapsed:Long=0L,val count:Long=0L,val journal:List<Entry> = emptyList(),
        val fiber:Int=0,val shelter:Boolean=false,val upgraded:Boolean=false,val forestStock:Int=4,val stoneStock:Int=4,
        val replanted:Int=0,val cleared:Boolean=false,val caveStage:Int=0,val dock:Boolean=false,val boat:Boolean=false,
        val groveDue:Long=0,val hearth:Boolean=false,val knife:Boolean=false,val rawFish:Int=0,val dryTinder:Boolean=false,val fireFailed:Boolean=false,
        val leanTo:Boolean=false,val framed:Boolean=false,val cutLogs:Int=0,val planks:Int=0,
        val stakes:Int=0,val leaves:Int=0,val dryLeaves:Int=0,val sharpStone:Int=0,val islandMillis:Long=0,val driftLogs:Int=0,
        val fireRing:Boolean=false,val clay:Int=0,val stove:Boolean=false,val grass:Int=0,val hay:Int=0,
        val wear:IslandDurability.Wear=IslandDurability.Wear(),
        val cultivation:IslandCultivation.State=IslandCultivation.State(),val claimedGifts:Set<IslandGifts.Gift> = emptySet(),
        val farBankVisited:Boolean=false,val hiddenGroveVisited:Boolean=false,
        val bow:Boolean=false,val rawCrab:Int=0,val rawBird:Int=0,val bamboo:Int=0) {
        val bridgeBuilt get()=bridgeStage==2
        val bridgeReady get()=bridgeBuilt&&!wear.bridgeClosed
        val canLaunch get()=boat&&dock
        val axeUsable get()=axe&&!wear.axeDull
        val roofLeaks get()=houseStage>=3&&wear.roofLeaking
    }
    private const val GAME_CAP=3
    const val FRAME_MIN_MS=8L*60*1000
    const val ROOF_MIN_MS=14L*60*1000
    const val MAX_ISLAND_MS=3650L*24*60*60*1000
    fun start(seed:Long)=State(seed)
    fun explore(s:State,dt:Long,visible:Boolean):State =
        if(!visible||dt<=0L) s else s.copy(islandMillis=(s.islandMillis+dt.coerceAtMost(200L)).coerceAtMost(MAX_ISLAND_MS))
    private fun pick(seed:Long,salt:Long,n:Int):Int {
        val z=seed+salt;val x=(z xor(z ushr 33))*-49064778989728563L
        return Math.floorMod(x xor(x ushr 29),n.toLong()).toInt()
    }
    fun siteCandidate(s:State)=Site.entries[pick(s.seed,991,Site.entries.size)]
    fun siteX(s:State)= (s.site?:siteCandidate(s)).x+listOf(-.14f,0f,.13f)[pick(s.seed,711,3)]
    fun forageKind(s:State)=ForageKind.entries[pick(s.seed,s.count*113L,3)]
    fun cropIndex(s:State,t:Task):Int? {
        if(s.site==null||s.count<12L)return null
        val limit=1+(if(s.cleared)1 else 0)+(if(s.cleared&&s.upgraded)1 else 0)
        val preferred=when(t){
            Task.TILL_PLOT->IslandCultivation.Stage.WILD
            Task.SOW_PLOT->if(s.cultivation.seeds>0)IslandCultivation.Stage.TILLED else return null
            Task.HARVEST_PLOT->if(s.food<3)IslandCultivation.Stage.RIPE else return null
            else->return null
        }
        return (0 until limit).firstOrNull{s.cultivation.plots[it].stage(s.islandMillis)==preferred}
    }
    fun claimGifts(s:State,owned:Set<IslandGifts.Gift>):State {
        var next=s
        for(g in IslandGifts.catalog)if(g in owned&&g !in next.claimedGifts){
            val applied=when(g){
                IslandGifts.Gift.FRUIT_PACK->if(next.food<=1)next.copy(food=next.food+2)else null
                IslandGifts.Gift.MATERIAL_PACK->if(next.branch<=1&&next.stone<=1)
                    next.copy(branch=next.branch+2,stone=next.stone+2)else null
                else->null
            }
            if(applied!=null)next=applied.copy(claimedGifts=applied.claimedGifts+g)
        }
        return next
    }
    fun plan(s:State,day:Int,hungry:Boolean=false,wet:Boolean=false,preferFeed:Boolean=false):State {
        if(s.active!=null)return s
        val c=mutableListOf(Task.WANDER)
        val houseLean=pick(s.seed,2029,2)==0
        if(s.branch<3)c+=Task.BRANCH
        if(s.stone<3)c+=if(s.stoneStock>0)Task.STONE else Task.PEBBLES
        if(s.fiber==0&&(!s.axe||(!s.bow&&s.houseStage>=3&&s.bridgeBuilt)))c+=Task.FIBER
        if(!s.axe&&s.sharpStone==0&&s.stone>0)c+=Task.SPLIT_STONE
        if(s.dryLeaves<2&&s.leaves<2&&(!s.shelter||!s.hearth))c+=Task.GATHER_LEAVES
        if(s.leaves>0&&s.dryLeaves<2&&(!s.shelter||!s.hearth))c+=Task.DRY_LEAVES
        if(s.site!=null&&!s.shelter&&s.houseStage==0&&s.branch>0&&s.dryLeaves>0)c+=Task.LEAF_SHELTER
        if(s.shelter&&!s.leanTo&&s.stakes>=2)c+=Task.BUILD_LEAN_TO
        if(s.shelter&&!s.leanTo&&s.axe&&s.stakes<2&&(s.branch>0||s.bamboo>0))c+=Task.CUT_STAKES
        if(!wet&&s.axeUsable&&s.count>=12L&&s.bamboo<IslandBamboo.STOCK_CAP&&
            s.journal.takeLast(7).none{it.task==Task.GATHER_BAMBOO})c+=Task.GATHER_BAMBOO
        if(s.cutLogs>0&&s.logs<4)c+=Task.HAUL_LOGS
        if(s.leanTo&&!s.framed&&s.islandMillis>=FRAME_MIN_MS&&s.logs>=2)c+=Task.FRAME_HUT
        if(s.framed&&s.houseStage in 1..2&&s.logs>0&&s.planks<3)c+=Task.SAW_PLANKS
        val campReady=s.shelter||s.houseStage>=2
        if(campReady&&!s.fireRing&&!s.hearth&&s.stone>=2)c+=Task.BUILD_HEARTH
        if(campReady&&(s.fireRing||s.hearth)&&!s.hearth&&s.branch>0)c+=Task.FIRST_FIRE
        if(s.hearth&&!s.stove&&s.clay<2)c+=Task.GATHER_CLAY
        if(s.hearth&&!s.stove&&s.clay>=2&&s.stone>=2)c+=Task.BUILD_STOVE
        if(!s.knife&&s.axe&&s.stone>0)c+=Task.MAKE_KNIFE
        if(s.hearth&&s.rawFish>0&&s.food<3)c+=Task.COOK_FISH
        if(s.hearth&&s.food<3&&(s.rawCrab>0||s.rawBird>0))c+=Task.COOK_GAME
        val settledFoodRoute=s.houseStage>=3&&s.bridgeBuilt
        if(settledFoodRoute&&!s.bow&&s.axe&&s.fiber>0&&s.branch>0)c+=Task.MAKE_BOW
        if(settledFoodRoute&&!wet&&s.hearth&&s.rawCrab<GAME_CAP&&s.count>=8&&s.journal.takeLast(5).none{it.task==Task.GATHER_CRAB})c+=Task.GATHER_CRAB
        if(settledFoodRoute&&!wet&&s.hearth&&s.bow&&s.rawBird<GAME_CAP&&s.count>=12&&s.journal.takeLast(7).none{it.task==Task.GATHER_BIRD})c+=Task.GATHER_BIRD
        if(s.food<3){c+=Task.FORAGE;if(s.rawFish<3)c+=Task.FISH}
        if(!s.axe&&s.branch>0&&s.sharpStone>0&&s.fiber>0)c+=Task.MAKE_AXE
        if(s.axe&&s.cutLogs<3&&s.logs<4)c+=if(s.forestStock>0&&s.axeUsable)Task.CHOP else Task.DRIFTWOOD
        if(s.forestStock<4&&s.groveDue==0L)c+=Task.PLANT
        if(s.axe&&s.site!=null&&!s.cleared&&s.count>=28)c+=Task.CLEAR_LAND
        if(s.cleared&&s.houseStage==3&&!s.upgraded&&s.logs>=3&&s.count>=120)c+=Task.HUT_UPGRADE
        if(s.axe&&s.caveStage<IslandPortal.OPEN_STAGE&&s.count>=70L+s.caveStage*26L)c+=Task.CAVE_DIG
        if(!wet&&s.bridgeReady&&(!s.farBankVisited||s.count%19L==0L))c+=Task.EXPLORE_FARBANK
        if(!wet&&s.caveStage==IslandPortal.OPEN_STAGE&&(!s.hiddenGroveVisited||s.count%23L==0L))c+=Task.EXPLORE_GROVE
        if(s.bridgeReady&&!s.dock&&s.logs>=2&&s.count>=95)c+=Task.BUILD_DOCK
        if(s.dock&&!s.boat&&s.logs>=3&&s.count>=150)c+=Task.BUILD_BOAT
        if(!wet&&s.canLaunch&&s.rawFish<3)c+=Task.BOAT_FISH
        if(!wet&&s.canLaunch&&s.journal.takeLast(24).none{it.task==Task.EXPLORE_SEA_CAVE})c+=Task.EXPLORE_SEA_CAVE
        if(s.site==null)c+=Task.SURVEY
        if(s.site!=null&&s.framed){
            if(s.houseStage==0&&s.stone>=2)c+=Task.FOUNDATION
            if(s.houseStage==1&&s.planks>=2)c+=Task.WALLS
            if(s.houseStage==2&&s.planks>=2&&s.islandMillis>=ROOF_MIN_MS)c+=Task.ROOF
        }
        if(s.logs>0&&s.bridgeStage<2&&(!houseLean||s.houseStage>0||s.bridgeStage>0))c+=if(s.bridgeStage==0)Task.BRIDGE_DECK else Task.BRIDGE_RAILS
        if(s.bridgeReady)c+=Task.CROSS
        if(s.bridgeBuilt&&s.wear.bridgeWarning&&s.logs>0)c+=Task.REPAIR_BRIDGE
        if(s.bridgeBuilt&&s.wear.bridgeClosed&&s.journal.takeLast(6).none{it.task==Task.DETOUR})c+=Task.DETOUR
        if(s.roofLeaks&&(s.branch>0||s.bamboo>0))c+=Task.REPAIR_HUT
        if(s.axe&&s.wear.axeDull&&s.stone>0)c+=Task.MEND_AXE
        
        if(s.food>0)c+=Task.EAT
        if(s.count>=3){c+=Task.REST;c+=Task.LOOK_BIRDS}
        if(s.count>=4&&s.journal.takeLast(9).none{it.task==Task.READ_NEWS})c+=Task.READ_NEWS
        if(!wet)for(t in listOf(Task.TILL_PLOT,Task.SOW_PLOT,Task.HARVEST_PLOT))if(cropIndex(s,t)!=null)c+=t
        if(s.count>=9){
            if(s.grass<2&&s.hay<2)c+=Task.GATHER_GRASS
            if(!wet&&s.grass>0&&s.hay<2)c+=Task.DRY_HAY
            if(!wet&&s.hay>0&&(preferFeed||s.journal.takeLast(4).none{it.task==Task.FEED_COW}))c+=Task.FEED_COW
        }
        val sinceEat=s.journal.asReversed().indexOfFirst{it.task==Task.EAT}.let{if(it<0)s.journal.size else it}
        val last=s.journal.lastOrNull()?.task
        val buildFocus=if(s.count>=38)routedBuild(s,c) else null
        val vocation=IslandVocation.profile(s)
        val selection=when {
            (hungry||sinceEat>=9)&&s.food>0 -> Task.EAT
            (hungry||sinceEat>=9)&&s.food==0 -> when {
                s.hearth&&(s.rawCrab>0||s.rawBird>0)->Task.COOK_GAME
                s.hearth&&s.rawFish>0->Task.COOK_FISH
                else->Task.FORAGE
            }
            !s.hiddenGroveVisited&&Task.EXPLORE_GROVE in c -> Task.EXPLORE_GROVE
            !s.farBankVisited&&Task.EXPLORE_FARBANK in c -> Task.EXPLORE_FARBANK
            Task.EXPLORE_SEA_CAVE in c&&(last==Task.BUILD_BOAT||s.count%17L==0L) -> Task.EXPLORE_SEA_CAVE
            Task.CAVE_DIG in c&&last!=Task.CAVE_DIG -> Task.CAVE_DIG
            buildFocus!=null -> buildFocus
            preferFeed&&Task.FEED_COW in c -> Task.FEED_COW
            s.count>0&&s.count%7L==0L&&last!=Task.WANDER -> Task.WANDER
            else -> c.filterNot{it==last}.ifEmpty{c}.maxBy { task ->
                val age=s.journal.asReversed().indexOfFirst{it.task==task}.let{if(it<0)minOf(12,s.journal.size+3) else minOf(12,it)}
                val need=when(task){Task.BRANCH->if(!s.axe&&s.branch==0)9 else 0;Task.STONE->if(!s.axe&&s.stone==0)9 else if(houseLean&&s.houseStage==0&&s.stone==0)14 else 0
                    Task.FIBER->if(s.branch>0&&s.stone>0)18 else 5;Task.LEAF_SHELTER->24
                    Task.MAKE_BOW->18;Task.GATHER_CRAB,Task.GATHER_BIRD->10;Task.COOK_GAME->15;Task.FIRST_FIRE,Task.BUILD_HEARTH->15;Task.BUILD_STOVE->13;Task.GATHER_CLAY,Task.GATHER_GRASS,Task.DRY_HAY,Task.FEED_COW->8;Task.PLANT->if(s.forestStock==0)22 else 4
                    Task.DRIFTWOOD->if(s.logs==0)12 else 3;Task.PEBBLES->6
                    Task.CLEAR_LAND,Task.HUT_UPGRADE,Task.CAVE_DIG,Task.BUILD_DOCK,Task.BUILD_BOAT->15
                    Task.SPLIT_STONE,Task.HAUL_LOGS,Task.SAW_PLANKS,Task.BUILD_LEAN_TO,Task.FRAME_HUT->18
                    Task.GATHER_LEAVES,Task.DRY_LEAVES,Task.CUT_STAKES->12; Task.GATHER_BAMBOO->if(s.bamboo==0)17 else 4
                    Task.MAKE_AXE->22;Task.CHOP->if(s.logs==0)11 else 1;Task.SURVEY->if(houseLean)19 else 7
                    Task.FOUNDATION,Task.WALLS->8+if(houseLean)12 else 0
                    Task.ROOF->19+if(houseLean)12 else 0
                    Task.BRIDGE_DECK,Task.BRIDGE_RAILS->8+if(!houseLean)10 else 0
                    Task.REPAIR_HUT,Task.REPAIR_BRIDGE,Task.MEND_AXE,Task.DETOUR->26; Task.TILL_PLOT,Task.SOW_PLOT->8;Task.HARVEST_PLOT->13;Task.WANDER->-6;Task.EAT->if(sinceEat<4)-15 else 0;else->0}
                age+need+vocation.bonus(task)+pick(s.seed,s.count*47L+day*7L+task.ordinal*133L,15)
            }
        }
        return s.copy(active=selection,elapsed=0L,cultivation=s.cultivation.copy(activePlot=cropIndex(s,selection)))
    }
    private fun routedBuild(s:State,c:List<Task>):Task? {
        if(s.houseStage>=3)return null
        val primary=when {
            !s.shelter -> listOf(Task.LEAF_SHELTER,Task.DRY_LEAVES,Task.GATHER_LEAVES)
            !s.leanTo -> listOf(Task.BUILD_LEAN_TO,Task.CUT_STAKES)
            !s.framed -> if(s.islandMillis>=FRAME_MIN_MS)listOf(Task.FRAME_HUT,Task.HAUL_LOGS,Task.CHOP,Task.DRIFTWOOD)else emptyList()
            s.houseStage==0 -> listOf(Task.FOUNDATION,Task.STONE,Task.PEBBLES)
            s.houseStage==1||s.islandMillis>=ROOF_MIN_MS -> listOf(Task.WALLS,Task.ROOF,Task.SAW_PLANKS,Task.HAUL_LOGS,Task.CHOP,Task.DRIFTWOOD)
            else->emptyList()
        }
        val ready=primary.firstOrNull{it in c}
        if(ready==Task.DRIFTWOOD&&Task.MEND_AXE in c)return Task.MEND_AXE
        if(ready!=null)return ready
        if(!s.axe)return listOf(Task.MAKE_AXE,Task.SPLIT_STONE,Task.FIBER,Task.BRANCH,Task.STONE,Task.PEBBLES).firstOrNull{it in c}
        return null
    }
    fun spawn(s:State)=Spot(HouseZone.SEA,RoomPoint(listOf(-.24f,0f,.28f)[pick(s.seed,41,3)],6.12f))
    fun stockpile(s:State):Spot = if(s.site!=null)Spot(s.site.zone,RoomPoint(siteX(s)-.48f,7.45f))
        else Spot(HouseZone.GARDEN,RoomPoint(.53f,7.45f))
    fun target(s:State,raining:Boolean=false):Spot {
        if(raining)return Spot(HouseZone.CAVE,RoomPoint(.33f,8.18f))
        val site=s.site?:siteCandidate(s)
        return when(s.active){
            Task.BRANCH,Task.CHOP->Spot(HouseZone.FOREST,RoomPoint(-.61f,7.60f))
            Task.STONE,Task.PEBBLES->Spot(HouseZone.RIVER,RoomPoint(-.36f,7.02f))
            Task.FORAGE->Spot(HouseZone.FOREST,RoomPoint(.38f,7.62f))
            Task.GATHER_BAMBOO->Spot(HouseZone.FOREST,IslandBamboo.approach)
            Task.BOAT_FISH->Spot(HouseZone.SEA,CrescentCoast.fishingGround)
            Task.EXPLORE_SEA_CAVE->Spot(HouseZone.SEA,CrescentCoast.seaCaveLanding)
            Task.BUILD_DOCK,Task.BUILD_BOAT->Spot(HouseZone.SEA,RoomPoint(-.40f,12.24f))
            Task.GATHER_CRAB->Spot(HouseZone.SEA,RoomPoint(-.68f,11.78f))
            Task.GATHER_BIRD->Spot(HouseZone.FOREST,RoomPoint(.44f,8.45f))
            Task.MAKE_BOW->Spot(HouseZone.GARDEN,RoomPoint(.53f,7.45f))
            Task.DRIFTWOOD->Spot(HouseZone.SEA,RoomPoint(-.68f,11.78f))
            Task.HAUL_LOGS->if(s.elapsed>=1800L)stockpile(s)else if(s.driftLogs>0)
                Spot(HouseZone.SEA,RoomPoint(-.68f,11.78f))else Spot(HouseZone.FOREST,RoomPoint(-.61f,7.60f))
            Task.FIBER,Task.PLANT,Task.GATHER_LEAVES->Spot(HouseZone.FOREST,RoomPoint(.44f,8.45f))
            Task.CAVE_DIG->Spot(HouseZone.CAVE,IslandPortal.excavation[s.caveStage.coerceIn(0,IslandPortal.excavation.lastIndex)])
            Task.EXPLORE_FARBANK->Spot(HouseZone.RIVER,IslandFarBank.target(if(!s.farBankVisited)0 else (s.count%2).toInt()))
            Task.EXPLORE_GROVE->Spot(HouseZone.HIDDEN_GROVE,IslandPortal.groveLookout)
            Task.MAKE_KNIFE,Task.SPLIT_STONE,Task.CUT_STAKES,Task.SAW_PLANKS->Spot(HouseZone.GARDEN,RoomPoint(.53f,7.45f))
            Task.FIRST_FIRE,Task.COOK_FISH,Task.COOK_GAME,Task.BUILD_HEARTH,Task.BUILD_STOVE->Spot(site.zone,RoomPoint(.37f,7.21f))
            Task.GATHER_CLAY->Spot(HouseZone.RIVER,RoomPoint(-.42f,7.34f))
            Task.GATHER_GRASS,Task.DRY_HAY->Spot(HouseZone.GARDEN,RoomPoint(-.83f,6.92f))
            Task.FISH->Spot(HouseZone.RIVER,RoomPoint(-.20f,7.28f))
            Task.BRIDGE_DECK,Task.BRIDGE_RAILS,Task.REPAIR_BRIDGE->Spot(HouseZone.RIVER,RoomPoint(-.15f,7.90f))
            Task.CROSS->Spot(HouseZone.RIVER,IslandNavigation.FAR_BANK_LOOKOUT)
            Task.SURVEY,Task.FOUNDATION,Task.WALLS,Task.ROOF,Task.LEAF_SHELTER,Task.HUT_UPGRADE,Task.CLEAR_LAND,Task.BUILD_LEAN_TO,Task.FRAME_HUT,Task.DRY_LEAVES->Spot(site.zone,RoomPoint(siteX(s),8.45f))
            Task.MAKE_AXE,Task.MEND_AXE,Task.TOY->Spot(HouseZone.GARDEN,RoomPoint(.53f,7.45f))
            Task.REPAIR_HUT->Spot(site.zone,RoomPoint(siteX(s),8.45f))
            Task.DETOUR->Spot(HouseZone.MOUNTAIN,RoomPoint(-.50f,7.42f))
            Task.EAT->Spot(site.zone,RoomPoint(.37f,7.21f))
            Task.READ_NEWS->Spot(HouseZone.SEA,RoomPoint(.31f,12.40f))
            Task.REST->if(s.houseStage>=3&&s.site!=null)Spot(site.zone,RoomPoint(siteX(s),IslandCabin.REST_D))
                else IslandShelter.temporary(s)?.let{Spot(it.zone,it.point)}?:Spot(HouseZone.CAVE,RoomPoint(.33f,8.18f))
            Task.FEED_COW->Spot(HouseZone.GARDEN,IslandCow.workerSpot)
            Task.FARM,Task.TILL_PLOT,Task.SOW_PLOT,Task.HARVEST_PLOT->Spot(HouseZone.GARDEN,IslandCultivation.workPoint(s.cultivation.activePlot?:0))
            Task.LOOK_BIRDS->Spot(HouseZone.MOUNTAIN,IslandTerrain.summit)
            Task.WANDER->Spot(listOf(HouseZone.SEA,HouseZone.FOREST,HouseZone.MOUNTAIN,HouseZone.GARDEN)[pick(s.seed,s.count,4)],RoomPoint(-.24f,8.35f))
            null->spawn(s)
        }
    }
    fun advance(s:State,dt:Long,eligible:Boolean,arrived:Boolean,raining:Boolean,day:Int,minute:Int=0,wet:Boolean=false):State {
        val a=s.active?:return s
        if(eligible&&dt>0L&&(((a==Task.CROSS||a==Task.EXPLORE_FARBANK)&&!s.bridgeReady)||
            (a.needsBoat&&!s.canLaunch)))return s.copy(active=null,elapsed=0L)
        if(wet&&a.needsBoat)return s
        if(eligible&&dt>0L&&(wet||raining)&&(a in setOf(Task.FEED_COW,Task.DRY_HAY,Task.GATHER_CRAB,Task.GATHER_BIRD,Task.GATHER_BAMBOO)))return s.copy(active=null,elapsed=0L)
        if(!eligible||!arrived||raining||dt<=0L)return s
        val n=s.elapsed+dt.coerceAtMost(200L)
        if(n<a.ms)return s.copy(elapsed=n)
        val next=when(a){
            Task.BRANCH->s.copy(branch=(s.branch+1).coerceAtMost(3))
            Task.STONE->if(s.stoneStock>0)s.copy(stone=(s.stone+1).coerceAtMost(3),stoneStock=s.stoneStock-1)else s
            Task.PEBBLES->s.copy(stone=(s.stone+1).coerceAtMost(3))
            Task.FIBER->s.copy(fiber=1)
            Task.GATHER_LEAVES->s.copy(leaves=(s.leaves+2).coerceAtMost(2))
            Task.DRY_LEAVES->if(s.leaves>0)s.copy(leaves=s.leaves-1,dryLeaves=(s.dryLeaves+1).coerceAtMost(2))else s
            Task.SPLIT_STONE->if(s.stone>0)s.copy(stone=s.stone-1,sharpStone=1)else s
            Task.CUT_STAKES->if(s.axe&&s.stakes<2&&(s.bamboo>0||s.branch>0))
                if(s.bamboo>0)s.copy(bamboo=s.bamboo-1,stakes=s.stakes+1)else s.copy(branch=s.branch-1,stakes=s.stakes+1)
                else s
            Task.GATHER_BAMBOO->if(s.axeUsable&&s.bamboo<IslandBamboo.STOCK_CAP)
                s.copy(bamboo=s.bamboo+1,wear=s.wear.chopHit())else s
            Task.BUILD_LEAN_TO->if(s.shelter&&s.stakes>=2)s.copy(leanTo=true,stakes=s.stakes-2)else s
            Task.HAUL_LOGS->if(s.cutLogs>0&&s.logs<4)s.copy(cutLogs=s.cutLogs-1,logs=s.logs+1,driftLogs=(s.driftLogs-1).coerceAtLeast(0))else s
            Task.SAW_PLANKS->if(s.logs>0&&s.planks<3)s.copy(logs=s.logs-1,planks=(s.planks+2).coerceAtMost(4))else s
            Task.FRAME_HUT->if(s.leanTo&&s.islandMillis>=FRAME_MIN_MS&&s.logs>=2)s.copy(logs=s.logs-2,framed=true)else s
            Task.LEAF_SHELTER->if(s.branch>0&&s.site!=null&&s.dryLeaves>0)s.copy(branch=s.branch-1,dryLeaves=s.dryLeaves-1,shelter=true)else s
            Task.BUILD_HEARTH->if(!s.fireRing&&!s.hearth&&(s.shelter||s.houseStage>=2)&&s.stone>=2)
                s.copy(fireRing=true,stone=s.stone-2)else s
            Task.GATHER_CLAY->s.copy(clay=(s.clay+1).coerceAtMost(2))
            Task.BUILD_STOVE->if(s.hearth&&!s.stove&&s.stone>=2&&s.clay>=2)
                s.copy(stove=true,stone=s.stone-2,clay=s.clay-2)else s
            Task.GATHER_GRASS->s.copy(grass=(s.grass+2).coerceAtMost(2))
            Task.DRY_HAY->if(s.grass>0&&s.hay<2)s.copy(grass=s.grass-1,hay=s.hay+1)else s
            Task.FEED_COW->if(s.hay>0)s.copy(hay=s.hay-1)else s
            Task.FIRST_FIRE->if(s.hearth||!s.fireRing||s.branch<=0||(!s.shelter&&s.houseStage<2))s else when {
                wet&&!s.dryTinder&&!s.fireFailed -> s.copy(fireFailed=true)
                else -> s.copy(hearth=true,fireRing=true,branch=s.branch-1,dryTinder=true)
            }
            Task.MAKE_KNIFE->if(s.stone>0&&s.axe)s.copy(knife=true,stone=s.stone-1)else s
            Task.MAKE_BOW->if(!s.bow&&s.axe&&s.fiber>0&&s.branch>0)
                s.copy(bow=true,branch=s.branch-1,fiber=s.fiber-1) else s
            Task.GATHER_CRAB->if(s.hearth)s.copy(rawCrab=(s.rawCrab+1).coerceAtMost(GAME_CAP))else s
            Task.GATHER_BIRD->if(s.hearth&&s.bow)s.copy(rawBird=(s.rawBird+1).coerceAtMost(GAME_CAP))else s
            Task.COOK_GAME->if(s.hearth&&s.food<3&&(s.rawCrab>0||s.rawBird>0)){
                val food=(s.food+if(s.stove)2 else 1).coerceAtMost(3)
                if(s.rawCrab>0)s.copy(rawCrab=s.rawCrab-1,food=food)
                else s.copy(rawBird=s.rawBird-1,food=food)
            }else s
            Task.COOK_FISH->if(s.hearth&&s.rawFish>0&&s.food<3)s.copy(rawFish=s.rawFish-1,food=(s.food+if(s.stove)2 else 1).coerceAtMost(3))else s
            Task.CLEAR_LAND->if(s.axe&&s.site!=null)s.copy(cleared=true)else s
            Task.HUT_UPGRADE->if(s.houseStage==3&&s.cleared&&s.logs>=3)s.copy(upgraded=true,logs=s.logs-3)else s
            Task.PLANT->if(s.groveDue==0L&&s.forestStock<4)s.copy(replanted=(s.replanted+1).coerceAtMost(1_000_000),groveDue=s.count+13)else s
            Task.DRIFTWOOD->if(s.cutLogs<3)s.copy(cutLogs=s.cutLogs+1,driftLogs=s.driftLogs+1)else s
            Task.CAVE_DIG->if(s.axe&&s.caveStage<IslandPortal.OPEN_STAGE)s.copy(caveStage=s.caveStage+1,stone=(s.stone+2).coerceAtMost(3))else s
            Task.EXPLORE_FARBANK->s.copy(farBankVisited=true,wear=s.wear.crossed(),
                food=(s.food+if(!s.farBankVisited)1 else 0).coerceAtMost(3))
            Task.EXPLORE_GROVE->if(s.caveStage>=IslandPortal.OPEN_STAGE)s.copy(hiddenGroveVisited=true,
                food=(s.food+if(!s.hiddenGroveVisited)1 else 0).coerceAtMost(3))else s
            Task.BUILD_DOCK->if(s.logs>=2&&s.bridgeReady)s.copy(dock=true,logs=s.logs-2)else s
            Task.BUILD_BOAT->if(s.logs>=3&&s.dock)s.copy(boat=true,logs=s.logs-3)else s
            Task.FISH,Task.BOAT_FISH->s.copy(rawFish=(s.rawFish+1).coerceAtMost(3))
            Task.FORAGE->s.copy(food=(s.food+1).coerceAtMost(3),
                cultivation=s.cultivation.copy(seeds=(s.cultivation.seeds+1).coerceAtMost(IslandCultivation.SEED_CAP)))
            Task.TILL_PLOT,Task.SOW_PLOT,Task.HARVEST_PLOT-> {
                val index=s.cultivation.activePlot
                val plot=index?.let{s.cultivation.plots.getOrNull(it)}
                val before=plot?.stage(s.islandMillis)
                if(index==null||plot==null)s else when {
                    a==Task.TILL_PLOT&&before==IslandCultivation.Stage.WILD->
                        s.copy(cultivation=IslandCultivation.update(s.cultivation,index,IslandCultivation.Plot(true)))
                    a==Task.SOW_PLOT&&before==IslandCultivation.Stage.TILLED&&s.cultivation.seeds>0->
                        s.copy(cultivation=IslandCultivation.update(s.cultivation,index,IslandCultivation.Plot(true,
                            (s.islandMillis+IslandCultivation.GROW_MS).coerceAtMost(MAX_ISLAND_MS))).let{it.copy(seeds=it.seeds-1)})
                    a==Task.HARVEST_PLOT&&before==IslandCultivation.Stage.RIPE&&s.food<3->
                        s.copy(food=(s.food+2).coerceAtMost(3),cultivation=IslandCultivation.update(s.cultivation,index,IslandCultivation.Plot(true)))
                    else->s
                }
            }
            Task.MAKE_AXE->if(s.branch>0&&s.sharpStone>0&&s.fiber>0)s.copy(branch=s.branch-1,sharpStone=s.sharpStone-1,fiber=s.fiber-1,axe=true) else s
            Task.CHOP->if(s.axeUsable&&s.forestStock>0&&s.cutLogs<3)
                s.copy(cutLogs=s.cutLogs+1,forestStock=s.forestStock-1,wear=s.wear.chopHit()) else s
            Task.CROSS->s.copy(wear=s.wear.crossed())
            Task.REPAIR_HUT->if(s.roofLeaks&&(s.bamboo>0||s.branch>0))
                if(s.bamboo>0)s.copy(bamboo=s.bamboo-1,wear=s.wear.repairRoof())
                else s.copy(branch=s.branch-1,wear=s.wear.repairRoof())
                else s
            Task.REPAIR_BRIDGE->if(s.bridgeBuilt&&s.wear.bridgeWarning&&s.logs>0)
                s.copy(logs=s.logs-1,wear=s.wear.repairBridge())else s
            Task.MEND_AXE->if(s.axe&&s.wear.axeDull&&s.stone>0)s.copy(stone=s.stone-1,wear=s.wear.mendAxe())else s
            Task.SURVEY->s.copy(site=s.site?:siteCandidate(s))
            Task.FOUNDATION->if(s.site!=null&&s.framed&&s.houseStage==0&&s.stone>=2)s.copy(stone=s.stone-2,houseStage=1) else s
            Task.WALLS,Task.ROOF->if(s.site!=null&&s.framed&&s.planks>=2&&s.houseStage==(if(a==Task.WALLS)1 else 2)&&(a!=Task.ROOF||s.islandMillis>=ROOF_MIN_MS))s.copy(planks=s.planks-2,houseStage=s.houseStage+1) else s
            Task.BRIDGE_DECK,Task.BRIDGE_RAILS->if(s.logs>0&&s.bridgeStage==(if(a==Task.BRIDGE_DECK)0 else 1))s.copy(logs=s.logs-1,bridgeStage=s.bridgeStage+1)else s
            Task.TOY->if(s.branch>0&&!s.toy)s.copy(branch=s.branch-1,toy=true)else s
            Task.EAT->s.copy(food=(s.food-1).coerceAtLeast(0))
            else->s
        }
        val grown=if(next.groveDue in 1L..(s.count+1L))next.copy(forestStock=(next.forestStock+2).coerceAtMost(4),groveDue=0)else next
        return grown.copy(active=null,elapsed=0L,cultivation=grown.cultivation.copy(activePlot=null),count=(s.count+1).coerceAtMost(1_000_000_000L),
            journal=(s.journal+Entry(day,a,target(s).zone,minute.coerceIn(0,1439))).takeLast(50))
    }
    fun encode(s:State)=listOf("9",s.seed,s.site?.name?:"-",s.branch,s.stone,s.logs,s.food,s.axe,s.houseStage,s.bridgeStage,s.toy,
        s.active?.name?:"-",s.elapsed,s.count,s.journal.joinToString(";"){listOf(it.day,it.task.name,it.zone.name,it.minute).joinToString(",")},
        s.fiber,s.shelter,s.upgraded,s.forestStock,s.stoneStock,s.replanted,s.cleared,s.caveStage,s.dock,s.boat,
        s.groveDue,s.hearth,s.knife,s.rawFish,s.dryTinder,s.fireFailed,s.leanTo,s.framed,s.cutLogs,s.planks,s.stakes,s.leaves,s.dryLeaves,s.sharpStone,s.islandMillis,s.driftLogs,s.fireRing,s.clay,s.stove,s.grass,s.hay,s.wear.roof,s.wear.bridge,s.wear.axe,IslandCultivation.encode(s.cultivation),
        s.cultivation.seeds,s.cultivation.activePlot?: "-",s.claimedGifts.map{it.name}.sorted().joinToString(","),s.farBankVisited,s.hiddenGroveVisited,s.bow,s.rawCrab,s.rawBird,s.bamboo).joinToString("|")
    fun decode(raw:String?):State?=runCatching {
        val p=raw?.takeIf{it.length<=6000}?.split('|')?:return null
        val legacy=p.size==15&&p[0]=="1"
        val v2=p.size in setOf(29,31)&&p[0]=="2"
        require(legacy||v2||(p.size==41&&p[0]=="3")||(p.size==46&&p[0]=="4")||(p.size==49&&p[0]=="5")||(p.size==53&&p[0]=="6")||(p.size==55&&p[0]=="7")||(p.size==58&&p[0]=="8")||(p.size==59&&p[0]=="9"))
        fun <T> optional(value:String,read:(String)->T):T?=if(value=="-")null else read(value)
        val site=optional(p[2],Site::valueOf)
        val task=optional(p[11],Task::valueOf)
        val elapsed=p[12].toLong().also{require(it in 0L until (task?.ms?:1L))}
        val count=p[13].toLong().also{require(it in 0L..1_000_000_000L)}
        val entries=if(p[14].isEmpty())emptyList() else p[14].split(';').also{require(it.size<=50)}.map{
            val e=it.split(',');require(e.size in 3..4)
            Entry(e[0].toInt(),Task.valueOf(e[1]),HouseZone.valueOf(e[2]),e.getOrNull(3)?.toInt()?.also{m->require(m in 0..1439)}?:0)
        }
        val hs=p[8].toInt().also{require(it in 0..3 && (it==0||site!=null))}
        val base = State(p[1].toLong(),site,p[3].toInt().also{require(it in 0..3)},p[4].toInt().also{require(it in 0..3)},
            p[5].toInt().also{require(it in 0..4)},p[6].toInt().also{require(it in 0..3)},p[7].toBooleanStrict(),hs,
            p[9].toInt().also{require(it in 0..2)},p[10].toBooleanStrict(),task,elapsed,count,entries)
        if(legacy)base.copy(shelter=hs>0,leanTo=hs>0,framed=hs>0,fiber=if(task==Task.MAKE_AXE&&!base.axe)1 else 0,sharpStone=if(task==Task.MAKE_AXE)1 else 0)
        else base.copy(fiber=p[15].toInt().also{require(it in 0..1)},shelter=p[16].toBooleanStrict(),
            upgraded=p[17].toBooleanStrict(),forestStock=p[18].toInt().also{require(it in 0..4)},
            stoneStock=p[19].toInt().also{require(it in 0..4)},replanted=p[20].toInt().also{require(it in 0..1_000_000)},
            cleared=p[21].toBooleanStrict(),caveStage=p[22].toInt().also{require(it in 0..(if(p[0] in setOf("7","8","9"))IslandPortal.OPEN_STAGE else 2))},
            dock=p[23].toBooleanStrict(),boat=p[24].toBooleanStrict(),
            groveDue=p[25].toLong().also{require(it in 0L..1_000_000_013L)},hearth=p[26].toBooleanStrict(),
            knife=p[27].toBooleanStrict(),rawFish=p[28].toInt().also{require(it in 0..3)},
            dryTinder=p.getOrNull(29)?.toBooleanStrict()?:false,fireFailed=p.getOrNull(30)?.toBooleanStrict()?:false,
            leanTo=p.getOrNull(31)?.toBooleanStrict()?: (hs>0),framed=p.getOrNull(32)?.toBooleanStrict()?: (hs>0),
            cutLogs=p.getOrNull(33)?.toInt()?.also{require(it in 0..3)}?:0,
            planks=p.getOrNull(34)?.toInt()?.also{require(it in 0..4)}?:0,
            stakes=p.getOrNull(35)?.toInt()?.also{require(it in 0..2)}?:0,
            leaves=p.getOrNull(36)?.toInt()?.also{require(it in 0..2)}?:0,
            dryLeaves=p.getOrNull(37)?.toInt()?.also{require(it in 0..2)}?:0,
            sharpStone=p.getOrNull(38)?.toInt()?.also{require(it in 0..1)}?: if(task==Task.MAKE_AXE)1 else 0,
            islandMillis=p.getOrNull(39)?.toLong()?.also{require(it in 0L..MAX_ISLAND_MS)}?:0L,
            driftLogs=p.getOrNull(40)?.toInt()?.also{require(it in 0..p[33].toInt())}?:0,
            fireRing=p.getOrNull(41)?.toBooleanStrict()?: (p[26].toBooleanStrict()||task==Task.FIRST_FIRE),
            clay=p.getOrNull(42)?.toInt()?.also{require(it in 0..2)}?:0,
            stove=p.getOrNull(43)?.toBooleanStrict()?:false,
            grass=p.getOrNull(44)?.toInt()?.also{require(it in 0..2)}?:0,
            hay=p.getOrNull(45)?.toInt()?.also{require(it in 0..2)}?:0,
            wear=if(p[0] in setOf("5","6","7","8","9"))IslandDurability.Wear(
                roof=p[46].toInt().also{require(it in 0..IslandDurability.ROOF_WEAR_MAX)},
                bridge=p[47].toInt().also{require(it in 0..IslandDurability.BRIDGE_WEAR_MAX)},
                axe=p[48].toInt().also{require(it in 0..IslandDurability.AXE_HITS_MAX)}
            ) else IslandDurability.Wear(),
            cultivation=if(p[0] in setOf("6","7","8","9"))IslandCultivation.State(IslandCultivation.decode(p[49]),
                p[50].toInt().also{require(it in 0..IslandCultivation.SEED_CAP)},
                optional(p[51]){v->v.toInt().also{require(it in 0 until IslandCultivation.SLOT_COUNT)}}) else IslandCultivation.State(),
            claimedGifts=if(p[0] in setOf("6","7","8","9"))p[52].split(',').filter{it.isNotEmpty()}.map(IslandGifts.Gift::valueOf).toSet()
                .also{require(IslandGifts.catalog.containsAll(it))} else emptySet(),
            farBankVisited=p.getOrNull(53)?.toBooleanStrict()?:false,hiddenGroveVisited=p.getOrNull(54)?.toBooleanStrict()?:false,
            bow=p.getOrNull(55)?.toBooleanStrict()?:false,
            rawCrab=p.getOrNull(56)?.toInt()?.also{require(it in 0..GAME_CAP)}?:0,
            rawBird=p.getOrNull(57)?.toInt()?.also{require(it in 0..GAME_CAP)}?:0,
            bamboo=p.getOrNull(58)?.toInt()?.also{require(it in 0..IslandBamboo.STOCK_CAP)}?:0)
    }.getOrNull()
}
