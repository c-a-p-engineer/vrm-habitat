package io.github.capengineer.vrmhabitat

import kotlin.math.*

enum class Action { AUTO, IDLE, WANDER, JUMP, SPIN, DANCE, SLEEP, STRETCH, CHEER, EXPLORE, APPROACH, PEEK, ESCAPE, KNOCK, PRESS, LOOK, PLAY, GLASS_CRASH }
data class Pose(val x:Float,val yaw:Float,val jump:Float,val squash:Float,val roll:Float=0f,val wide:Float=1f,
    val depth:Float=0f,val edge:Float=0f,val lift:Float=0f,val gazeYaw:Float=0f,val gazePitch:Float=0f,val contact:Float=0f,val blend:Float=1f,
    val stridePhase:Float=0f,val strideWeight:Float=0f,val ballReach:Float=-1f,
    val groundKneeLift:Float=0f,val groundToeLift:Float=0f,val groundMud:Boolean=false)
object Behavior {
    private val sequence=arrayOf(Action.WANDER,Action.IDLE,Action.JUMP,Action.DANCE,Action.SPIN,Action.STRETCH,Action.SLEEP,Action.CHEER)
    fun currentAction(t:Float,forced:Action):Action=if(forced==Action.AUTO)sequence[(t.coerceAtLeast(0f)/8f).toInt()%sequence.size] else forced
    fun pose(seconds:Float,sinceTouch:Float,forced:Action=Action.AUTO):Pose {
        val t=seconds.coerceAtLeast(0f)
        val phase=t%8f
        val action=currentAction(t,forced)
        val envelope=if(forced==Action.AUTO) sin(phase*PI.toFloat()/8f).coerceAtLeast(0f) else 1f
        val touch=if(sinceTouch in 0f..1.2f)sin(sinceTouch*PI.toFloat()/1.2f).coerceAtLeast(0f)*.17f else 0f
        val p=when(action){
            Action.WANDER -> Pose(sin(phase*PI.toFloat()/4f)*.25f*envelope,sin(phase*.9f)*.75f,abs(sin(phase*6f))*.025f,1f, sin(phase*6f)*.025f)
            Action.JUMP -> Pose(0f,sin(t*2f)*.15f,abs(sin(t*3.5f))*.13f,1f+.07f*sin(t*7f),0f,1f-.045f*sin(t*7f))
            Action.SPIN -> Pose(0f,t*2.8f,abs(sin(t*2f))*.035f,1f)
            Action.DANCE -> Pose(sin(t*3f)*.09f,sin(t*3.2f)*.65f,abs(sin(t*5f))*.065f,1f+.03f*sin(t*5f),sin(t*3f)*.16f)
            Action.SLEEP -> Pose(0f,.12f,0f,.94f+.015f*sin(t*2f),.08f,1f)
            Action.STRETCH -> Pose(0f,.12f*sin(t),0f,1f+.12f*abs(sin(t*1.6f)),0f,.96f)
            Action.CHEER -> Pose(sin(t*2f)*.04f,sin(t*2f)*.3f,abs(sin(t*4f))*.09f,1f+.04f*sin(t*8f),sin(t*4f)*.10f)
            else -> Pose(0f,sin(t*.5f)*.12f,0f,1f+sin(t*2.2f)*.015f)
        }
        return p.copy(jump=maxOf(p.jump,touch))
    }
}
