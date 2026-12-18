package io.github.capengineer.vrmhabitat

/** Decorative terrain only: never changes the water mask or grants a new crossing. */
internal object IslandScenicTerrain {
    data class Patch(val p:RoomPoint,val y:Float,val width:Float,val depth:Float,val height:Float,val color:Int)
    val tideLookout=RoomPoint(-2.2f,CrescentCoast.dryBeachDepth(-2.2f,12.5f)-.55f)
    val windMeadow=IslandFarBank.MEADOW
    val rainTrail=IslandTerrain.summitPath[1]

    data class Climate(val lowTide:Boolean,val afterRain:Boolean)
    fun climate(day:Int,minute:Int,weather:IslandWeather.Kind):Climate {
        val phase=Math.floorMod(minute-250,720)
        val low=phase in 0..149 && !weather.wet
        val trail=!weather.wet && (IslandWeather.at(day,minute-1).wet || IslandWeather.at(day,minute-25).wet ||
            IslandWeather.at(day,minute-70).wet)
        return Climate(low,trail)
    }

    fun visit(zone:HouseZone,origin:RoomPoint,bridgeReady:Boolean,show:Climate):Pair<IslandLeisure.Kind,RoomPoint>? {
        val candidate=when(zone){
            HouseZone.SEA->if(show.lowTide) IslandLeisure.Kind.TIDE to tideLookout else null
            HouseZone.RIVER->if(bridgeReady&&IslandFarBank.contains(origin)) IslandLeisure.Kind.MEADOW to windMeadow else null
            HouseZone.MOUNTAIN->if(show.afterRain) IslandLeisure.Kind.RAIN_TRAIL to rainTrail else null
            else->null
        }?:return null
        return candidate.takeIf{kotlin.math.hypot(origin.x-it.second.x,origin.d-it.second.d)<3.25f}
    }

    fun birds(beat:Float):List<IslandWildlife.Animal> {
        val t=(beat-2.15f).coerceAtLeast(0f)
        if(t<=0f||t>=3.7f)return emptyList()
        return List(4){i->
            val f=(t-.17f*i).coerceAtLeast(0f)
            IslandWildlife.Animal("wild_sparrow",windMeadow.x+.26f+i*.22f+f*.48f,
                windMeadow.d+.36f+i*.25f+f*.72f,.24f+.38f*f+i*.06f,.74f,35f,
                .71f+.29f*kotlin.math.abs(kotlin.math.sin(f*13f+i)))
        }
    }

    val tidalRocks:List<Patch> = List(16){i->
        val x=-3.7f+(i%8)*.40f
        val bank=CrescentCoast.dryBeachDepth(x,13f)
        val d=bank+if(i<8).18f else .43f
        Patch(RoomPoint(x,d),-.012f,.27f+(i%3)*.06f,.22f,.045f+(i%3)*.012f,
            intArrayOf(0x8b9c8f,0x7a9292,0xa2a497)[i%3])
    }
    // No solid props on the approach line. Leave the glade's existing rocks/trunks in charge of collision.
    val meadowTufts:List<Patch> = List(14){i->
        val x=4.23f+(i%2)*1.65f+(i%3)*.085f
        val d=12.18f+(i/2)*.32f
        Patch(RoomPoint(x,d),.004f,.08f,.09f,.09f+(i%4)*.022f,
            intArrayOf(0xc8d58a,0xaec47b,0xe3d99a)[i%3])
    }
    val rainTrailGlints:List<Patch> = IslandTerrain.summitPath.dropLast(1).flatMapIndexed{i,p->
        List(3){j->
            val x=p.x+(j-1)*.23f
            val d=p.d+(j-1)*.14f
            Patch(RoomPoint(x,d),IslandTerrain.height(HouseZone.MOUNTAIN,x,d)+.016f,
                .12f+j*.025f,.075f,.009f,intArrayOf(0x91bac0,0xb0d3cd,0x7c9f9c)[(i+j)%3])
        }
    }
}
