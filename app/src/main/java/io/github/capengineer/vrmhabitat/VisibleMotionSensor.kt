package io.github.capengineer.vrmhabitat

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper

/** Keep subscriptions confined to the visible, unlocked wallpaper. */
internal class VisibleMotionSensor(
    context:Context,
    private val onTurn:(Int)->Unit,
    private val onShake:(Boolean)->Unit,
    private val canReact:()->Boolean={true}
):SensorEventListener {
    private val manager=context.getSystemService(SensorManager::class.java)
    private val accelerometer=manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    private val linear=manager?.getDefaultSensor(Sensor.TYPE_LINEAR_ACCELERATION)
    private val handler=Handler(Looper.getMainLooper())
    private var active=false
    private var enabled=DeviceMotionSettings()
    private var turnClassifier=MotionGestures()
    private val shakeClassifier=ShakeGate()
    private val gravity=GravityRejector()
    val supported get()=accelerometer!=null || linear!=null

    fun update(visible:Boolean,settings:DeviceMotionSettings){
        val tilt=settings.tilt&&accelerometer!=null
        val shake=settings.shake&&supported
        val wanted=visible&&canReact()&&(tilt||shake)
        val desired=DeviceMotionSettings(tilt,shake)
        if(wanted==active && desired==enabled)return
        active=false
        manager?.unregisterListener(this)
        enabled=desired
        turnClassifier=MotionGestures()
        shakeClassifier.resetMotion()
        gravity.reset()
        if(!wanted)return
        val m=manager ?: return
        if(tilt||(shake&&linear==null))accelerometer?.let {
            active=m.registerListener(this,it,SensorManager.SENSOR_DELAY_UI,handler)
        }
        if(shake&&linear!=null) {
            val linearActive=m.registerListener(this,linear,SensorManager.SENSOR_DELAY_UI,handler)
            if(!linearActive&&!tilt)accelerometer?.let {
                active=m.registerListener(this,it,SensorManager.SENSOR_DELAY_UI,handler)
            }
            active=linearActive||active
            usingLinear=linearActive
        }else usingLinear=false
    }
    private var usingLinear=false
    override fun onSensorChanged(event:SensorEvent){
        if(!active||!canReact()||event.values.size<3)return
        val x=event.values[0];val y=event.values[1];val z=event.values[2]
        val ms=event.timestamp/1_000_000L
        val kind=event.sensor.type
        val reaction=if(!enabled.shake)null else when {
            usingLinear&&kind==Sensor.TYPE_LINEAR_ACCELERATION->shakeClassifier.push(ms,x,y,z)
            !usingLinear&&kind==Sensor.TYPE_ACCELEROMETER->gravity.feed(ms,x,y,z,shakeClassifier)
            else->null
        }
        if(reaction!=null)onShake(reaction==ShakeGate.Reaction.STRONG)
        else if(enabled.tilt&&kind==Sensor.TYPE_ACCELEROMETER){
            val turn=turnClassifier.sample(x,y,z,ms).turn
            if(turn!=0)onTurn(turn)
        }
    }
    override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
}

internal data class DeviceMotionSettings(val tilt:Boolean=false,val shake:Boolean=true){
    fun save(context:Context){
        context.getSharedPreferences(PREFS,Context.MODE_PRIVATE).edit()
            .putBoolean("tilt",tilt).putBoolean("shake",shake).apply()
    }
    companion object {
        private const val PREFS="device_motion"
        fun load(context:Context):DeviceMotionSettings{
            val p=context.getSharedPreferences(PREFS,Context.MODE_PRIVATE)
            return DeviceMotionSettings(p.getBoolean("tilt",false),p.getBoolean("shake",true))
        }
    }
}
