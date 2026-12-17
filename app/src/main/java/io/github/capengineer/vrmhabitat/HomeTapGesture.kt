package io.github.capengineer.vrmhabitat

/** Observes input forwarded by the launcher; never consumes launcher touch or commands. */
internal class HomeTapGesture(private val slop: Float) {
    private var at=-1L
    private var x0=0f
    private var y0=0f
    fun cancel(){at=-1L}
    fun down(x:Float,y:Float,now:Long){
        if(!x.isFinite()||!y.isFinite()){cancel();return}
        at=now;x0=x;y0=y
    }
    fun move(x:Float,y:Float,pointers:Int=1){
        val dx=x-x0;val dy=y-y0
        if(!dx.isFinite()||!dy.isFinite()||pointers!=1||dx*dx+dy*dy>slop*slop)cancel()
    }
    fun up(x:Float,y:Float,now:Long,width:Int,height:Int,pointers:Int=1):Pair<Float,Float>?{
        move(x,y,pointers)
        val valid=at>=0L&&now-at in 1L..260L&&width>0&&height>0
        cancel()
        if(!valid)return null
        val nx=x/width;val ny=y/height
        return if(nx in .07f.. .93f&&ny in .14f.. .78f)Pair(nx,ny)else null
    }
}
