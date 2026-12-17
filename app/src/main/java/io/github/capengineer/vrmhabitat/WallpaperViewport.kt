package io.github.capengineer.vrmhabitat

/** Centered real-display window inside a potentially larger wallpaper buffer. */
data class WallpaperViewport(val left: Int, val top: Int, val width: Int, val height: Int, val bufferHeight: Int) {
    val glBottom: Int get() = bufferHeight - top - height

    /** WallpaperService delivers touch in display, not backing-buffer, coordinates. */
    fun touchX(displayX: Float): Float = (displayX / width).coerceIn(0f, 1f)
    fun touchY(displayY: Float): Float = (displayY / height).coerceIn(0f, 1f)

    companion object {
        fun centered(bufferW: Int, bufferH: Int, displayW: Int, displayH: Int): WallpaperViewport {
            val bw = bufferW.coerceAtLeast(1)
            val bh = bufferH.coerceAtLeast(1)
            val w = displayW.takeIf { it > 0 }?.coerceAtMost(bw) ?: bw
            val h = displayH.takeIf { it > 0 }?.coerceAtMost(bh) ?: bh
            return WallpaperViewport((bw - w) / 2, (bh - h) / 2, w, h, bh)
        }
    }
}
