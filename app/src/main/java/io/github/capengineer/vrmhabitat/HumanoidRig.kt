package io.github.capengineer.vrmhabitat

import android.opengl.Matrix
import kotlin.math.*

/** Rest-space humanoid deformation. Auxiliary joints follow their closest humanoid
 * ancestor. Assumes authored rest geometry matches the bind pose. */
class HumanoidRig(private val pivots:FloatArray,private val parents:IntArray){
    private val matrices=FloatArray(COUNT*16)
    private val local=FloatArray(16)
    private val done=BooleanArray(COUNT)
    private val active=BooleanArray(COUNT)
    fun palette(time:Float, action:Action):FloatArray{
        done.fill(false);active.fill(false)
        Matrix.setIdentityM(matrices,0);done[0]=true
        val a=Behavior.currentAction(time,action)
        fun solve(i:Int){
            if(done[i])return
            check(!active[i]){"Humanoid hierarchy cycle"}
            active[i]=true
            val parent=parents[i].coerceIn(0,COUNT-1)
            if(parent!=i)solve(parent)
            Matrix.setIdentityM(local,0)
            val x=pivots[i*3];val y=pivots[i*3+1];val z=pivots[i*3+2]
            Matrix.translateM(local,0,x,y,z)
            val r=JointMotion.rotation(NAMES[i],time,a)
            Matrix.rotateM(local,0,r[0],1f,0f,0f)
            Matrix.rotateM(local,0,r[1],0f,1f,0f)
            Matrix.rotateM(local,0,r[2],0f,0f,1f)
            Matrix.translateM(local,0,-x,-y,-z)
            if(parent==i)local.copyInto(matrices,i*16) else Matrix.multiplyMM(matrices,i*16,matrices,parent*16,local,0)
            active[i]=false;done[i]=true
        }
        for(i in 1 until COUNT)solve(i)
        return matrices
    }
    companion object{
        val NAMES=listOf("_identity","hips","spine","chest","neck","head","leftShoulder","leftUpperArm","leftLowerArm","leftHand","rightShoulder","rightUpperArm","rightLowerArm","rightHand","leftUpperLeg","leftLowerLeg","leftFoot","rightUpperLeg","rightLowerLeg","rightFoot","leftToes","rightToes")
        const val COUNT=22
    }
}
object JointMotion{
    fun rotation(bone:String,t:Float,a:Action):FloatArray{
        val s=if(bone.startsWith("left"))1f else -1f
        val wave=sin(t*5.5f)*s
        var x=0f;var y=0f;var z=0f
        when(a){
            Action.WANDER -> when{
                bone.endsWith("UpperLeg")->x=25f*wave
                bone.endsWith("LowerLeg")->x=20f*max(0f,-wave)
                bone.endsWith("Foot")->x=-8f*wave
                bone.endsWith("UpperArm")->x=-28f*wave
                bone.endsWith("LowerArm")->x=-10f*max(0f,wave)
                bone=="chest"->y=4f*sin(t*5.5f)
            }
            Action.DANCE -> when{
                bone.endsWith("UpperArm")->{z=s*(35f+25f*sin(t*5f));x=20f*wave}
                bone.endsWith("LowerArm")->z=s*20f
                bone.endsWith("UpperLeg")->x=14f*wave
                bone=="head"->z=7f*sin(t*3f)
            }
            Action.CHEER -> when{
                bone.endsWith("UpperArm")->z=s*(70f+12f*sin(t*7f))
                bone.endsWith("LowerArm")->z=s*22f
                bone.endsWith("UpperLeg")->x=9f*wave
            }
            Action.JUMP -> when{
                bone.endsWith("UpperLeg")->x=-18f*abs(sin(t*3.5f))
                bone.endsWith("LowerLeg")->x=32f*abs(sin(t*3.5f))
                bone.endsWith("UpperArm")->z=s*35f*abs(sin(t*3.5f))
            }
            Action.STRETCH -> when{
                bone.endsWith("UpperArm")->z=s*(65f+15f*sin(t*1.6f))
                bone.endsWith("LowerArm")->z=s*12f
                bone=="head"->x=-7f
            }
            Action.SPIN -> if(bone.endsWith("UpperArm"))z=s*28f
            Action.SLEEP -> when{
                bone.endsWith("UpperLeg")->x=-25f
                bone.endsWith("LowerLeg")->x=40f
                bone=="head"->x=16f
                bone.endsWith("UpperArm")->x=-12f
            }
            else -> when{
                bone=="head"->z=3f*sin(t*1.3f)
                bone.endsWith("UpperArm")->x=3f*wave
            }
        }
        return floatArrayOf(x,y,z)
    }
}
