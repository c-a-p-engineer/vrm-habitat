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
    fun palette(time:Float, action:Action,pose:Pose=Pose(0f,0f,0f,1f)):FloatArray{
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
            val head=if(NAMES[i]=="head")1f else if(NAMES[i]=="neck").25f else 0f
            Matrix.rotateM(local,0,r[0]*pose.blend+pose.gazePitch*head,1f,0f,0f)
            Matrix.rotateM(local,0,r[1]*pose.blend+pose.gazeYaw*head,0f,1f,0f)
            Matrix.rotateM(local,0,r[2]*pose.blend,0f,0f,1f)
            Matrix.translateM(local,0,-x,-y,-z)
            if(parent==i)local.copyInto(matrices,i*16) else Matrix.multiplyMM(matrices,i*16,matrices,parent*16,local,0)
            active[i]=false;done[i]=true
        }
        for(i in 1 until COUNT)solve(i)
        return matrices
    }
    fun handPosition(palette:FloatArray):FloatArray{
        val i=NAMES.indexOf("rightHand")
        val rest=floatArrayOf(pivots[i*3],pivots[i*3+1],pivots[i*3+2],1f)
        return FloatArray(4).also{Matrix.multiplyMV(it,0,palette,i*16,rest,0)}
    }
    companion object{
        val NAMES=listOf("_identity","hips","spine","chest","neck","head","leftShoulder","leftUpperArm","leftLowerArm","leftHand","rightShoulder","rightUpperArm","rightLowerArm","rightHand","leftUpperLeg","leftLowerLeg","leftFoot","rightUpperLeg","rightLowerLeg","rightFoot","leftToes","rightToes")
        const val COUNT=22
    }
}
object JointMotion{
    fun rotation(bone:String,t:Float,a:Action):FloatArray{
        val s=if(bone.startsWith("left"))1f else -1f
        val wave=sin(t*(if (a==Action.GLASS_CRASH) 15f else 5.5f))*s
        var x=0f;var y=0f;var z=0f
        when(a){
            Action.WANDER,Action.EXPLORE,Action.APPROACH,Action.PEEK,Action.GLASS_CRASH -> when{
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
            Action.KNOCK,Action.PRESS -> when{
                bone.endsWith("UpperArm")->{x=-55f;z=-s*48f;if(a==Action.KNOCK&&s>0f)x+=18f*sin(t*8f)}
                bone.endsWith("LowerArm")->{x=-35f;if(a==Action.KNOCK&&s>0f)x+=22f*sin(t*8f)}
                bone.endsWith("Hand")->x=15f
                bone=="head"->x=-5f
            }
            Action.ESCAPE -> when{
                bone.endsWith("UpperArm")->{z=s*(55f+25f*wave);x=-20f*wave}
                bone.endsWith("LowerArm")->z=s*30f
                bone.endsWith("UpperLeg")->x=35f*wave
                bone.endsWith("LowerLeg")->x=45f*abs(wave)
                bone=="head"->x=-9f
            }
            Action.PLAY -> when{
                bone=="rightUpperArm"->{x=-42f;z=32f}
                bone=="rightLowerArm"->x=-48f
                bone=="leftUpperArm"->{x=-19f;z=-16f}
                bone=="head"->x=12f
                bone=="chest"->x=8f
            }
            Action.LOOK -> if(bone=="head")z=8f*sin(t*1.8f)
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
