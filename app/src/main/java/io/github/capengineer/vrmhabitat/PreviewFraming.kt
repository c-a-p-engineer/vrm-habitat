package io.github.capengineer.vrmhabitat

internal enum class PreviewOrientation { AUTO, PORTRAIT, LANDSCAPE }

internal object PreviewFraming {
    data class Size(val width:Int,val height:Int)
    /** Preview only. Android independently decides the activity/wallpaper screen orientation. */
    fun size(mode:PreviewOrientation,displayWidth:Int,displayHeight:Int,availableWidth:Int,previewHeight:Int,screenLandscape:Boolean):Size{
        val long=maxOf(displayWidth,displayHeight,1)
        val short=minOf(displayWidth,displayHeight).coerceAtLeast(1)
        val portraitRatio=(short.toFloat()/long).coerceIn(.38f,.75f)
        val wide=when(mode){
            PreviewOrientation.AUTO->screenLandscape
            PreviewOrientation.PORTRAIT->false
            PreviewOrientation.LANDSCAPE->true
        }
        val aspect=if(wide)1f/portraitRatio else portraitRatio
        val maxW=availableWidth.coerceAtLeast(1)
        val maxH=previewHeight.coerceAtLeast(1)
        val width=(maxH*aspect).toInt().coerceIn(1,maxW)
        val height=if(width==maxW)(width/aspect).toInt().coerceIn(1,maxH) else maxH
        return Size(width,height)
    }
}

