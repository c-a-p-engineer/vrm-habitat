package io.github.capengineer.vrmhabitat

/** Temporary standalone state; it neither accepts a WorldStore nor returns a state to one. */
internal class IslandDebugLab(seed:Long){
    var state=IslandSandbox.start(seed); private set
    var virtualMs=7L*60*60*1000; private set
    val minute:Int get()=(virtualMs/60_000L%1440L).toInt()
    val day:Int get()=(virtualMs/86_400_000L).toInt()+1
    private fun step(ms:Long){
        virtualMs+=ms
        val planned=IslandSandbox.plan(IslandSandbox.explore(state,ms,true),day)
        state=IslandSandbox.advance(planned,ms,true,true,false,day,minute)
    }
    fun tick(realMs:Long,rate:Int){
        var left=realMs.coerceIn(0L,500L)*(if(rate in rates)rate else 1)
        while(left>=1){val dt=left.coerceAtMost(200L);step(dt);left-=dt}
    }
    fun next(target:String?=null):Boolean{
        var count=state.count
        repeat(20000){
            step(200L)
            if(state.count!=count){
                count=state.count
                if(target==null||state.journal.lastOrNull()?.task?.name==target)return true
            }
        }
        return false
    }
    fun tomorrow(){virtualMs=(virtualMs/86_400_000L+1L)*86_400_000L+6L*3_600_000L}
    companion object{val rates=setOf(1,10,60)}
}
