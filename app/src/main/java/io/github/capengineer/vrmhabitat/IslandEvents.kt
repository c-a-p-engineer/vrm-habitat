package io.github.capengineer.vrmhabitat

/** Local contextual moments. No scheduler, network, save mutations, or queued playback. */
internal class IslandEvents {
    data class Context(
        val zone:String,val weather:String,val day:Int,val progress:Int=0,
        val activity:String="",val craft:String="",val discovery:Boolean=false,
        val ranch:Boolean=false,val farm:String="",val busy:Boolean=false,val sleeping:Boolean=false,
        val speaks:Boolean=true,val cowPhase:String=""
    )
    enum class Moment { WELCOME, SHELTER, CRYSTAL, COW_OUT, COW_REPAIR, PASTURE, CROP, WORK, RIVER, FOREST, COAST, SUMMIT, BOOK, GAME, FISH, NUT, FRUIT, DRIFT, THINK, REST }
    data class Cue(val id:Moment,val line:String?)
    private data class Candidate(val id:Moment,val lines:List<String>)
    private val recentMoments=ArrayDeque<Pair<Moment,Long>>()
    private val recentLines=ArrayDeque<Pair<String,Long>>()
    private var eligibleSince:Long?=null
    private var nextMoment=0L
    private var nextLine=0L
    private var counter=0
    private var welcomed=false

    fun sample(nowMs:Long,eligible:Boolean,context:Context):Cue? {
        if(!eligible||context.sleeping){eligibleSince=null;return null}
        val start=eligibleSince ?: nowMs.also{eligibleSince=it}
        if(nowMs-start<3800L||nowMs<nextMoment||context.busy)return null
        val n=counter++
        val welcome=!welcomed&&context.zone in setOf("LIVING","GARDEN")
        val list=candidates(context,welcome)
        val chosen=list.firstOrNull{recentMoments.none{recent->recent.first==it.id&&nowMs-recent.second<130000L}}?:run{
            nextMoment=nowMs+12500L
            return null
        }
        welcomed=true
        recentMoments.addLast(chosen.id to nowMs);if(recentMoments.size>3)recentMoments.removeFirst()
        val key=seed(context,n)
        nextMoment=nowMs+17000L+(key%11000L)
        val wantsLine=welcome||context.discovery||chosen.id in setOf(Moment.COW_OUT,Moment.COW_REPAIR,Moment.THINK)||n%3==0
        val line=if(context.speaks&&wantsLine&&nowMs>=nextLine)pick(chosen.lines,key,nowMs)else null
        return Cue(chosen.id,line)
    }

    /** Used only after the wallpaper touch gate; never reuses recent ambient speech. */
    fun tap(nowMs:Long,eligible:Boolean,context:Context):String? {
        if(!eligible||context.sleeping||!context.speaks||nowMs<nextLine)return null
        return pick(candidates(context,false).flatMap{it.lines},seed(context,counter++),nowMs)
    }

    private fun pick(lines:List<String>,key:Long,nowMs:Long):String? {
        val unused=lines.distinct().filter{line->recentLines.none{it.first==line&&nowMs-it.second<480000L}}
        if(unused.isEmpty())return null
        val line=unused[(key%unused.size).toInt()]
        recentLines.addLast(line to nowMs);if(recentLines.size>8)recentLines.removeFirst()
        nextLine=nowMs+23000L
        return line
    }

    private fun seed(c:Context,n:Int)=(c.day.toLong()*2654435761L+c.progress*149L+
        c.zone.hashCode().toLong()*109L+n*104729L) and Long.MAX_VALUE

