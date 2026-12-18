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
    private val restArmRoll=FloatArray(COUNT).also { roll ->
        for(side in listOf("left","right")){
            val shoulder=NAMES.indexOf(side+"UpperArm")
            val elbow=NAMES.indexOf(side+"LowerArm")
            val wrist=NAMES.indexOf(side+"Hand")
            if(parents[shoulder]<0||parents[elbow]!=shoulder||parents[wrist]!=elbow)continue
            roll[shoulder]=ArmRestPose.roll(
                pivots[elbow*3]-pivots[shoulder*3],
                pivots[elbow*3+1]-pivots[shoulder*3+1],
                pivots[elbow*3+2]-pivots[shoulder*3+2],
                pivots[wrist*3]-pivots[elbow*3]
            )
        }
    }
    fun palette(time:Float, action:Action,pose:Pose=Pose(0f,0f,0f,1f)):FloatArray =
        palette(time, action, pose, null)
    internal fun hasHands():Boolean = listOf("left","right").all { side ->
        val hand=NAMES.indexOf(side+"Hand")
        parents[hand]==NAMES.indexOf(side+"LowerArm")
    }
    internal fun hasFeet():Boolean=NAMES.indexOf("leftFoot").let{it>=0 && parents[it]==NAMES.indexOf("leftLowerLeg")}
    internal fun palette(time:Float, action:Action,pose:Pose,activity:ActivityPose?,sleep:SleepPose?=null,seated:Boolean=false,torch:Boolean=false):FloatArray{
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
            val playingBall=pose.ballReach>=0f
            val gait=pose.strideWeight>0.001f&&a!=Action.GLASS_CRASH
            val activeBlend=if(gait||playingBall||activity!=null)1f else pose.blend
            val r=if(pose.strideWeight>0.001f && a!=Action.GLASS_CRASH)
                JointMotion.stride(NAMES[i],pose.stridePhase,pose.strideWeight,pose.groundKneeLift,pose.groundToeLift,pose.groundMud)
            else if(a in walkingActions||playingBall) floatArrayOf(0f,0f,0f)
            else JointMotion.rotation(NAMES[i],time,a)
            val reach=pose.ballReach
            if(reach>0f)when(NAMES[i]){
                "chest"->r[0]+=21f*reach
                "hips"->r[0]+=10f*reach
                "head"->r[0]-=7f*reach
                "rightUpperArm"->{r[0]-=48f*reach;r[2]+=19f*reach}
                "rightLowerArm"->r[0]-=30f*reach
                "leftUpperArm"->{r[0]-=10f*reach;r[2]-=9f*reach}
                "leftUpperLeg","rightUpperLeg"->r[0]-=16f*reach
                "leftLowerLeg","rightLowerLeg"->r[0]+=32f*reach
            }
            if(activity!=null && activity.strength>.001f && !gait && !activity.carryLogs){
                val amount=activity.strength
                val bone=NAMES[i]
                val right=bone.startsWith("right")
                val side=if(right) 1f else -1f
                val isGame=activity.prop==ActivityKind.GAME
                if(activity.chop!=null){
                    val c=activity.chop
                    when(bone){
                        "rightUpperArm"->{r[0]=c.shoulder;r[2]+=8f}
                        "rightLowerArm"->{r[0]=c.elbow;r[1]=0f}
                        "leftUpperArm"->{r[0]=-10f;r[2]-=9f}
                        "chest"->r[0]=c.torsoPitch
                    }
                } else if(activity.prop!=null){
                    when {
                        bone.endsWith("UpperArm") -> {r[0]-=(if(isGame) 36f else 44f)*amount;
                            r[2]+=side*12f*amount}
                        bone.endsWith("LowerArm") -> {r[0]-=(if(isGame) 39f else 50f)*amount;
                            if(right)r[0]-=activity.pageTurn*13f+activity.handWave*12f}
                        bone=="chest" -> r[2]+=activity.rocking
                    }
                }else if(right){
                    if(bone.endsWith("UpperArm")){r[0]-=46f*amount;r[2]+=46f*amount}
                    if(bone.endsWith("LowerArm")){r[0]-=65f*amount;r[1]+=activity.handWave*22f}
                }
            }
            if(activity!=null&&activity.vignetteCrouch>.001f&&hasFeet()){
                val bend=activity.vignetteCrouch
                when(NAMES[i]){
                    "hips"->r[0]+=9f*bend
                    "leftUpperLeg","rightUpperLeg"->r[0]-=27f*bend
                    "leftLowerLeg","rightLowerLeg"->r[0]+=45f*bend
                    "leftFoot","rightFoot"->r[0]-=11f*bend
                }
            }
            if(activity?.vignetteCheer==true&&hasHands()){
                val q=activity.handWave
                when(NAMES[i]){
                    "rightUpperArm","leftUpperArm"->{r[0]=-75f*q;r[2]=(if(NAMES[i].startsWith("right"))28f else -28f)*q}
                    "rightLowerArm","leftLowerArm"->r[0]=-34f*q
                }
            }
            if(activity?.carryLogs==true&&hasHands())when(NAMES[i]){
                "rightUpperArm","leftUpperArm"->{r[0]=-31f;r[1]=0f;r[2]=if(NAMES[i].startsWith("right"))13f else -13f}
                "rightLowerArm","leftLowerArm"->{r[0]=-56f;r[1]=0f;r[2]=0f}
                "chest"->r[0]=5f
            }
            if(seated&&hasFeet())when(NAMES[i]){
                "leftUpperLeg","rightUpperLeg"->r[0]-=82f
                "leftLowerLeg","rightLowerLeg"->r[0]+=88f
                "leftFoot","rightFoot"->r[0]-=4f
            }
            val head=if(NAMES[i]=="head")1f else if(NAMES[i]=="neck").25f else 0f
            Matrix.rotateM(local,0,r[0]*activeBlend+pose.gazePitch*head+(if(NAMES[i]=="leftFoot"&&hasFeet())sleep?.foot?:0f else 0f),1f,0f,0f)
            Matrix.rotateM(local,0,r[1]*activeBlend+pose.gazeYaw*head,0f,1f,0f)
            // Rest correction is independent of motion intensity. Reach poses already
            // specify an arm angle from the T-pose; do not add a full drop to them.
            val drop=restArmRoll[i]
            val retention=if(playingBall)1f else ArmRestPose.correctionWeight(a)
            val armRoll=drop+(drop*(retention-1f)+r[2])*activeBlend
            Matrix.rotateM(local,0,armRoll,0f,0f,1f)
            Matrix.translateM(local,0,-x,-y,-z)
            if(parent==i)local.copyInto(matrices,i*16) else Matrix.multiplyMM(matrices,i*16,matrices,parent*16,local,0)
            active[i]=false;done[i]=true
        }
        for(i in 1 until COUNT)solve(i)
        if(torch&&hasHands())poseTorchArm(pose.stridePhase)
        return matrices
    }
    private fun anchor(i:Int):TorchGripIk.V {
        val k=i*3
        val m=i*16
        return TorchGripIk.V(
            matrices[m]*pivots[k]+matrices[m+4]*pivots[k+1]+matrices[m+8]*pivots[k+2]+matrices[m+12],
            matrices[m+1]*pivots[k]+matrices[m+5]*pivots[k+1]+matrices[m+9]*pivots[k+2]+matrices[m+13],
            matrices[m+2]*pivots[k]+matrices[m+6]*pivots[k+1]+matrices[m+10]*pivots[k+2]+matrices[m+14]
        )
    }
    private fun poseTorchArm(phase:Float) {
        val upper=NAMES.indexOf("rightUpperArm");val lower=NAMES.indexOf("rightLowerArm");val hand=NAMES.indexOf("rightHand")
        if(parents[lower]!=upper)return
        val shoulder=anchor(upper); val elbow=anchor(lower); val wrist=anchor(hand)
        val reach=TorchGripIk.solve(shoulder,elbow,wrist,anchor(NAMES.indexOf("leftUpperArm")),phase)?:return
        fun steer(from:TorchGripIk.V,to:TorchGripIk.V,pivot:TorchGripIk.V,first:Int) {
            val a=from.unit();val b=to.unit()
            val dot=a.dot(b).coerceIn(-1f,1f)
            if(dot>.99999f)return
            val cross=a.cross(b)
            val axis=if(cross.length()>.0001f)cross.unit() else {
                val ref=if(abs(a.x)<.7f)TorchGripIk.V(1f,0f,0f) else TorchGripIk.V(0f,1f,0f)
                a.cross(ref).unit()
            }
            Matrix.setIdentityM(local,0)
            Matrix.translateM(local,0,pivot.x,pivot.y,pivot.z)
            Matrix.rotateM(local,0,acos(dot)*180f/PI.toFloat(),axis.x,axis.y,axis.z)
            Matrix.translateM(local,0,-pivot.x,-pivot.y,-pivot.z)
            val result=FloatArray(16)
            // Apply world-space swing to these three skinning matrices in chain order.
            for(i in first..hand){
                Matrix.multiplyMM(result,0,local,0,matrices,i*16)
                result.copyInto(matrices,i*16)
            }
        }
        steer(elbow-shoulder,reach.elbow-shoulder,shoulder,upper)
        val bent=anchor(lower)
        steer(anchor(hand)-bent,reach.wrist-bent,bent,lower)
    }
    internal fun torchGrip():FloatArray {
        val elbow=anchor(NAMES.indexOf("rightLowerArm"));val wrist=anchor(NAMES.indexOf("rightHand"))
        val center=wrist+(wrist-elbow)*.15f
        return floatArrayOf(center.x,center.y,center.z,1f)
    }
    fun handPosition(palette:FloatArray, side:String="right"):FloatArray{
        val i=NAMES.indexOf(side+"Hand")
        val rest=floatArrayOf(pivots[i*3],pivots[i*3+1],pivots[i*3+2],1f)
        return FloatArray(4).also{Matrix.multiplyMV(it,0,palette,i*16,rest,0)}
    }
    companion object{
        private val walkingActions=setOf(Action.WANDER,Action.EXPLORE,Action.APPROACH,Action.PEEK)
        val NAMES=listOf("_identity","hips","spine","chest","neck","head","leftShoulder","leftUpperArm","leftLowerArm","leftHand","rightShoulder","rightUpperArm","rightLowerArm","rightHand","leftUpperLeg","leftLowerLeg","leftFoot","rightUpperLeg","rightLowerLeg","rightFoot","leftToes","rightToes")
        const val COUNT=22
    }
}
internal object ArmRestPose {
    /** Lower T/A-pose arms only. More angled authored arms (e.g. starter mascots)
     * are already near their intended resting silhouette. */
    fun roll(dx:Float,dy:Float,dz:Float,wristDx:Float):Float{
        val horizontal=abs(dx)
        if(horizontal<0.01f||abs(dz)>horizontal*0.65f||wristDx*dx<=0f)return 0f
        val elevation=atan2(dy,horizontal)*180f/PI.toFloat()
        if(elevation !in -32f..25f)return 0f
        // Smoothly taper correction around the A-pose boundary so that rigs with
        // mildly asymmetric bind angles don't acquire an abrupt side mismatch.
        val gate=((elevation+32f)/14f).coerceIn(0f,1f)
        return -sign(dx)*(67f+elevation)*gate
    }

