package io.github.capengineer.vrmhabitat

import kotlin.math.*

/** Data-driven, bounded interruptions. Never changes inventory or randomises island state. */
internal object IslandVignettes {
    enum class Trigger { ANY, FISH, BUILD, GATHER, WANDER }
    enum class Weather { ANY, DRY, WET, STORM }
    enum class Time { ANY, DAY, NIGHT, DAWN, DUSK }
    enum class Motion(val seconds:Float,val speed:Float) {
        PEEK(3.7f,.8f),APPROACH(4.4f,1.05f),DODGE(3.1f,1.9f),HOP(3.3f,1f),KNEEL(4.1f,.8f),
        REACH(3.7f,.8f),CELEBRATE(3.6f,1f),LISTEN(4.4f,.8f),SHIVER(3.5f,.8f),
        CHASING(4.6f,1.85f),CIRCLE(4.7f,1.45f),HIDE(4.3f,1.3f)
    }
    enum class Prop(val key:String?,val scale:Float) {
        NONE(null,1f),WATER("fishing_splash",1.6f),FISH("wild_trout",1.15f),
        CRAB("wild_crab",.94f),SHELL("vignette_shell",1f),LEAF("vignette_leaf",1f),
        STONE("rain_pebble",1.1f),WOOD("firewood",.53f),SEED("nuts",1.15f),
        BIRD("wild_sparrow",.9f),BUG("island_bee",.90f),MUSHROOM("vignette_mushroom",1f),
        STAR("vignette_star",1f),BOTTLE("drift_bottle",.64f)
    }
    data class Event(val id:String,val title:String,val zone:HouseZone,val trigger:Trigger,val weather:Weather,
        val time:Time,val weight:Int,val motion:Motion,val prop:Prop,val cue:String,val payoff:String,val description:String)
    fun load(context:android.content.Context):List<Event> =
        context.assets.open("island/vignettes.tsv").bufferedReader(Charsets.UTF_8).useLines(::parse)
    fun parse(lines:Sequence<String>):List<Event> {
        val rows=lines.filter{it.isNotBlank()&&!it.startsWith("#")}.map { line ->
            val f=line.trimEnd('\r').split('\t'); require(f.size==12) { "Event columns: " + f.firstOrNull() }
            require(f[0].matches(Regex("[a-z]+_[0-9]{2}"))&&f[1].isNotBlank()&&f[9].isNotBlank()&&f[10].isNotBlank()&&f[11].isNotBlank())
            Event(f[0],f[1],HouseZone.valueOf(f[2]),Trigger.valueOf(f[3]),Weather.valueOf(f[4]),
                Time.valueOf(f[5]),f[6].toInt().also{require(it in 1..5)},Motion.valueOf(f[7]),Prop.valueOf(f[8]),f[9],f[10],f[11])
        }.toList()
        require(rows.map{it.id}.distinct().size==rows.size)
        return rows
    }
    fun hour(minute:Int)=when(Math.floorMod(minute,1440)){
        in 300..419->Time.DAWN
        in 420..1019->Time.DAY
        in 1020..1139->Time.DUSK
        else->Time.NIGHT
    }
    fun trigger(t:IslandSandbox.Task?):Trigger {
        val n=t?.name?:return Trigger.ANY
        return when {
            n in setOf("FISH","BOAT_FISH")->Trigger.FISH
            n in setOf("WANDER","CROSS","DETOUR","LOOK_BIRDS","EXPLORE_FARBANK","EXPLORE_GROVE","SURVEY")->Trigger.WANDER
            n in setOf("BRANCH","PEBBLES","STONE","FIBER","FORAGE","DRIFTWOOD","READ_NEWS","GATHER_LEAVES","GATHER_CRAB","GATHER_BIRD","GATHER_CLAY","GATHER_GRASS","HARVEST_PLOT","CHOP","CAVE_DIG")->Trigger.GATHER
            n in setOf("EAT","REST","FEED_COW","FARM")->Trigger.ANY
            else->Trigger.BUILD
        }
    }
    fun eligible(e:Event,zone:HouseZone,trigger:Trigger,weather:IslandWeather.Kind,minute:Int):Boolean =
        e.zone==zone&&(e.trigger==Trigger.ANY||trigger==e.trigger)&&
        (e.time==Time.ANY||e.time==hour(minute))&&when(e.weather) {
            Weather.ANY->true;Weather.DRY->!weather.wet;Weather.WET->weather.wet;Weather.STORM->weather==IslandWeather.Kind.STORM
        }
    data class Run(val event:Event,val origin:RoomPoint,val side:Float,val underCover:Boolean=false,var elapsed:Float=0f)
    class Director(private val catalog:List<Event>) {
        private val zones=catalog.groupBy{it.zone}
        private val recent=ArrayDeque<Event>()
        private var cooldown=9f
        private var attempts=0L
        fun tick(dt:Float){cooldown=(cooldown-dt.coerceIn(0f,.15f)).coerceAtLeast(0f)}
        fun start(zone:HouseZone,point:RoomPoint,trigger:Trigger,weather:IslandWeather.Kind,minute:Int,seed:Long,beat:Long,underCover:Boolean=false,weatherOnly:Boolean=false):Run? {
            if(cooldown>0f||!point.x.isFinite()||!point.d.isFinite())return null
            val candidates=zones[zone].orEmpty().filter{(!weatherOnly||it.weather in setOf(Weather.WET,Weather.STORM))&&eligible(it,zone,trigger,weather,minute)}
            val pool=candidates.filter{it !in recent}.ifEmpty{candidates.filter{it!=recent.lastOrNull()}}
            if(pool.isEmpty())return null
            val previous=recent.lastOrNull()
            fun weight(e:Event)=e.weight*(if(e.trigger==trigger&&trigger!=Trigger.ANY)2 else 1)*
                (if(e.motion!=previous?.motion&&e.prop!=previous?.prop)3 else 1)
            val h=seed xor (beat*1000000007L) xor (++attempts*6364136223846793005L)
            val random=h xor (h ushr 28) xor (h shl 13)
            var i=Math.floorMod(random,pool.sumOf(::weight).toLong()).toInt()
            val e=pool.first{i-=weight(it);i<0}
            if(recent.size>=14)recent.removeFirst()
            recent.addLast(e)
            cooldown=22f+(Math.floorMod(random ushr 11,13L)).toFloat()
            return Run(e,point,if((random and 1L)==0L)1f else -1f,underCover)
        }
    }
    data class Frame(val point:RoomPoint,val moving:Boolean,val pitch:Float,val yaw:Float,val roll:Float,val hop:Float,
        val crouch:Float,val hand:Float,val emoji:String?,val prop:IslandWildlife.Animal?)
    private const val P=PI.toFloat()
    private fun smooth(t:Float):Float=t.coerceIn(0f,1f).let{it*it*(3f-2f*it)}
    fun frame(r:Run):Frame {
        val e=r.event; val t=(r.elapsed/e.motion.seconds).coerceIn(0f,1f); val side=r.side
        val q=smooth((t-.13f)/.42f);val back=smooth((1f-t)/.24f)
        val p=smooth(t/.19f)*smooth((1f-t)/.20f);val swing=sin(q*P);val pulse=sin(t*P)
        val (dx,dz)=when(e.motion){
            Motion.APPROACH->(.35f*q*back) to (.28f*q*back)
            Motion.DODGE->(-.52f*smooth((t-.13f)/.19f)*back) to (-.19f*q*back)
            Motion.CHASING->(.67f*q*back) to (-.25f*swing)
            Motion.CIRCLE->(.44f*sin(q*2f*P)*back) to (.24f*(1f-cos(q*2f*P))*back)
            Motion.HIDE->(-.39f*q*back) to (-.24f*q*back)
            else->0f to 0f
        }
        // Cave/glade use their own mesh, not the island terrain route solver.
        val stationary=r.underCover||e.zone==HouseZone.CAVE||e.zone==HouseZone.HIDDEN_GROVE
        val target=if(stationary)r.origin else RoomPoint(r.origin.x+side*dx,r.origin.d+dz)
        val pitch=when(e.motion){Motion.PEEK,Motion.KNEEL->24f;Motion.REACH,Motion.CELEBRATE->-12f;Motion.HIDE->16f;else->3f}*p
        val yaw=side*(if(e.motion==Motion.LISTEN)42f else if(e.motion==Motion.CIRCLE)29f*sin(t*2f*P) else if(e.motion==Motion.CHASING)25f else 16f)*p
        val roll=side*p*when(e.motion){Motion.SHIVER->.11f*sin(t*90f);Motion.DODGE->-.23f*swing;Motion.PEEK->.19f;Motion.LISTEN->.15f;Motion.HIDE->-.12f;Motion.APPROACH->.12f*swing;Motion.CHASING->.12f*sin(t*28f);else->.04f*sin(t*12f)}
        val hop=when(e.motion){Motion.HOP->.15f*abs(sin(q*2f*P))*p;Motion.CELEBRATE->.11f*abs(sin(q*P))*p;Motion.CHASING->if(stationary).03f*abs(sin(t*26f))*p else 0f;else->0f}
        val crouch=when(e.motion){Motion.KNEEL->.14f*p;Motion.HIDE->.08f*p;else->0f}
        val hand=when(e.motion){Motion.REACH->p;Motion.CELEBRATE->p*(.5f+.5f*sin(t*23f));Motion.HIDE->p*.35f;else->0f}
        val prop=e.prop.key?.let{key->
            val flying=e.prop in setOf(Prop.BIRD,Prop.BUG,Prop.LEAF,Prop.STAR)
            val moving=e.prop in setOf(Prop.FISH,Prop.CRAB,Prop.SEED)
            val y=when(e.prop){Prop.BIRD->.70f+.12f*sin(t*10f);Prop.BUG,Prop.STAR->.40f+.16f*sin(t*9f);Prop.LEAF->.38f+.21f*sin(t*P);Prop.FISH,Prop.WATER->.04f+.22f*swing;else->.015f}
            val offset=if(stationary).25f else .40f
            IslandWildlife.Animal(key,r.origin.x+side*(offset+(if(flying||moving).18f else .03f)*sin(t*6f)),
                r.origin.d+.29f+.12f*q,y,e.prop.scale*(.62f+.38f*p),side*(20f+if(flying||moving)100f*t else 23f*swing),
                if(e.prop==Prop.BIRD||e.prop==Prop.BUG).67f+.33f*abs(sin(t*90f)) else 1f)
        }?.takeIf{t in .08f.. .90f}
        return Frame(target,!stationary&&(abs(dx)+abs(dz)>.025f),pitch,yaw,roll,hop,crouch,hand,
            when{t<.30f->e.cue;t in .64f.. .93f->e.payoff;else->null},prop)
    }
    fun mesh(key:String):Geometry? {
        val p=ArrayList<Float>();val c=ArrayList<Int>()
        fun box(x:Float,y:Float,z:Float,w:Float,h:Float,d:Float,col:Int){
            val v=Array(8){i->floatArrayOf(x+(if(i and 1==0)-w else w)/2f,y+(if(i and 2==0)0f else h),z+(if(i and 4==0)-d else d)/2f)}
            for(face in arrayOf(intArrayOf(0,2,3,1),intArrayOf(4,5,7,6),intArrayOf(0,4,6,2),intArrayOf(1,3,7,5),intArrayOf(0,1,5,4),intArrayOf(2,6,7,3)))
                for(tri in arrayOf(intArrayOf(0,1,2),intArrayOf(0,2,3))){for(i in tri)v[face[i]].forEach(p::add);c.add(col or -0x1000000)}
        }
        when(key){
            "vignette_shell"->for(i in -2..2)box(i*.038f,.009f,i*i*.009f,.043f,.045f-.006f*abs(i),.16f-.021f*abs(i),if(i%2==0)0xefacaa else 0xfad0bd)
            "vignette_leaf"->{box(0f,0f,0f,.115f,.026f,.245f,0x85af52);box(0f,.02f,0f,.026f,.015f,.32f,0xd8bb65)}
            "vignette_mushroom"->{box(0f,0f,0f,.055f,.125f,.052f,0xf7e2c5);box(0f,.11f,0f,.178f,.062f,.173f,0xbd604a);box(.04f,.169f,-.025f,.032f,.013f,.032f,0xf7e2c5)}
            "vignette_star"->{box(0f,0f,0f,.036f,.165f,.035f,0xffd372);box(0f,.066f,0f,.145f,.036f,.037f,0xffecad)}
            else->return null
        }
        return Geometry(p.toFloatArray(),c.toIntArray())
    }
}
