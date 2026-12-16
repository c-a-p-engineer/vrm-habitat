package io.github.capengineer.vrmhabitat

/** Screen-space framing plus a shallow orbit around the middle of the room. */
data class CameraFraming(val panX:Float=0f,val panY:Float=0f,val yaw:Float=0f,val pitch:Float=0f,val zoom:Float=1f){
    data class Projection(val left:Float,val right:Float,val bottom:Float,val top:Float)
    fun projection(xRange:Float,yRange:Float,near:Float,legacyY:Float=0f):Projection {
        val halfX=xRange*near/6f/zoom
        val halfY=yRange*near/6f/zoom
        val centerX=-2f*panX*halfX
        val centerY=-2f*(panY-legacyY).coerceIn(-.30f,.38f)*halfY
        return Projection(centerX-halfX,centerX+halfX,centerY-halfY,centerY+halfY)
    }
    companion object {
        // Leaves the central lower band clear for optical fingerprint indicators.
        val lockScreenSafe=CameraFraming(panY=.20f)
        fun initial(saved:CameraFraming, explicitlySet:Boolean):CameraFraming =
            if(!explicitlySet&&saved==CameraFraming())lockScreenSafe else saved
        val presets=listOf(CameraFraming(),CameraFraming(panY=.16f),CameraFraming(yaw=-15f,pitch=5f),CameraFraming(yaw=15f,pitch=5f))
        fun clamped(x:Float,y:Float,yaw:Float,pitch:Float,zoom:Float)=CameraFraming(
            ModelLayout.safe(x,-.25f,.25f,0f),ModelLayout.safe(y,-.15f,.30f,0f),
            ModelLayout.safe(yaw,-18f,18f,0f),ModelLayout.safe(pitch,-9f,12f,0f),ModelLayout.safe(zoom,.8f,1.2f,1f))
    }
}