    fun correctionWeight(action:Action):Float=when(action){
        Action.KNOCK,Action.PRESS,Action.PLAY->0f
        Action.CHEER->0.28f
        Action.STRETCH->0.30f
        Action.DANCE,Action.ESCAPE->0.55f
        Action.JUMP,Action.SPIN->0.80f
        else->1f
    }
}

object JointMotion{
    fun stride(bone:String,phase:Float,weight:Float,kneeLift:Float=0f,toeLift:Float=0f,mud:Boolean=false):FloatArray{
        val offset=if(bone.startsWith("left"))0f else PI.toFloat()
        val t=phase+offset
        // Sweep front to back through stance, then lift and swing forward.
        val contact=cos(t)
        val swing=max(0f,sin(t)).let{if(mud)it*it else it}
        val x=when{
            bone.endsWith("UpperLeg")->21f*contact
            bone.endsWith("LowerLeg")->(34f+kneeLift)*swing
            bone.endsWith("Foot")->-(12f+toeLift)*swing
            bone.endsWith("UpperArm")->-16f*contact
            bone.endsWith("LowerArm")->6f*swing
            else->0f
        }
        return floatArrayOf(x*weight,if(bone=="chest")3f*sin(phase)*weight else 0f,0f)
    }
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
                bone=="head"->x=13f
                bone=="neck"->x=5f
                bone=="chest"->x=3f
                bone.endsWith("UpperArm")->x=-5f
            }
            else -> when{
                bone=="head"->z=3f*sin(t*1.3f)
                bone.endsWith("UpperArm")->x=3f*wave
            }
        }
        return floatArrayOf(x,y,z)
    }
}
