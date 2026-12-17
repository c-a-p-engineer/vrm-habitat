package io.github.capengineer.vrmhabitat

/** Immutable, one-writer state. Saves never contain running render jobs. */
internal object CraftWorld {
    enum class Mode { HOME, EMPTY }
    enum class Act(val millis:Long) { CHOP(4400), DIG(4200), FORAGE(3300), CARRY(3900), CRAFT(4600), BUILD(4900), PLAY(5200) }
    enum class Project { TOP, FLOOR, WALLS, ROOF, BENCH, FLOWER }
    enum class Material { WOOD, STONE, PLANT }
    data class State(val mode:Mode,val stage:Int,val project:Project=Project.TOP,val act:Act=Act.CHOP,
        val wood:Boolean=false,val stone:Boolean=false,val plant:Boolean=false,val top:Boolean=false,
        val bench:Boolean=false,val flower:Boolean=false,val carrying:Material?=null,val elapsed:Long=0L) {
        val isComplete get() = stage==3&&top&&bench&&flower&&act==Act.PLAY&&elapsed>=Act.PLAY.millis
    }
    fun start(mode:Mode)=State(mode,if(mode==Mode.HOME)3 else 0)
    private fun need(s:State)=when {
        s.project==Project.FLOWER && !s.plant->Act.FORAGE
        s.project!=Project.FLOWER && !s.wood->Act.CHOP
        s.project in listOf(Project.FLOOR,Project.BENCH) && !s.stone->Act.DIG
        else->Act.CRAFT
    }
    fun advance(s:State,visibleMillis:Long):State {
        if(s.isComplete||visibleMillis<=0L)return s
        val elapsed=(s.elapsed+visibleMillis.coerceAtMost(200L)).coerceAtMost(s.act.millis)
        if(elapsed<s.act.millis)return s.copy(elapsed=elapsed)
        val n=when(s.act){
            Act.CHOP->s.copy(act=Act.CARRY,carrying=Material.WOOD)
            Act.DIG->s.copy(act=Act.CARRY,carrying=Material.STONE)
            Act.FORAGE->s.copy(act=Act.CARRY,carrying=Material.PLANT)
            Act.CARRY->{
                val stocked=s.copy(wood=s.wood||s.carrying==Material.WOOD,stone=s.stone||s.carrying==Material.STONE,
                    plant=s.plant||s.carrying==Material.PLANT,carrying=null)
                stocked.copy(act=need(stocked))
            }
            Act.CRAFT->if(need(s)!=Act.CRAFT)s.copy(act=need(s))else s.copy(act=Act.BUILD,
                wood=s.wood&&s.project==Project.FLOWER,stone=s.stone&&s.project !in listOf(Project.FLOOR,Project.BENCH),
                plant=s.plant&&s.project!=Project.FLOWER)
            Act.BUILD->when(s.project){
                Project.TOP->s.copy(act=Act.PLAY,top=true)
                Project.FLOOR->s.copy(act=Act.PLAY,stage=1)
                Project.WALLS->s.copy(act=Act.PLAY,stage=2)
                Project.ROOF->s.copy(act=Act.PLAY,stage=3)
                Project.BENCH->s.copy(act=Act.PLAY,bench=true)
                Project.FLOWER->s.copy(act=Act.PLAY,flower=true)
            }
            Act.PLAY->{
                if(s.stage==3&&s.top&&s.bench&&s.flower)return s.copy(elapsed=elapsed)
                val p=when{
                    !s.top&&s.project==Project.TOP->Project.TOP
                    s.stage==0->Project.FLOOR
                    s.stage==1->Project.WALLS
                    s.stage==2->Project.ROOF
                    !s.top->Project.TOP
                    !s.bench->Project.BENCH
                    else->Project.FLOWER
                }
                s.copy(project=p).let{it.copy(act=need(it))}
            }
        }
        return n.copy(elapsed=0L)
    }
    fun encode(s:State)=listOf("1",s.mode,s.stage,s.project,s.act,s.wood,s.stone,s.plant,s.top,s.bench,s.flower,s.carrying?:"-",s.elapsed).joinToString("|")
    fun decode(raw:String?):State?=runCatching{
        val f=raw.orEmpty().split('|')
        if(f.size!=13||f[0]!="1")null else State(Mode.valueOf(f[1]),f[2].toInt(),Project.valueOf(f[3]),Act.valueOf(f[4]),
            f[5].toBooleanStrict(),f[6].toBooleanStrict(),f[7].toBooleanStrict(),f[8].toBooleanStrict(),
            f[9].toBooleanStrict(),f[10].toBooleanStrict(),f[11].takeUnless{it=="-"}?.let{Material.valueOf(it)},f[12].toLong()).takeIf{
            it.stage in 0..3 && (it.mode!=Mode.HOME||it.stage==3) &&
                it.elapsed in 0L..it.act.millis && (it.act==Act.CARRY)==(it.carrying!=null)
        }
    }.getOrNull()
}