    private fun candidates(c:Context,welcome:Boolean):List<Candidate> = buildList {
        fun addLine(id:Moment,vararg lines:String){add(Candidate(id,lines.toList()))}
        if(welcome)addLine(Moment.WELCOME,"おかえり。ちょっと歩こうか。","来てくれた。さて、どこに行こう？")
        if(c.weather in setOf("RAIN","STORM")&&c.zone in setOf("LIVING","CAVE"))
            addLine(Moment.SHELTER,"雨の音、ここだとよく聞こえるね。","やむまで、ここでひと休み。","外が静かになるまで待とう。")
        if(c.zone=="CAVE"&&c.discovery)
            addLine(Moment.CRYSTAL,"あ、奥で光ってる。","きれいな石を見つけたよ。")
        if(c.ranch&&c.zone=="GARDEN")when(c.cowPhase){
            "EXIT","OUTSIDE"->addLine(Moment.COW_OUT,"あっ、柵の外に出ちゃった。","向こうの草が気になったんだね。")
            "REPAIR"->addLine(Moment.COW_REPAIR,"新しい板で直しておいたよ。","これで柵は大丈夫。")
            "EAT"->addLine(Moment.PASTURE,"おかえり。ゆっくり食べてね。","この草がお気に入りかな。")
            "GRAZE"->addLine(Moment.PASTURE,"今日はよく草を食べるね。","ここは日当たりがいいね。")
        }
        if(c.farm.isNotEmpty()&&c.zone in setOf("GARDEN","KITCHEN"))
            when(c.farm){
                "SEED","PLANT","SOW","SOIL"->addLine(Moment.CROP,"ここに種をまこう。","芽が出るまで、そっとしておこう。")
                "WATER"->addLine(Moment.CROP,"土が少し乾いてるね。","根元に、そっと水をあげよう。")
                "HARVEST"->addLine(Moment.CROP,"よく育ったね。","今日はこれを持って帰ろう。")
                "COOK"->addLine(Moment.CROP,"採れたて、いい匂い。","もうすぐできるよ。")
                "EAT"->addLine(Moment.CROP,"いただきます。","育てたものって、おいしいね。")
            }
        when(c.craft){
            "CHOP"->addLine(Moment.WORK,"この木で何を作ろう？","次は少し短く切ろうかな。")
            "DIG"->addLine(Moment.WORK,"土の色がちょっと違うね。","もう少し、ここを掘ってみよう。")
            "FORAGE"->addLine(Moment.WORK,"これ、家のそばにも似合いそう。","あ、ここにも花がある。")
            "CARRY"->addLine(Moment.WORK,"落とさないように、ゆっくり。","あと少し。")
            "CRAFT","BUILD"->addLine(Moment.WORK,"こっちは、こうかな。","先にここの形を揃えよう。")
        }
        when(c.activity){
            "FISH"->addLine(Moment.FISH,"もう少し、しずかに待とう。","水面、ちょっと揺れたね。")
            "NUT"->addLine(Moment.NUT,"この木の実、あとで使えそう。","ころんとしてるね。")
            "FRUIT"->addLine(Moment.FRUIT,"これはちょうどよさそう。","そっと取ろう。")
            "DRIFT"->addLine(Moment.DRIFT,"［島の便り］外からの手紙かな。","［島の便り］波が何か運んできたみたい。")
            "THINK"->addLine(Moment.THINK,"［考え中］んー、次は何をしよう。","［考え中］ちょっと待ってね。")
        }
        when(c.zone){
            "RIVER"->addLine(Moment.RIVER,"水の音、いいね。","ここで少し眺めていこう。","橋からだと、水面がよく見えるね。")
            "FOREST"->addLine(Moment.FOREST,"こっちは少し涼しいね。","風で葉っぱが鳴ってる。","もう少し奥ものぞいてみよう。")
            "SEA"->addLine(Moment.COAST,"波が引くところ、見ていたいな。","浜辺、歩くと気持ちいいね。","水平線、ずっと向こうまで見える。")
            "MOUNTAIN"->addLine(Moment.SUMMIT,"ここまで来ると、風が違うね。","少し休んでから下りよう。")
        }
        if(c.activity=="READ")addLine(Moment.BOOK,"あと一ページだけ。","続きはあとで読もうかな。","ここにしおりを挟んでおこう。")
        if(c.activity=="GAME")addLine(Moment.GAME,"今の、惜しかった。","次は違うやり方でいこう。","もう一回だけ。")
        if(c.zone=="CAVE")addLine(Moment.REST,"ここは足音がよく響くね。","入口の光が見えるね。","奥より手前で休もう。")
        else addLine(Moment.REST,"ちょうど休もうと思ってた。","ちょっとひと息。","もう少しここにいようかな。")
    }
}


